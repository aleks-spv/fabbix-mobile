package com.fabbixmb.app.data.local

import androidx.room.*
import com.fabbixmb.app.domain.model.CacheKind
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheDao {
    @Query("SELECT * FROM cache_state WHERE serverId = :serverId")
    fun observeStates(serverId: Int): Flow<List<CacheStateEntity>>

    @Query("SELECT json FROM cache_items WHERE serverId = :serverId AND kind = :kind ORDER BY position")
    suspend fun items(serverId: Int, kind: CacheKind): List<String>

    @Transaction
    suspend fun replace(state: CacheStateEntity, items: List<CacheItemEntity>) {
        deleteItems(state.serverId, state.kind)
        insertItems(items)
        upsertState(state)
    }

    @Transaction
    suspend fun clear(serverId: Int) {
        CacheKind.entries.forEach { deleteItems(serverId, it) }
        deleteStates(serverId)
    }

    @Query("DELETE FROM cache_items WHERE serverId = :serverId AND kind = :kind")
    suspend fun deleteItems(serverId: Int, kind: CacheKind)

    @Query("DELETE FROM cache_state WHERE serverId = :serverId")
    suspend fun deleteStates(serverId: Int)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<CacheItemEntity>)

    @Upsert
    suspend fun upsertState(state: CacheStateEntity)
}
