package com.fabbixmb.app.presentation.hosts

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.HostInterface
import com.fabbixmb.app.presentation.common.*

@Composable
fun HostsScreen(sync: SyncUi, viewModel: HostsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        SearchField(query, viewModel::setQuery)
        SyncedContent(state, sync) { data ->
            if (data.visible.isEmpty()) {
                EmptyList(data.total == 0, R.string.no_hosts, R.drawable.sym_dns)
            } else {
                CardGrid {
                    items(data.visible, key = { it.hostId }) { HostCard(it, Modifier.animateItem()) }
                }
            }
        }
    }
}

@Composable
fun HostCard(host: Host, modifier: Modifier = Modifier, initiallyExpanded: Boolean = false) {
    var expanded by rememberSaveable { mutableStateOf(initiallyExpanded) }
    Card(
        onClick = { expanded = !expanded },
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            Modifier
                .animateContentSize(MaterialTheme.motionScheme.fastSpatialSpec())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Zabbix does not check a disabled host, so its last known status means nothing.
                StatusDot(if (host.enabled) host.availability else HostAvailability.UNKNOWN)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        host.visibleName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (host.address.isNotEmpty()) {
                        Text(
                            host.address,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!host.enabled) {
                    Text(
                        stringResource(R.string.host_disabled),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.width(8.dp))
                SymbolIcon(
                    R.drawable.sym_expand_more, null,
                    Modifier.rotate(if (expanded) 180f else 0f), MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) HostDetails(host)
        }
    }
}

@Composable
private fun HostDetails(host: Host) {
    val context = LocalContext.current
    val monitoredBy = host.proxy ?: "Zabbix server"
    val monitoredByLabel = stringResource(R.string.monitored_by)

    Column(Modifier.padding(top = 12.dp)) {
        HorizontalDivider(Modifier.padding(bottom = 8.dp))
        CopyRow(host.visibleName, label = stringResource(R.string.host_name))
        if (host.technicalName != host.visibleName) {
            CopyRow(host.technicalName, label = stringResource(R.string.technical_name))
        }
        host.interfaces.forEach { iface ->
            // The address alone is what gets pasted into ssh or ping, so the port stays in the label.
            CopyRow(iface.address, label = iface.title, monospace = true)
            if (iface.ip.isNotEmpty() && iface.dns.isNotEmpty()) CopyRow(iface.dns, label = "DNS", monospace = true)
        }
        CopyRow(monitoredBy, label = monitoredByLabel)

        CopySection(stringResource(R.string.host_groups), host.groups)
        CopySection(stringResource(R.string.templates), host.templates)

        if (host.macros.isNotEmpty()) {
            DetailsTitle(stringResource(R.string.macros), host.macros.size)
            // Zabbix never returns the value of a secret macro.
            host.macros.forEach { CopyRow(it.value.ifEmpty { "••••••" }, label = it.macro, monospace = true, sensitive = true) }
        }

        val templates = stringResource(R.string.templates)
        val groups = stringResource(R.string.host_groups)
        FilledTonalButton(
            // Macros are left out on purpose: they may hold passwords.
            onClick = {
                context.copyToClipboard(
                    buildList {
                        add(host.visibleName)
                        if (host.technicalName != host.visibleName) add(host.technicalName)
                        host.interfaces.forEach { add("${it.title}: ${it.address}") }
                        add("$monitoredByLabel: $monitoredBy")
                        if (host.groups.isNotEmpty()) add("$groups: ${host.groups.joinToString()}")
                        if (host.templates.isNotEmpty()) add("$templates: ${host.templates.joinToString()}")
                    }.joinToString("\n")
                )
            },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        ) {
            SymbolIcon(R.drawable.sym_content_copy, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.copy_all))
        }
    }
}

private val HostInterface.title: String get() = if (port.isEmpty()) typeName else "$typeName · $port"

@Composable
private fun CopySection(title: String, values: List<String>) {
    if (values.isEmpty()) return
    DetailsTitle(title, values.size)
    values.forEach { CopyRow(it) }
}

@Composable
private fun DetailsTitle(title: String, count: Int) {
    SectionTitle("$title · $count", Modifier.padding(top = 12.dp, bottom = 2.dp))
}
