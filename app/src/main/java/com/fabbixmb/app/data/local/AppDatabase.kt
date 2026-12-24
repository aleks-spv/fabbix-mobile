package com.fabbixmb.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ServerEntity::class, CacheItemEntity::class, CacheStateEntity::class],
    version = 2
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun cacheDao(): CacheDao

    companion object {
        const val NAME = "fabbix.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cache_items` (`serverId` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                        "`itemId` TEXT NOT NULL, `position` INTEGER NOT NULL, `json` TEXT NOT NULL, " +
                        "PRIMARY KEY(`serverId`, `kind`, `itemId`), " +
                        "FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cache_state` (`serverId` INTEGER NOT NULL, `kind` TEXT NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`serverId`, `kind`), " +
                        "FOREIGN KEY(`serverId`) REFERENCES `servers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
            }
        }
    }
}
