package com.fabbixmb.app.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.R
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.normalizeServerUrl
import com.fabbixmb.app.domain.repository.ServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.DecodeSequenceMode
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeToSequence
import java.io.IOException
import java.io.InputStream
import java.time.Instant
import javax.inject.Inject

@Serializable
data class ServerExportData(
    val version: Int = 1,
    val exportDate: String = "",
    val servers: List<ServerExportEntry> = emptyList()
)

@Serializable
data class ServerExportEntry(
    val name: String = "",
    val url: String = "",
    val username: String = "",
    val ignoreSsl: Boolean = false
)

/** Version 1.0 left the tail of a longer previous export after the new one, so only the first object counts. */
@OptIn(ExperimentalSerializationApi::class)
internal fun Json.readExport(input: InputStream): ServerExportData? =
    decodeToSequence<ServerExportData>(input, DecodeSequenceMode.WHITESPACE_SEPARATED).firstOrNull()

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val appPrefs: AppPreferences,
    private val serverRepo: ServerRepository,
    private val json: Json,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    val refreshInterval = appPrefs.refreshIntervalMs
    val dynamicColor = appPrefs.dynamicColor

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()

    fun setRefreshInterval(ms: Long) {
        viewModelScope.launch { appPrefs.setRefreshInterval(ms) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { appPrefs.setDynamicColor(enabled) }
    }

    fun exportServers(uri: Uri) = report(R.string.export_error) {
        val servers = serverRepo.getAll().first()
        val data = ServerExportData(
            exportDate = Instant.now().toString(),
            servers = servers.map { ServerExportEntry(it.name, it.url, it.username, it.ignoreSsl) }
        )
        val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException()
        output.use { it.write(json.encodeToString(data).toByteArray()) }
        context.getString(R.string.export_success, servers.size)
    }

    fun importServers(uri: Uri) = report(R.string.import_error) {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException()
        val data = try {
            input.use { json.readExport(it) }
        } catch (_: SerializationException) {
            null
        } ?: return@report context.getString(R.string.import_bad_file)

        // Importing the same file twice must not duplicate servers.
        val known = serverRepo.getAll().first().mapTo(mutableSetOf()) { it.url to it.username }
        var imported = 0
        for (entry in data.servers) {
            val url = normalizeServerUrl(entry.url) ?: continue
            if (!known.add(url to entry.username)) continue
            serverRepo.save(
                ServerEntity(
                    name = entry.name.ifBlank { url }, url = url, username = entry.username,
                    hasPassword = false, ignoreSsl = entry.ignoreSsl
                ),
                password = ""
            )
            imported++
        }
        context.getString(R.string.import_success, imported)
    }

    fun clearMessage() { _message.value = null }

    private fun report(errorText: Int, block: suspend () -> String) {
        viewModelScope.launch {
            _message.value = try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.getString(errorText, e.message.orEmpty())
            }
        }
    }
}
