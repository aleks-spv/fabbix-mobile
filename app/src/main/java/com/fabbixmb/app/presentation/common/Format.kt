package com.fabbixmb.app.presentation.common

import android.content.Context
import com.fabbixmb.app.R
import com.fabbixmb.app.data.remote.AuthRequiredException
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.net.UnknownServiceException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.net.ssl.SSLException

private val TIME = DateTimeFormatter.ofPattern("HH:mm")
private val DATE_TIME = DateTimeFormatter.ofPattern("dd.MM HH:mm")
private val FULL = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

private fun local(epochSeconds: Long) = Instant.ofEpochSecond(epochSeconds).atZone(ZoneId.systemDefault())

/** "14:32" today, "19.06 14:32" on any other day. */
fun formatShort(epochSeconds: Long): String {
    val time = local(epochSeconds)
    return time.format(if (time.toLocalDate() == LocalDate.now()) TIME else DATE_TIME)
}

fun formatFull(epochSeconds: Long): String = local(epochSeconds).format(FULL)

fun Context.formatDuration(sinceEpochSeconds: Long): String {
    val minutes = ((System.currentTimeMillis() / 1000 - sinceEpochSeconds) / 60).coerceAtLeast(0).toInt()
    val hours = minutes / 60
    return when {
        hours >= 24 -> getString(R.string.duration_days, hours / 24, hours % 24)
        hours > 0 -> getString(R.string.duration_hours, hours, minutes % 60)
        else -> getString(R.string.duration_minutes, minutes)
    }
}

fun Context.errorText(error: Throwable): String = when (error) {
    is AuthRequiredException -> error.message ?: getString(R.string.login_required)
    is UnknownServiceException -> getString(R.string.http_unsupported)
    is SSLException -> getString(R.string.error_ssl)
    is HttpException if error.code() >= 500 -> getString(R.string.error_server, error.code())
    is HttpException, is SerializationException -> getString(R.string.error_not_zabbix)
    is IOException -> getString(R.string.error_offline)
    else -> error.message ?: error.javaClass.simpleName
}
