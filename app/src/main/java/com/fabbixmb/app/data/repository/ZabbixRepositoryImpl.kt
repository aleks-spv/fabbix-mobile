package com.fabbixmb.app.data.repository

import com.fabbixmb.app.data.local.CacheDao
import com.fabbixmb.app.data.local.CacheItemEntity
import com.fabbixmb.app.data.local.CacheStateEntity
import com.fabbixmb.app.data.local.SecurePreferences
import com.fabbixmb.app.data.local.ServerDao
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.data.remote.ZabbixRemote
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.model.Cached
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.repository.ZabbixRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ZabbixRepositoryImpl @Inject constructor(
    private val remote: ZabbixRemote,
    private val cacheDao: CacheDao,
    private val serverDao: ServerDao,
    private val securePrefs: SecurePreferences,
    private val json: Json
) : ZabbixRepository {

    override fun problems(serverId: Int) = cached(serverId, CacheKind.PROBLEMS, Problem.serializer())
    override fun hosts(serverId: Int) = cached(serverId, CacheKind.HOSTS, Host.serializer())

    override fun updatedAt(serverId: Int): Flow<Map<CacheKind, Long>> =
        cacheDao.observeStates(serverId).map { states -> states.associate { it.kind to it.updatedAt } }

    override suspend fun refresh(server: ServerEntity, kind: CacheKind): Result<Unit> = resultOf {
        when (kind) {
            CacheKind.PROBLEMS -> store(server.id, kind, remote.problems(server), Problem.serializer()) { it.eventId }
            CacheKind.HOSTS -> store(server.id, kind, remote.hosts(server), Host.serializer()) { it.hostId }
        }
    }

    override suspend fun acknowledge(server: ServerEntity, eventId: String): Result<Unit> =
        resultOf { remote.acknowledge(server, eventId) }

    override suspend fun login(server: ServerEntity, username: String, password: String): Result<Unit> = resultOf {
        val token = remote.login(server, username, password)
        serverDao.update(server.copy(username = username, hasPassword = true))
        securePrefs.savePassword(server.id, password)
        securePrefs.saveToken(server.id, token)
    }

    override suspend fun testConnection(baseUrl: String, ignoreSsl: Boolean): Result<String> =
        resultOf { remote.version(baseUrl, ignoreSsl) }

    // The items are read after the sync state changed, so a first sync never shows up as an empty list.
    private fun <T> cached(serverId: Int, kind: CacheKind, serializer: KSerializer<T>): Flow<Cached<T>?> =
        updatedAt(serverId)
            .map { it[kind] }
            .distinctUntilChanged()
            .mapLatest { updatedAt ->
                if (updatedAt == null) return@mapLatest null
                try {
                    Cached(cacheDao.items(serverId, kind).map { json.decodeFromString(serializer, it) }, updatedAt)
                } catch (_: SerializationException) {
                    null // Written by an incompatible app version; the next sync replaces it.
                }
            }
            .flowOn(Dispatchers.Default)

    private suspend fun <T> store(
        serverId: Int, kind: CacheKind, items: List<T>, serializer: KSerializer<T>, id: (T) -> String
    ) {
        val rows = withContext(Dispatchers.Default) {
            items.mapIndexed { index, item ->
                CacheItemEntity(serverId, kind, id(item), index, json.encodeToString(serializer, item))
            }
        }
        cacheDao.replace(CacheStateEntity(serverId, kind, System.currentTimeMillis()), rows)
    }

    private suspend fun <T> resultOf(block: suspend () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
