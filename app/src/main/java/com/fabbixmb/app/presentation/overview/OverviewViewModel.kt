package com.fabbixmb.app.presentation.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.domain.repository.ZabbixRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class OverviewData(
    val totalProblems: Int,
    /** Most severe first, only severities that have problems. */
    val severityCounts: List<Pair<Severity, Int>>,
    val recentProblems: List<Problem>,
    /** Null until hosts are synced for the first time. */
    val hosts: Map<HostAvailability, Int>?
)

@HiltViewModel
class OverviewViewModel @Inject constructor(
    zabbixRepo: ZabbixRepository,
    appPrefs: AppPreferences
) : ViewModel() {

    val state: StateFlow<OverviewData?> = appPrefs.activeServerId.filterNotNull().flatMapLatest { id ->
        combine(zabbixRepo.problems(id), zabbixRepo.hosts(id)) { problems, hosts ->
            if (problems == null) return@combine null
            val counts = problems.items.groupingBy { it.severity }.eachCount()
            OverviewData(
                totalProblems = problems.items.size,
                severityCounts = counts.toList().sortedByDescending { it.first.id },
                recentProblems = problems.items.sortedByDescending { it.clock }.take(20),
                hosts = hosts?.items?.filter { it.enabled }?.groupingBy { it.availability }?.eachCount()
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
