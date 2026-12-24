package com.fabbixmb.app.presentation.login

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginState(
    val server: ServerEntity? = null,
    val username: String = "",
    val isLoading: Boolean = false,
    val error: Throwable? = null
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val serverRepo: ServerRepository,
    private val zabbixRepo: ZabbixRepository
) : ViewModel() {

    private val _state = MutableStateFlow(LoginState())
    val state = _state.asStateFlow()
    val password = TextFieldState()

    fun load(serverId: Int) {
        if (_state.value.server != null) return
        viewModelScope.launch {
            val server = serverRepo.getById(serverId) ?: return@launch
            _state.value = LoginState(server, server.username)
            password.setTextAndPlaceCursorAtEnd(serverRepo.getPassword(serverId).orEmpty())
        }
    }

    fun setUsername(username: String) { _state.update { it.copy(username = username) } }

    fun login(onSuccess: () -> Unit) {
        val current = _state.value
        val server = current.server ?: return
        _state.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val error = zabbixRepo.login(server, current.username.trim(), password.text.toString()).exceptionOrNull()
            _state.update { it.copy(isLoading = false, error = error) }
            if (error == null) onSuccess()
        }
    }
}
