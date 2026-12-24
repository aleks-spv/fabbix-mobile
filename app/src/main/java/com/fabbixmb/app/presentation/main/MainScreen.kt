package com.fabbixmb.app.presentation.main

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.presentation.common.SymbolIcon
import com.fabbixmb.app.presentation.common.SyncUi
import com.fabbixmb.app.presentation.common.formatShort
import com.fabbixmb.app.presentation.hosts.HostsScreen
import com.fabbixmb.app.presentation.overview.OverviewScreen
import com.fabbixmb.app.presentation.problems.ProblemsScreen
import com.fabbixmb.app.presentation.problems.ProblemsViewModel

enum class MainTab(@param:DrawableRes val icon: Int, @param:StringRes val labelRes: Int, val kinds: Set<CacheKind>) {
    OVERVIEW(R.drawable.nav_overview, R.string.overview, setOf(CacheKind.PROBLEMS, CacheKind.HOSTS)),
    PROBLEMS(R.drawable.nav_problems, R.string.problems, setOf(CacheKind.PROBLEMS)),
    HOSTS(R.drawable.nav_hosts, R.string.hosts, setOf(CacheKind.HOSTS))
}

@Composable
fun MainScreen(
    onManageServers: () -> Unit,
    onNoServer: () -> Unit,
    onLogin: (Int) -> Unit,
    onSettings: () -> Unit,
    viewModel: MainViewModel = hiltViewModel(),
    problemsViewModel: ProblemsViewModel = hiltViewModel()
) {
    val state = viewModel.state.collectAsStateWithLifecycle().value ?: return
    val sync by viewModel.sync.collectAsStateWithLifecycle()
    val problems by problemsViewModel.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(MainTab.OVERVIEW) }

    val active = state.active
    if (active == null) {
        LaunchedEffect(Unit) { onNoServer() }
        return
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(tab, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.autoRefresh(tab.kinds) }
    }
    RequestNotificationPermission()

    val syncUi = SyncUi(
        running = tab.kinds.any { it in sync.running },
        error = tab.kinds.firstNotNullOfOrNull { sync.errors[it] },
        onRefresh = { viewModel.refresh(tab.kinds) },
        onLogin = { onLogin(active.id) }
    )

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            MainTab.entries.forEach { item ->
                item(
                    selected = tab == item,
                    onClick = { tab = item },
                    icon = { SymbolIcon(item.icon, null, tint = Color.Unspecified) },
                    label = { Text(stringResource(item.labelRes), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    badge = {
                        val count = problems?.total ?: 0
                        // Moved aside, or it covers the exclamation mark of the icon.
                        if (item == MainTab.PROBLEMS && count > 0) Badge(Modifier.offset(x = 9.dp)) { Text(count.toString()) }
                    }
                )
            }
        }
    ) {
        Scaffold(
            topBar = {
                MainTopBar(
                    state = state,
                    syncing = syncUi.running,
                    updatedAt = tab.kinds.mapNotNull { sync.updatedAt[it] }.minOrNull(),
                    onSelectServer = viewModel::selectServer,
                    onManageServers = onManageServers,
                    onSettings = onSettings
                )
            }
        ) { padding ->
            val tabStates = rememberSaveableStateHolder()
            AnimatedContent(
                targetState = tab,
                modifier = Modifier.padding(padding).consumeWindowInsets(padding),
                transitionSpec = { fadeIn() togetherWith fadeOut() }
            ) { current ->
                tabStates.SaveableStateProvider(current) {
                    when (current) {
                        MainTab.OVERVIEW -> OverviewScreen(
                            sync = syncUi,
                            onSeverityClick = { severity ->
                                problemsViewModel.setSeverity(severity)
                                tab = MainTab.PROBLEMS
                            },
                            onHostsClick = { tab = MainTab.HOSTS }
                        )
                        MainTab.PROBLEMS -> ProblemsScreen(syncUi, problemsViewModel)
                        MainTab.HOSTS -> HostsScreen(syncUi)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainTopBar(
    state: MainState,
    syncing: Boolean,
    updatedAt: Long?,
    onSelectServer: (Int) -> Unit,
    onManageServers: () -> Unit,
    onSettings: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        TopAppBar(
            title = {
                Box {
                    Row(
                        Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { menuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f, fill = false)) {
                            Text(
                                state.active?.name.orEmpty(),
                                style = MaterialTheme.typography.titleLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                when {
                                    updatedAt != null -> stringResource(R.string.updated_at, formatShort(updatedAt / 1000))
                                    syncing -> stringResource(R.string.updating)
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        SymbolIcon(R.drawable.sym_expand_more, stringResource(R.string.servers_title))
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        state.servers.forEach { server ->
                            DropdownMenuItem(
                                text = { Text(server.name) },
                                onClick = { menuOpen = false; onSelectServer(server.id) },
                                trailingIcon = if (server.id != state.active?.id) null else {
                                    { SymbolIcon(R.drawable.sym_check, null, tint = MaterialTheme.colorScheme.primary) }
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.manage_servers)) },
                            onClick = { menuOpen = false; onManageServers() },
                            leadingIcon = { SymbolIcon(R.drawable.sym_dns, null) }
                        )
                    }
                }
            },
            actions = {
                IconButton(onClick = onSettings) {
                    SymbolIcon(R.drawable.sym_settings, stringResource(R.string.settings))
                }
            }
        )
        // Drawn over the bar, so the content does not jump on every background sync.
        if (syncing) {
            LinearWavyProgressIndicator(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp))
        }
    }
}

/** Without it Android 13+ silently drops the disaster alerts. */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted && !asked) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
