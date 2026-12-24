package com.fabbixmb.app.di

import android.content.Context
import android.content.SharedPreferences
import androidx.room.Room
import com.fabbixmb.app.data.local.AppDatabase
import com.fabbixmb.app.data.local.CacheDao
import com.fabbixmb.app.data.local.ServerDao
import com.fabbixmb.app.data.local.openEncryptedPreferences
import com.fabbixmb.app.data.repository.ServerRepositoryImpl
import com.fabbixmb.app.data.repository.ZabbixRepositoryImpl
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {
    @Binds
    abstract fun serverRepository(impl: ServerRepositoryImpl): ServerRepository

    @Binds
    abstract fun zabbixRepository(impl: ZabbixRepositoryImpl): ZabbixRepository

    companion object {
        @Provides
        @Singleton
        fun database(@ApplicationContext context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
                .addMigrations(AppDatabase.MIGRATION_1_2)
                .build()

        @Provides
        fun serverDao(db: AppDatabase): ServerDao = db.serverDao()

        @Provides
        fun cacheDao(db: AppDatabase): CacheDao = db.cacheDao()

        @Provides
        @Singleton
        fun securePreferences(@ApplicationContext context: Context): SharedPreferences =
            openEncryptedPreferences(context)

        @Provides
        @Singleton
        fun json(): Json = appJson
    }
}

/** Zabbix sends numbers as strings and adds fields between versions, hence the tolerant settings. */
val appJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    encodeDefaults = true
    explicitNulls = false
}
