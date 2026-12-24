package com.fabbixmb.app.presentation.servers

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.presentation.common.PasswordField
import com.fabbixmb.app.presentation.common.SymbolIcon
import com.fabbixmb.app.presentation.common.errorText

@Composable
fun EditServerScreen(serverId: Int?, onBack: () -> Unit, viewModel: EditServerViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val server = state.server
    val context = LocalContext.current

    LaunchedEffect(serverId) { if (serverId != null) viewModel.load(serverId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (serverId == null) R.string.add_server else R.string.edit_server),
                        style = MaterialTheme.typography.titleLargeEmphasized
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        SymbolIcon(R.drawable.sym_arrow_back, stringResource(R.string.back))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val next = KeyboardOptions(imeAction = ImeAction.Next)
            OutlinedTextField(
                value = server.name, onValueChange = { viewModel.edit { copy(name = it) } },
                label = { Text(stringResource(R.string.server_name)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = next
            )
            val badUrl = server.url.isNotBlank() && state.normalizedUrl == null
            OutlinedTextField(
                value = server.url, onValueChange = { viewModel.edit { copy(url = it) } },
                label = { Text(stringResource(R.string.server_url)) },
                placeholder = { Text("https://zabbix.example.com") },
                isError = badUrl,
                supportingText = if (badUrl) ({ Text(stringResource(R.string.invalid_url)) }) else null,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = next.copy(keyboardType = KeyboardType.Uri)
            )
            OutlinedTextField(
                value = server.username, onValueChange = { viewModel.edit { copy(username = it) } },
                label = { Text(stringResource(R.string.username)) },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                keyboardOptions = next.copy(autoCorrectEnabled = false)
            )
            PasswordField(viewModel.password)

            Row(
                Modifier.fillMaxWidth().toggleable(server.ignoreSsl, role = Role.Switch) { checked ->
                    viewModel.edit { copy(ignoreSsl = checked) }
                }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.ignore_ssl), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(R.string.ignore_ssl_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(16.dp))
                Switch(checked = server.ignoreSsl, onCheckedChange = null)
            }

            state.testResult?.let { result ->
                Text(
                    result.fold({ stringResource(R.string.test_success, it) }, { context.errorText(it) }),
                    color = if (result.isSuccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
            OutlinedButton(
                onClick = viewModel::testConnection,
                enabled = !state.isBusy && state.normalizedUrl != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isBusy) LoadingIndicator(Modifier.size(24.dp)) else Text(stringResource(R.string.test_connection))
            }
            Button(
                onClick = { viewModel.save(onBack) },
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.save)) }
        }
    }
}
