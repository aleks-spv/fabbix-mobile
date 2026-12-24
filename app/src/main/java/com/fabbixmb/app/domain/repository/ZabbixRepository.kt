package com.fabbixmb.app.domain.repository

import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.model.Cached
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.Problem
import kotlinx.coroutines.flow.Flow

/**
 * Screens read only the cached flows (null = never synced); the network is used only by [refresh],
 * which updates the cache and so the flows.
 */
interface ZabbixRepository {
    fun problems(serverId: Int): Flow<Cached<Problem>?>
    fun hosts(serverId: Int): Flow<Cached<Host>?>
    fun updatedAt(serverId: Int): Flow<Map<CacheKind, Long>>

    suspend fun refresh(server: ServerEntity, kind: CacheKind): Result<Unit>
    suspend fun acknowledge(server: ServerEntity, eventId: String): Result<Unit>
    suspend fun login(server: ServerEntity, username: String, password: String): Result<Unit>
    suspend fun testConnection(baseUrl: String, ignoreSsl: Boolean): Result<String>
}
