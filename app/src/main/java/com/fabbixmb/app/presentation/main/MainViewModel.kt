package com.fabbixmb.app.presentation.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainState(val servers: List<ServerEntity>, val active: ServerEntity?)

data class SyncState(
    val running: Set<CacheKind> = emptySet(),
    val errors: Map<CacheKind, Throwable> = emptyMap(),
    val updatedAt: Map<CacheKind, Long> = emptyMap()
)

@HiltViewModel
class MainViewModel @Inject constructor(
    serverRepo: ServerRepository,
    private val zabbixRepo: ZabbixRepository,
    private val appPrefs: AppPreferences
) : ViewModel() {

    private val mainState = combine(serverRepo.getAll(), appPrefs.activeServerId) { servers, id ->
        MainState(servers, servers.firstOrNull { it.id == id })
    }
    val state: StateFlow<MainState?> = mainState.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val activeServer = mainState.map { it.active }.filterNotNull().distinctUntilChanged()

    // Keyed by server: a slow answer from the previous server must not show up on the current one.
    private val running = MutableStateFlow<Set<Pair<Int, CacheKind>>>(emptySet())
    private val errors = MutableStateFlow<Map<Pair<Int, CacheKind>, Throwable>>(emptyMap())

    val sync: StateFlow<SyncState> = activeServer.flatMapLatest { server ->
        combine(running, errors, zabbixRepo.updatedAt(server.id)) { running, errors, updatedAt ->
            SyncState(
                running = running.filter { it.first == server.id }.mapTo(mutableSetOf()) { it.second },
                errors = errors.filterKeys { it.first == server.id }.mapKeys { it.key.second },
                updatedAt = updatedAt
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncState())

    fun selectServer(id: Int) {
        viewModelScope.launch { appPrefs.setActiveServer(id) }
    }

    fun refresh(kinds: Set<CacheKind>) {
        state.value?.active?.let { refresh(it, kinds) }
    }

    /** Runs while [kinds] are on screen. Cancelling it stops the timer, not a download already under way. */
    suspend fun autoRefresh(kinds: Set<CacheKind>) {
        combine(activeServer, appPrefs.refreshIntervalMs, ::Pair).collectLatest { (server, interval) ->
            if (kinds.none { server.id to it in errors.value }) {
                val updatedAt = zabbixRepo.updatedAt(server.id).first()
                val age = System.currentTimeMillis() - kinds.minOf { updatedAt[it] ?: 0L }
                delay((interval - age).coerceIn(0, interval))
            }
            while (true) {
                refresh(server, kinds)
                delay(interval)
            }
        }
    }

    private fun refresh(server: ServerEntity, kinds: Set<CacheKind>) {
        kinds.forEach { kind ->
            val key = server.id to kind
            if (key in running.value) return@forEach
            running.update { it + key }
            viewModelScope.launch {
                val error = zabbixRepo.refresh(server, kind).exceptionOrNull()
                errors.update { if (error == null) it - key else it + (key to error) }
                running.update { it - key }
            }
        }
    }
}
