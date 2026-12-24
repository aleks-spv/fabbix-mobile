package com.fabbixmb.app.data.remote.dto

import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.HostInterface
import com.fabbixmb.app.domain.model.HostMacro
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.model.ProblemHost
import com.fabbixmb.app.domain.model.ProblemTag
import com.fabbixmb.app.domain.model.Severity
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class ZabbixRequest(
    val method: String,
    val params: JsonObject,
    /** Only for servers older than 6.4; newer ones take the token from the Authorization header. */
    val auth: String? = null,
    val jsonrpc: String = "2.0",
    val id: Int = 1
)

@Serializable
data class ZabbixResponse(val result: JsonElement? = null, val error: ZabbixError? = null)

@Serializable
data class ZabbixError(val code: Int = 0, val message: String = "", val data: String = "")

@Serializable
data class NamedDto(val name: String = "")

@Serializable
data class HostRefDto(val hostid: String)

@Serializable
data class ProblemDto(
    val eventid: String,
    val objectid: String,
    val name: String = "",
    val severity: Int = 0,
    val acknowledged: Int = 0,
    val clock: Long = 0,
    val opdata: String = "",
    val tags: List<ProblemTag> = emptyList()
) {
    fun toDomain(hosts: List<ProblemHost>) = Problem(
        eventId = eventid,
        name = name,
        severity = Severity.fromId(severity),
        acknowledged = acknowledged == 1,
        clock = clock,
        opdata = opdata,
        hosts = hosts,
        tags = tags
    )
}

@Serializable
data class TriggerDto(val triggerid: String, val hosts: List<HostRefDto> = emptyList())

@Serializable
data class InterfaceDto(
    val ip: String = "",
    val dns: String = "",
    val port: String = "",
    val type: Int = 0,
    val main: Int = 0,
    val available: Int = 0
)

@Serializable
data class MacroDto(val macro: String, val value: String = "")

@Serializable
data class HostDto(
    val hostid: String,
    val host: String = "",
    val name: String = "",
    val status: Int = 0,
    @SerialName("active_available") val activeAvailable: Int = 0,
    val proxyid: String = "0",
    @SerialName("assigned_proxyid") val assignedProxyId: String = "0",
    @SerialName("proxy_hostid") val proxyHostId: String = "0",
    val interfaces: List<InterfaceDto> = emptyList(),
    val parentTemplates: List<NamedDto> = emptyList(),
    val macros: List<MacroDto> = emptyList(),
    val hostgroups: List<NamedDto> = emptyList(),
    val groups: List<NamedDto> = emptyList()
) {
    /** Which field is filled depends on the server version and on proxy groups. */
    val anyProxyId: String?
        get() = listOf(proxyid, assignedProxyId, proxyHostId).firstOrNull { it.isNotEmpty() && it != "0" }

    // active_available covers active agents only; SNMP, IPMI, JMX and passive agents report per interface.
    private val availability: HostAvailability
        get() = HostAvailability.combine(
            (interfaces.map { it.available } + activeAvailable).map(HostAvailability::fromId)
        )

    private val sortedInterfaces: List<HostInterface>
        get() = interfaces.sortedByDescending { it.main }.map { HostInterface(it.ip, it.dns, it.port, it.type) }

    private val groupNames: List<String> get() = (hostgroups + groups).map { it.name }

    fun toDomain(proxyNames: Map<String, String>) = Host(
        hostId = hostid,
        technicalName = host,
        visibleName = name.ifEmpty { host },
        enabled = status == 0,
        availability = availability,
        interfaces = sortedInterfaces,
        groups = groupNames,
        templates = parentTemplates.map { it.name },
        macros = macros.map { HostMacro(it.macro, it.value) },
        proxy = anyProxyId?.let { proxyNames[it] ?: "#$it" }
    )

    fun toProblemHost() = ProblemHost(
        hostId = hostid,
        name = name,
        address = sortedInterfaces.firstOrNull()?.address.orEmpty(),
        availability = availability,
        groups = groupNames
    )
}

@Serializable
data class ProxyDto(val proxyid: String, val name: String = "", val host: String = "")
