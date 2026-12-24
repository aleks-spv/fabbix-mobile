package com.fabbixmb.app.presentation.problems

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.domain.model.Problem
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.presentation.common.*
import com.fabbixmb.app.theme.OnSeverity

@Composable
fun ProblemsScreen(sync: SyncUi, viewModel: ProblemsViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val severity by viewModel.severity.collectAsStateWithLifecycle()
    val ack by viewModel.ack.collectAsStateWithLifecycle()
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        SearchField(viewModel.query)
        state?.let { SeverityFilter(it, severity, viewModel::setSeverity) }
        SyncedContent(state, sync) { data ->
            ProblemList(data, onClick = { openedId = it.eventId }, filter = severity to viewModel.query.text.toString())
        }
    }

    // Looked up by id, so the sheet follows background syncs and closes when the problem is gone.
    state?.visible?.firstOrNull { it.eventId == openedId }?.let { problem ->
        ModalBottomSheet(onDismissRequest = { openedId = null; viewModel.clearAckError() }) {
            ProblemDetails(problem, ack, onAcknowledge = { viewModel.acknowledge(problem) })
        }
    }
}

@Composable
private fun SeverityFilter(state: ProblemsState, selected: Severity?, onSelect: (Severity?) -> Unit) {
    val severities = remember(state.counts, selected) {
        Severity.entries.reversed().filter { it in state.counts || it == selected }
    }
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selected == null,
                onClick = { onSelect(null) },
                label = { Text("${stringResource(R.string.all)} · ${state.total}") }
            )
        }
        items(severities) { severity ->
            FilterChip(
                selected = selected == severity,
                onClick = { onSelect(if (selected == severity) null else severity) },
                label = { Text("${stringResource(severity.labelRes)} · ${state.counts[severity] ?: 0}") },
                leadingIcon = {
                    Box(Modifier.size(10.dp).background(severity.color, MaterialShapes.Circle.toShape()))
                }
            )
        }
    }
}

@Composable
fun ProblemList(state: ProblemsState, onClick: (Problem) -> Unit, filter: Any? = null) {
    if (state.visible.isEmpty()) {
        EmptyList(state.total == 0, R.string.no_problems, R.drawable.sym_task_alt)
        return
    }
    CardGrid(filter) {
        items(state.visible, key = { it.eventId }) { problem ->
            ProblemCard(problem, onClick = { onClick(problem) }, modifier = Modifier.animateItem())
        }
    }
}

@Composable
fun ProblemCard(problem: Problem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val severityLabel = stringResource(problem.severity.labelRes)
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(problem.severity.color))
            Column(
                Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row {
                    Text(
                        problem.name,
                        Modifier.weight(1f).alignByBaseline(),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        context.formatDuration(problem.clock),
                        Modifier.alignByBaseline(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(problem.severity.shortLabelRes),
                        Modifier
                            .background(problem.severity.color, CircleShape)
                            .padding(horizontal = 6.dp)
                            .semantics { contentDescription = severityLabel },
                        style = MaterialTheme.typography.labelSmall,
                        color = OnSeverity,
                        maxLines = 1
                    )
                    Text(
                        problem.hosts.joinToString { host ->
                            listOf(host.name, host.address).filter { it.isNotEmpty() }.distinct().joinToString(" · ")
                        },
                        Modifier.weight(1f).padding(horizontal = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (problem.acknowledged) {
                        SymbolIcon(
                            R.drawable.sym_task_alt, stringResource(R.string.acknowledged),
                            Modifier.size(16.dp), MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProblemDetails(problem: Problem, ack: AckState, onAcknowledge: () -> Unit) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SeverityBadge(problem.severity)
        Text(problem.name, style = MaterialTheme.typography.titleLargeEmphasized)

        if (problem.acknowledged) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SymbolIcon(R.drawable.sym_task_alt, null, Modifier.size(20.dp), MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.acknowledged), color = MaterialTheme.colorScheme.primary)
            }
        } else {
            Button(onClick = onAcknowledge, enabled = !ack.running, modifier = Modifier.fillMaxWidth()) {
                if (ack.running) LoadingIndicator(Modifier.size(24.dp)) else Text(stringResource(R.string.acknowledge))
            }
        }
        ack.error?.let { Text(context.errorText(it), color = MaterialTheme.colorScheme.error) }

        if (problem.hosts.isNotEmpty()) {
            SectionTitle(stringResource(R.string.affected_hosts))
            problem.hosts.forEach { host ->
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StatusDot(host.availability)
                        Spacer(Modifier.width(12.dp))
                        CopyRow(host.name)
                    }
                    if (host.address.isNotEmpty()) {
                        CopyRow(host.address, Modifier.padding(start = 24.dp), monospace = true)
                    }
                    if (host.groups.isNotEmpty()) {
                        Text(
                            host.groups.joinToString(),
                            Modifier.padding(start = 24.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Fact(stringResource(R.string.started_at), formatFull(problem.clock), Modifier.weight(1f))
            Fact(stringResource(R.string.duration), context.formatDuration(problem.clock), Modifier.weight(1f))
        }
        if (problem.opdata.isNotBlank()) CopyRow(problem.opdata, label = stringResource(R.string.operational_data))
        CopyRow(problem.eventId, label = stringResource(R.string.event_id), monospace = true)

        if (problem.tags.isNotEmpty()) {
            Column {
                SectionTitle(stringResource(R.string.tags))
                problem.tags.forEach { tag ->
                    CopyRow(if (tag.value.isBlank()) tag.tag else "${tag.tag}: ${tag.value}")
                }
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}
