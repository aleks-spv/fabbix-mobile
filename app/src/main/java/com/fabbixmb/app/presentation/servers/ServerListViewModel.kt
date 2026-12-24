package com.fabbixmb.app.presentation.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.repository.ServerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServerListState(val servers: List<ServerEntity>, val activeId: Int?)

@HiltViewModel
class ServerListViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val appPrefs: AppPreferences
) : ViewModel() {

    val state: StateFlow<ServerListState?> = combine(serverRepo.getAll(), appPrefs.activeServerId, ::ServerListState)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun select(server: ServerEntity, onDone: () -> Unit) {
        viewModelScope.launch {
            appPrefs.setActiveServer(server.id)
            onDone()
        }
    }

    fun delete(server: ServerEntity) {
        viewModelScope.launch { serverRepo.delete(server) }
    }
}
