package com.fabbixmb.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fabbixmb.app.data.local.AppDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class MigrationTest {
    @Test
    fun `servers saved by version 1 survive the upgrade`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.openOrCreateDatabase(AppDatabase.NAME, Context.MODE_PRIVATE, null).use { v1 ->
            v1.execSQL(
                "CREATE TABLE `servers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                    "`url` TEXT NOT NULL, `username` TEXT NOT NULL, `hasPassword` INTEGER NOT NULL, " +
                    "`ignoreSsl` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)"
            )
            v1.execSQL("INSERT INTO servers VALUES (7, 'Prod', 'https://zbx.lan', 'admin', 1, 1, 0)")
            v1.version = 1
        }

        val db = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(AppDatabase.MIGRATION_1_2)
            .build()
        val server = db.serverDao().getAll().first().single()
        db.close()

        assertEquals(7, server.id)
        assertEquals("https://zbx.lan", server.url)
    }
}
