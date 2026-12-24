package com.fabbixmb.app.presentation.hosts

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class HostsState(val total: Int, val visible: List<Host>)

@HiltViewModel
class HostsViewModel @Inject constructor(
    zabbixRepo: ZabbixRepository,
    appPrefs: AppPreferences
) : ViewModel() {

    val query = TextFieldState()

    val state: StateFlow<HostsState?> = combine(
        appPrefs.activeServerId.filterNotNull().flatMapLatest(zabbixRepo::hosts), snapshotFlow { query.text.trim().toString() }
    ) { hosts, query ->
        hosts?.items?.let { all -> HostsState(all.size, all.filter { it.matches(query) }) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun Host.matches(query: String) = query.isEmpty() ||
        visibleName.contains(query, ignoreCase = true) ||
        technicalName.contains(query, ignoreCase = true) ||
        interfaces.any { it.ip.contains(query) || it.dns.contains(query, ignoreCase = true) }
}
