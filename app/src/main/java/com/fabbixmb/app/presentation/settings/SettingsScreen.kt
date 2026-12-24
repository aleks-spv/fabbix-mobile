package com.fabbixmb.app.presentation.settings

import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.data.local.AppPreferences
import com.fabbixmb.app.presentation.common.AppLogo
import com.fabbixmb.app.presentation.common.SectionTitle
import com.fabbixmb.app.presentation.common.SymbolIcon

private val INTERVALS = listOf(
    30_000L to R.string.interval_30s,
    60_000L to R.string.interval_1m,
    300_000L to R.string.interval_5m
)

@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val interval by viewModel.refreshInterval.collectAsStateWithLifecycle(AppPreferences.DEFAULT_REFRESH_MS)
    val dynamicColor by viewModel.dynamicColor.collectAsStateWithLifecycle(false)
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) viewModel.exportServers(uri) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.importServers(uri) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings), style = MaterialTheme.typography.titleLargeEmphasized) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SymbolIcon(R.drawable.sym_arrow_back, stringResource(R.string.back))
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCard(stringResource(R.string.refresh_interval)) {
                ChoiceRow(INTERVALS.map { (ms, label) -> ms to stringResource(label) }, interval, viewModel::setRefreshInterval)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SettingsCard(stringResource(R.string.language)) { LanguageChoice() }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingsCard(stringResource(R.string.appearance)) {
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(dynamicColor, role = Role.Switch, onValueChange = viewModel::setDynamicColor),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.dynamic_color), style = MaterialTheme.typography.bodyLarge)
                            Text(
                                stringResource(R.string.dynamic_color_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(16.dp))
                        Switch(checked = dynamicColor, onCheckedChange = null)
                    }
                }
            }

            SettingsCard(stringResource(R.string.data_management)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { exportLauncher.launch("fabbix_servers.json") }, modifier = Modifier.weight(1f)
                    ) { ButtonContent(R.drawable.sym_upload, stringResource(R.string.export_servers)) }
                    FilledTonalButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)
                    ) { ButtonContent(R.drawable.sym_download, stringResource(R.string.import_servers)) }
                }
                Text(
                    stringResource(R.string.export_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val context = LocalContext.current
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
            Column(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AppLogo(72.dp)
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMediumEmphasized)
                Text(
                    stringResource(R.string.app_version, version),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** The system stores the choice and restarts the screen in the new language. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun LanguageChoice() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(LocaleManager::class.java) }
    var selected by remember { mutableStateOf(manager.applicationLocales.let { if (it.isEmpty) "" else it[0].language }) }
    ChoiceRow(listOf("" to stringResource(R.string.language_auto), "ru" to "Русский", "en" to "English"), selected) { tag ->
        selected = tag
        manager.applicationLocales = LocaleList.forLanguageTags(tag)
    }
}

@Composable
private fun <T> ChoiceRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, (value, label) ->
            ToggleButton(
                checked = selected == value,
                onCheckedChange = { onSelect(value) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                // The default container is the colour of the card behind it.
                colors = ToggleButtonDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shapes = when (index) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                }
            ) { Text(label, maxLines = 1) }
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(title)
            content()
        }
    }
}

@Composable
private fun ButtonContent(icon: Int, text: String) {
    SymbolIcon(icon, null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(text)
}
