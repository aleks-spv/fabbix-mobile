package com.fabbixmb.app.data.worker

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri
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
import com.fabbixmb.app.di.appJson
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Looks for a newer release on GitHub once a day and tells about each version once. */
@HiltWorker
class UpdateWorker @AssistedInject constructor(
    @Assisted private val context: Context,
    @Assisted params: WorkerParameters,
    private val appPrefs: AppPreferences
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val installed = PackageInfoCompat.getLongVersionCode(
            context.packageManager.getPackageInfo(context.packageName, 0)
        )
        val version = try {
            newerVersion(latestRelease(), installed)
        } catch (_: IOException) {
            return Result.failure() // The next daily run tries again.
        } catch (_: SerializationException) {
            return Result.failure()
        }
        if (version != null && version != appPrefs.notifiedVersion.first() && canNotify(context)) {
            show(version)
            appPrefs.setNotifiedVersion(version)
        }
        return Result.success()
    }

    private suspend fun latestRelease(): String = withContext(Dispatchers.IO) {
        OkHttpClient().newCall(Request.Builder().url(LATEST_RELEASE_API).build()).execute().use {
            if (!it.isSuccessful) throw IOException("HTTP ${it.code}")
            it.body.string()
        }
    }

    @SuppressLint("MissingPermission") // canNotify() is checked by the caller
    private fun show(version: String) {
        val openPage = PendingIntent.getActivity(
            context, 0,
            Intent(Intent.ACTION_VIEW, DOWNLOAD_PAGE.toUri()),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // The tag keeps it apart from disaster alerts, whose ids are server ids.
        NotificationManagerCompat.from(context).notify(
            WORK_NAME, 0,
            NotificationCompat.Builder(context, MyApplication.CHANNEL_UPDATES)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.update_title, version))
                .setContentText(context.getString(R.string.update_text))
                .setContentIntent(openPage)
                .setAutoCancel(true)
                .build()
        )
    }

    companion object {
        private const val WORK_NAME = "update"
        private const val LATEST_RELEASE_API = "https://api.github.com/repos/aleks-spv/fabbix-mobile/releases/latest"
        private const val DOWNLOAD_PAGE = "https://github.com/aleks-spv/fabbix-mobile/releases/latest"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS)
                    .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                    .build()
            )
        }
    }
}

@Serializable
private data class ReleaseDto(@SerialName("tag_name") val tag: String = "", val assets: List<AssetDto> = emptyList())

@Serializable
private data class AssetDto(val name: String = "")

/** The version to offer, or null. A release without an APK is still being built, so it does not count yet. */
internal fun newerVersion(releaseJson: String, installedCode: Long): String? {
    val release = appJson.decodeFromString<ReleaseDto>(releaseJson)
    val version = release.tag.removePrefix("v")
    val parts = version.split(".").map { it.toLongOrNull() ?: return null }
    // Same formula as versionCode in app/build.gradle.kts.
    val code = parts.fold(0L) { code, part -> code * 100 + part }
    return version.takeIf { parts.size == 3 && code > installedCode && release.assets.any { it.name.endsWith(".apk") } }
}
