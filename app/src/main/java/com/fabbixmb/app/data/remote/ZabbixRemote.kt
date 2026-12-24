package com.fabbixmb.app.data.remote

import com.fabbixmb.app.data.local.SecurePreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.data.remote.dto.HostDto
import com.fabbixmb.app.data.remote.dto.ProblemDto
import com.fabbixmb.app.data.remote.dto.ProxyDto
import com.fabbixmb.app.data.remote.dto.TriggerDto
import com.fabbixmb.app.data.remote.dto.ZabbixRequest
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.Problem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Zabbix JSON-RPC calls. Re-logs in with the saved password when the session has expired. */
@Singleton
class ZabbixRemote @Inject constructor(
    private val factory: ZabbixApiClientFactory,
    private val securePrefs: SecurePreferences,
    private val json: Json
) {
    private val versions = ConcurrentHashMap<String, ApiVersion>()
    private val loginLocks = ConcurrentHashMap<Int, Mutex>()

    /** Refused logins: retrying a wrong password on every sync would lock the account on the server. */
    private val rejectedLogins = ConcurrentHashMap<Int, Pair<String, String>>()

    suspend fun version(baseUrl: String, ignoreSsl: Boolean): String =
        rpc(baseUrl, ignoreSsl, "apiinfo.version").jsonPrimitive.content

    suspend fun login(server: ServerEntity, username: String, password: String): String =
        rpc(server.url, server.ignoreSsl, "user.login") {
            put("username", username)
            put("password", password)
        }.jsonPrimitive.content

    suspend fun problems(server: ServerEntity): List<Problem> = session(server) {
        val problems: List<ProblemDto> = call("problem.get") {
            put("output", "eventid", "objectid", "name", "severity", "acknowledged", "clock", "opdata")
            put("selectTags", "extend")
            put("sortfield", "eventid")
            put("sortorder", "DESC")
            put("suppressed", false)
            put("limit", PROBLEM_LIMIT)
        }
        if (problems.isEmpty()) return@session emptyList()

        // Drops problems of disabled triggers and hosts, as the Zabbix UI does.
        val triggers = call<List<TriggerDto>>("trigger.get") {
            put("triggerids", problems.map { it.objectid }.distinct())
            put("output", "triggerid")
            put("selectHosts", "hostid")
            put("monitored", true)
        }.associateBy { it.triggerid }

        val hosts = call<List<HostDto>>("host.get") {
            put("hostids", triggers.values.flatMap { t -> t.hosts.map { it.hostid } }.distinct())
            putHostFields()
        }.associateBy { it.hostid }

        problems.mapNotNull { problem ->
            triggers[problem.objectid]?.let { trigger ->
                problem.toDomain(trigger.hosts.mapNotNull { hosts[it.hostid]?.toProblemHost() })
            }
        }
    }

    suspend fun hosts(server: ServerEntity): List<Host> = session(server) {
        val hosts: List<HostDto> = call("host.get") {
            putHostFields(
                "host", "status",
                *if (version >= V7_0) arrayOf("proxyid", "assigned_proxyid") else arrayOf("proxy_hostid")
            )
            put("selectParentTemplates", "templateid", "name")
            put("selectMacros", "macro", "value")
            put("sortfield", "name")
            put("limit", HOST_LIMIT)
        }
        val proxyIds = hosts.mapNotNull { it.anyProxyId }.distinct()
        val proxyNames = if (proxyIds.isEmpty()) emptyMap() else {
            call<List<ProxyDto>>("proxy.get") {
                put("proxyids", proxyIds)
                put("output", "proxyid", if (version >= V7_0) "name" else "host")
            }.associate { it.proxyid to it.name.ifEmpty { it.host } }
        }
        hosts.map { it.toDomain(proxyNames) }
    }

    suspend fun acknowledge(server: ServerEntity, eventId: String) {
        session(server) {
            call<JsonElement>("event.acknowledge") {
                put("eventids", listOf(eventId))
                put("action", ACTION_ACKNOWLEDGE)
            }
        }
    }

    private inner class Session(val server: ServerEntity, val token: String, val version: ApiVersion) {
        suspend inline fun <reified T> call(
            method: String, crossinline params: JsonObjectBuilder.() -> Unit
        ): T {
            val result = request(method) { params() }
            return withContext(Dispatchers.Default) { json.decodeFromJsonElement<T>(result) }
        }

        suspend fun request(method: String, params: JsonObjectBuilder.() -> Unit): JsonElement {
            val headerAuth = version >= V6_4
            return rpc(
                server.url, server.ignoreSsl, method,
                header = if (headerAuth) "Bearer $token" else null,
                bodyAuth = if (headerAuth) null else token,
                params = params
            )
        }

        fun JsonObjectBuilder.putHostFields(vararg extra: String) {
            val active = if (version >= V6_2) arrayOf("active_available") else emptyArray()
            put("output", "hostid", "name", *active, *extra)
            put("selectInterfaces", "ip", "dns", "port", "type", "main", "available")
            put(if (version >= V6_2) "selectHostGroups" else "selectGroups", "groupid", "name")
        }
    }

    private suspend fun <T> session(server: ServerEntity, block: suspend Session.() -> T): T {
        val version = versions[server.url]
            ?: ApiVersion.parse(version(server.url, server.ignoreSsl)).also { versions[server.url] = it }
        val token = securePrefs.getToken(server.id)
        if (token != null) {
            try {
                return Session(server, token, version).block()
            } catch (e: ZabbixException) {
                if (!e.isAuthError) throw e
            }
        }
        return Session(server, relogin(server, staleToken = token), version).block()
    }

    private suspend fun relogin(server: ServerEntity, staleToken: String?): String =
        loginLocks.getOrPut(server.id) { Mutex() }.withLock {
            // Another request may have renewed the session while this one was waiting.
            securePrefs.getToken(server.id)?.takeIf { it != staleToken }?.let { return it }

            val password = securePrefs.getPassword(server.id) ?: throw AuthRequiredException()
            val credentials = server.username to password
            if (rejectedLogins[server.id] == credentials) throw AuthRequiredException()
            val token = try {
                login(server, server.username, password)
            } catch (e: ZabbixException) {
                rejectedLogins[server.id] = credentials
                throw AuthRequiredException(e.message)
            }
            securePrefs.saveToken(server.id, token)
            token
        }

    private suspend fun rpc(
        baseUrl: String, ignoreSsl: Boolean, method: String,
        header: String? = null, bodyAuth: String? = null,
        params: JsonObjectBuilder.() -> Unit = {}
    ): JsonElement {
        val request = ZabbixRequest(method, buildJsonObject(params), auth = bodyAuth)
        val response = factory.createService(baseUrl, ignoreSsl).call(request, header)
        response.error?.let { throw ZabbixException(it.code, it.message, it.data) }
        return response.result ?: JsonNull
    }

    private companion object {
        val V6_2 = ApiVersion(6, 2)
        val V6_4 = ApiVersion(6, 4)
        val V7_0 = ApiVersion(7, 0)
        const val ACTION_ACKNOWLEDGE = 2

        // shortcut: longer lists are cut silently; add paging when someone monitors more than this.
        const val PROBLEM_LIMIT = 500
        const val HOST_LIMIT = 1000
    }
}

data class ApiVersion(val major: Int, val minor: Int) : Comparable<ApiVersion> {
    override fun compareTo(other: ApiVersion) = compareValuesBy(this, other, { it.major }, { it.minor })

    companion object {
        fun parse(text: String): ApiVersion {
            val parts = text.split('.').map { part -> part.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
            return ApiVersion(parts[0], parts.getOrElse(1) { 0 })
        }
    }
}

private fun JsonObjectBuilder.put(key: String, vararg values: String) = put(key, values.asList())

private fun JsonObjectBuilder.put(key: String, values: List<String>) {
    put(key, buildJsonArray { values.forEach { add(it) } })
}
