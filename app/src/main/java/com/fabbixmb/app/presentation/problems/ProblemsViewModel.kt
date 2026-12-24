package com.fabbixmb.app.presentation.problems

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.domain.repository.ServerRepository
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProblemsState(
    val total: Int,
    val counts: Map<Severity, Int>,
    /** After the severity filter and the search. */
    val visible: List<Problem>
)

data class AckState(val running: Boolean = false, val error: Throwable? = null)

@HiltViewModel
class ProblemsViewModel @Inject constructor(
    private val zabbixRepo: ZabbixRepository,
    private val serverRepo: ServerRepository,
    private val appPrefs: AppPreferences
) : ViewModel() {

    private val _severity = MutableStateFlow<Severity?>(null)
    val severity = _severity.asStateFlow()

    val query = TextFieldState()

    private val _ack = MutableStateFlow(AckState())
    val ack = _ack.asStateFlow()

    val state: StateFlow<ProblemsState?> = combine(
        appPrefs.activeServerId.filterNotNull().flatMapLatest(zabbixRepo::problems), _severity, snapshotFlow { query.text.trim().toString() }
    ) { problems, severity, query ->
        problems?.items?.let { all ->
            ProblemsState(
                total = all.size,
                counts = all.groupingBy { it.severity }.eachCount(),
                visible = all.filter { (severity == null || it.severity == severity) && it.matches(query) }
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setSeverity(severity: Severity?) { _severity.value = severity }
    fun clearAckError() { _ack.update { it.copy(error = null) } }

    fun acknowledge(problem: Problem) {
        if (_ack.value.running) return
        _ack.value = AckState(running = true)
        viewModelScope.launch {
            val server = appPrefs.activeServerId.first()?.let { serverRepo.getById(it) }
            val error = server?.let { zabbixRepo.acknowledge(it, problem.eventId).exceptionOrNull() }
            if (server != null && error == null) zabbixRepo.refresh(server, CacheKind.PROBLEMS)
            _ack.value = AckState(error = error)
        }
    }

    private fun Problem.matches(query: String) = query.isEmpty() ||
        name.contains(query, ignoreCase = true) ||
        hosts.any { it.name.contains(query, ignoreCase = true) || it.address.contains(query) }
}
