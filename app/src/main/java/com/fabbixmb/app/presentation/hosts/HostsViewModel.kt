package com.fabbixmb.app.presentation.hosts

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

    private val _query = MutableStateFlow("")
    val query = _query.asStateFlow()

    val state: StateFlow<HostsState?> = combine(
        appPrefs.activeServerId.filterNotNull().flatMapLatest(zabbixRepo::hosts), _query
    ) { hosts, query ->
        hosts?.items?.let { all -> HostsState(all.size, all.filter { it.matches(query.trim()) }) }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setQuery(query: String) { _query.value = query }

    private fun Host.matches(query: String) = query.isEmpty() ||
        visibleName.contains(query, ignoreCase = true) ||
        technicalName.contains(query, ignoreCase = true) ||
        interfaces.any { it.ip.contains(query) || it.dns.contains(query, ignoreCase = true) }
}
