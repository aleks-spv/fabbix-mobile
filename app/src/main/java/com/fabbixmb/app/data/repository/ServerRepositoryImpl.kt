package com.fabbixmb.app.data.repository

import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.data.local.CacheDao
import com.fabbixmb.app.data.local.SecurePreferences
import com.fabbixmb.app.data.local.ServerDao
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.repository.ServerRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ServerRepositoryImpl @Inject constructor(
    private val dao: ServerDao,
    private val cacheDao: CacheDao,
    private val securePrefs: SecurePreferences,
    private val appPrefs: AppPreferences
) : ServerRepository {
    override fun getAll(): Flow<List<ServerEntity>> = dao.getAll()
    override suspend fun getById(id: Int): ServerEntity? = dao.getById(id)
    override suspend fun getPassword(id: Int): String? = securePrefs.getPassword(id)

    override suspend fun save(server: ServerEntity, password: String) {
        val entity = server.copy(hasPassword = password.isNotBlank())
        val old = if (server.id == 0) null else dao.getById(server.id)
        val id = if (old == null) {
            dao.insert(entity).toInt()
        } else {
            dao.update(entity)
            // Another address or account means other data: the old cache and session must not leak into it.
            val accountChanged = old.url != entity.url || old.username != entity.username
            if (accountChanged) cacheDao.clear(entity.id)
            if (accountChanged || securePrefs.getPassword(entity.id).orEmpty() != password) {
                securePrefs.clearToken(entity.id)
            }
            entity.id
        }
        if (password.isNotBlank()) securePrefs.savePassword(id, password) else securePrefs.clearPassword(id)
    }

    override suspend fun delete(server: ServerEntity) {
        dao.delete(server)
        securePrefs.clearPassword(server.id)
        securePrefs.clearToken(server.id)
        appPrefs.clearActiveServer(server.id)
        appPrefs.setNotifiedEvents(server.id, emptyList())
    }
}
