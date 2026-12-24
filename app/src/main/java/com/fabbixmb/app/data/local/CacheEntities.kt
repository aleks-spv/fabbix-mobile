package com.fabbixmb.app.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import com.fabbixmb.app.domain.model.CacheKind

// One row per item, not one blob per list: a row over 2 MB does not fit SQLite's CursorWindow.
@Entity(
    tableName = "cache_items",
    primaryKeys = ["serverId", "kind", "itemId"],
    foreignKeys = [ForeignKey(
        entity = ServerEntity::class, parentColumns = ["id"], childColumns = ["serverId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class CacheItemEntity(
    val serverId: Int,
    val kind: CacheKind,
    val itemId: String,
    val position: Int,
    val json: String
)

@Entity(
    tableName = "cache_state",
    primaryKeys = ["serverId", "kind"],
    foreignKeys = [ForeignKey(
        entity = ServerEntity::class, parentColumns = ["id"], childColumns = ["serverId"],
        onDelete = ForeignKey.CASCADE
    )]
)
data class CacheStateEntity(
    val serverId: Int,
    val kind: CacheKind,
    val updatedAt: Long
)
