package com.fabbixmb.app.presentation.servers

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.normalizeServerUrl
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class EditServerState(
    val server: ServerEntity = ServerEntity(
        name = "", url = "", username = "", hasPassword = false, ignoreSsl = false
    ),
    val isBusy: Boolean = false,
    val testResult: Result<String>? = null
) {
    val normalizedUrl: String? get() = normalizeServerUrl(server.url)
    val canSave: Boolean
        get() = !isBusy && server.name.isNotBlank() && server.username.isNotBlank() && normalizedUrl != null
}

@HiltViewModel
class EditServerViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val zabbixRepo: ZabbixRepository
) : ViewModel() {

    private val _state = MutableStateFlow(EditServerState())
    val state = _state.asStateFlow()
    val password = TextFieldState()

    fun load(id: Int) {
        if (_state.value.server.id == id) return // Rotation must not discard unsaved edits.
        viewModelScope.launch {
            val server = serverRepo.getById(id) ?: return@launch
            _state.value = EditServerState(server)
            password.setTextAndPlaceCursorAtEnd(serverRepo.getPassword(id).orEmpty())
        }
    }

    fun edit(change: ServerEntity.() -> ServerEntity) {
        _state.update { it.copy(server = it.server.change(), testResult = null) }
    }

    fun testConnection() {
        val url = _state.value.normalizedUrl ?: return
        _state.update { it.copy(isBusy = true, testResult = null) }
        viewModelScope.launch {
            val result = zabbixRepo.testConnection(url, _state.value.server.ignoreSsl)
            _state.update { it.copy(isBusy = false, testResult = result) }
        }
    }

    fun save(onDone: () -> Unit) {
        val current = _state.value
        val url = current.normalizedUrl ?: return
        _state.update { it.copy(isBusy = true) }
        viewModelScope.launch {
            val server = current.server
            serverRepo.save(
                server.copy(name = server.name.trim(), url = url, username = server.username.trim()),
                password.text.toString()
            )
            onDone()
        }
    }
}
