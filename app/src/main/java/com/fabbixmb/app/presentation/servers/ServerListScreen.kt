package com.fabbixmb.app.presentation.servers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.presentation.common.CardGrid
import com.fabbixmb.app.presentation.common.MessageState
import com.fabbixmb.app.presentation.common.SymbolIcon

@Composable
fun ServerListScreen(
    onBack: (() -> Unit)?,
    onAddServer: () -> Unit,
    onEditServer: (Int) -> Unit,
    onServerSelected: () -> Unit,
    onSettings: () -> Unit,
    viewModel: ServerListViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.servers_title), style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            SymbolIcon(R.drawable.sym_arrow_back, stringResource(R.string.back))
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onSettings) {
                        SymbolIcon(R.drawable.sym_settings, stringResource(R.string.settings))
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAddServer,
                // The button hides its text from TalkBack, so the icon carries the name.
                icon = { SymbolIcon(R.drawable.sym_add, stringResource(R.string.add_server)) },
                text = { Text(stringResource(R.string.add_server)) }
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            state?.let { data ->
                ServerListContent(
                    state = data,
                    onSelect = { viewModel.select(it, onServerSelected) },
                    onEdit = { onEditServer(it.id) },
                    onDelete = viewModel::delete
                )
            }
        }
    }
}

@Composable
fun ServerListContent(
    state: ServerListState,
    onSelect: (ServerEntity) -> Unit,
    onEdit: (ServerEntity) -> Unit,
    onDelete: (ServerEntity) -> Unit
) {
    var deleting by remember { mutableStateOf<ServerEntity?>(null) }

    if (state.servers.isEmpty()) {
        MessageState(
            icon = null,
            title = stringResource(R.string.no_servers),
            text = stringResource(R.string.no_servers_hint)
        )
    } else {
        CardGrid {
            items(state.servers, key = { it.id }) { server ->
                ServerCard(
                    server = server,
                    isActive = server.id == state.activeId,
                    onClick = { onSelect(server) },
                    onEdit = { onEdit(server) },
                    onDelete = { deleting = server },
                    modifier = Modifier.animateItem()
                )
            }
        }
    }

    deleting?.let { server ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.delete_server_confirm, server.name)) },
            text = { Text(stringResource(R.string.delete_server_hint)) },
            confirmButton = {
                TextButton(
                    onClick = { deleting = null; onDelete(server) },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun ServerCard(
    server: ServerEntity,
    isActive: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) colors.primaryContainer else colors.surfaceContainer,
            contentColor = if (isActive) colors.onPrimaryContainer else colors.onSurface
        )
    ) {
        Row(
            Modifier.padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The selection mark lives here, away from the menu button.
            Box(
                Modifier.size(48.dp).background(
                    if (isActive) colors.primary else colors.surfaceContainerHighest,
                    (if (isActive) MaterialShapes.Cookie9Sided else MaterialShapes.Circle).toShape()
                ),
                Alignment.Center
            ) {
                if (isActive) {
                    SymbolIcon(R.drawable.sym_check, stringResource(R.string.active_server), tint = colors.onPrimary)
                } else {
                    SymbolIcon(R.drawable.sym_dns, null, tint = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    server.name,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    server.url,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (server.ignoreSsl) {
                    Text(
                        stringResource(R.string.ssl_ignored),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isActive) colors.onPrimaryContainer else colors.error
                    )
                }
            }
            ServerMenu(onEdit, onDelete)
        }
    }
}

@Composable
private fun ServerMenu(onEdit: () -> Unit, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            SymbolIcon(R.drawable.sym_more_vert, stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.edit_server)) },
                onClick = { open = false; onEdit() },
                leadingIcon = { SymbolIcon(R.drawable.sym_edit, null) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete)) },
                onClick = { open = false; onDelete() },
                leadingIcon = { SymbolIcon(R.drawable.sym_delete, null) }
            )
        }
    }
}
