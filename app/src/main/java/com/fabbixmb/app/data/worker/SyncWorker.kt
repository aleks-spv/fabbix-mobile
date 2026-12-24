package com.fabbixmb.app.data.worker

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fabbixmb.app.MyApplication
import com.fabbixmb.app.R
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import com.fabbixmb.app.presentation.MainActivity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Keeps the cache warm while the app is closed and alerts about new unacknowledged disasters. */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val zabbixRepo: ZabbixRepository,
    private val serverRepo: ServerRepository,
    private val appPrefs: AppPreferences
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val activeId = appPrefs.activeServerId.first()
        for (server in serverRepo.getAll().first()) {
            if (zabbixRepo.refresh(server, CacheKind.PROBLEMS).isSuccess) notifyDisasters(server)
            if (server.id == activeId) zabbixRepo.refresh(server, CacheKind.HOSTS)
        }
        return Result.success()
    }

    private suspend fun notifyDisasters(server: ServerEntity) {
        val disasters = zabbixRepo.problems(server.id).first()?.items.orEmpty()
            .filter { it.severity == Severity.DISASTER && !it.acknowledged }
        val known = appPrefs.notifiedEvents.first()
        val manager = NotificationManagerCompat.from(context)
        if (disasters.isEmpty()) {
            manager.cancel(server.id)
        } else if (disasters.any { "${server.id}:${it.eventId}" !in known }) {
            if (!canNotify(context)) return
            show(manager, server, disasters)
        }
        appPrefs.setNotifiedEvents(server.id, disasters.map { it.eventId })
    }

    @SuppressLint("MissingPermission") // canNotify() is checked by the caller
    private fun show(manager: NotificationManagerCompat, server: ServerEntity, disasters: List<Problem>) {
        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val lines = NotificationCompat.InboxStyle()
        disasters.take(5).forEach { problem ->
            lines.addLine((problem.hosts.map { it.name } + problem.name).joinToString(" · "))
        }
        manager.notify(
            server.id,
            NotificationCompat.Builder(context, MyApplication.CHANNEL_DISASTER)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.disaster_title, server.name, disasters.size))
                .setContentText(disasters.first().name)
                .setStyle(lines)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(openApp)
                .setAutoCancel(true)
                .build()
        )
    }

    companion object {
        private const val WORK_NAME = "sync"

        fun schedule(context: Context) {
            val workManager = WorkManager.getInstance(context)
            // Version 1.0 queued one more copy of this worker on every launch.
            workManager.cancelAllWorkByTag("com.fabbixmb.app.data.worker.DisasterCheckWorker")
            workManager.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                    .build()
            )
        }
    }
}

internal fun canNotify(context: Context) = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
    PackageManager.PERMISSION_GRANTED
