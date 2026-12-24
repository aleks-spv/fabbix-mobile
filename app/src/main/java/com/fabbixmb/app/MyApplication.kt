package com.fabbixmb.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.fabbixmb.app.data.worker.SyncWorker
import com.fabbixmb.app.data.worker.UpdateWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyApplication : Application(), Configuration.Provider {
    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(
                    CHANNEL_DISASTER,
                    getString(R.string.disaster_channel),
                    NotificationManager.IMPORTANCE_HIGH
                ),
                NotificationChannel(
                    CHANNEL_UPDATES,
                    getString(R.string.update_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        )
        SyncWorker.schedule(this)
        UpdateWorker.schedule(this)
    }

    companion object {
        const val CHANNEL_DISASTER = "disaster_alerts"
        const val CHANNEL_UPDATES = "app_updates"
    }
}
