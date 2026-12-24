package com.fabbixmb.app.domain.repository

import com.fabbixmb.app.data.local.ServerEntity
import kotlinx.coroutines.flow.Flow

interface ServerRepository {
    fun getAll(): Flow<List<ServerEntity>>
    suspend fun getById(id: Int): ServerEntity?
    suspend fun getPassword(id: Int): String?

    /** Inserts when `server.id == 0`, otherwise updates. A blank [password] means "do not store one". */
    suspend fun save(server: ServerEntity, password: String)

    /** Also removes the server's credentials, cached data and active selection. */
    suspend fun delete(server: ServerEntity)
}
