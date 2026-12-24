package com.fabbixmb.app.presentation.overview

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.presentation.common.*
import com.fabbixmb.app.presentation.problems.ProblemCard
import com.fabbixmb.app.theme.OnSeverity

@Composable
fun OverviewScreen(
    sync: SyncUi,
    onSeverityClick: (Severity?) -> Unit,
    onHostsClick: () -> Unit,
    viewModel: OverviewViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SyncedContent(state, sync) { OverviewContent(it, onSeverityClick, onHostsClick) }
}

@Composable
fun OverviewContent(data: OverviewData, onSeverityClick: (Severity?) -> Unit, onHostsClick: () -> Unit) {
    CardGrid {
        item(key = "problems") { ProblemsSummary(data, onSeverityClick) }
        data.hosts?.let { hosts -> item(key = "hosts") { HostsSummary(hosts, onHostsClick) } }
        if (data.recentProblems.isNotEmpty()) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.recent_problems),
                    Modifier.padding(start = 4.dp, top = 8.dp),
                    style = MaterialTheme.typography.titleMediumEmphasized
                )
            }
            items(data.recentProblems, key = { it.eventId }) { problem ->
                ProblemCard(problem, onClick = { onSeverityClick(null) }, modifier = Modifier.animateItem())
            }
        }
    }
}

@Composable
private fun ProblemsSummary(data: OverviewData, onSeverityClick: (Severity?) -> Unit) {
    SummaryCard(R.string.problems, data.totalProblems, onClick = { onSeverityClick(null) }) {
        if (data.totalProblems == 0) {
            Text(
                stringResource(R.string.all_quiet),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                data.severityCounts.forEach { (severity, count) ->
                    val fullLabel = stringResource(severity.labelRes)
                    Surface(
                        onClick = { onSeverityClick(severity) },
                        modifier = Modifier.weight(1f),
                        shape = MaterialTheme.shapes.medium,
                        color = severity.color,
                        contentColor = OnSeverity
                    ) {
                        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(count.toString(), style = MaterialTheme.typography.titleMediumEmphasized)
                            Text(
                                stringResource(severity.shortLabelRes),
                                Modifier.padding(horizontal = 1.dp).semantics { contentDescription = fullLabel },
                                autoSize = TextAutoSize.StepBased(7.sp, MaterialTheme.typography.labelSmall.fontSize),
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HostsSummary(hosts: Map<HostAvailability, Int>, onClick: () -> Unit) {
    SummaryCard(R.string.hosts, hosts.values.sum(), onClick) {
        Row {
            listOf(HostAvailability.AVAILABLE, HostAvailability.UNAVAILABLE, HostAvailability.UNKNOWN).forEach {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(10.dp).background(it.color, CircleShape))
                        Spacer(Modifier.width(6.dp))
                        Text((hosts[it] ?: 0).toString(), style = MaterialTheme.typography.titleLargeEmphasized)
                    }
                    Text(
                        stringResource(it.labelRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(@StringRes title: Int, total: Int, onClick: () -> Unit, content: @Composable () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    total.toString(),
                    style = MaterialTheme.typography.headlineMediumEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            content()
        }
    }
}
