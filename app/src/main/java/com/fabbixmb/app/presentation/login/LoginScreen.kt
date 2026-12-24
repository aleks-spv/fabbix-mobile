package com.fabbixmb.app.presentation.login

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fabbixmb.app.R
import com.fabbixmb.app.presentation.common.PasswordField
import com.fabbixmb.app.presentation.common.SymbolIcon
import com.fabbixmb.app.presentation.common.errorText

@Composable
fun LoginScreen(serverId: Int, onBack: () -> Unit, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(serverId) { viewModel.load(serverId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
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
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                stringResource(R.string.login_to, state.server?.name.orEmpty()),
                style = MaterialTheme.typography.headlineMediumEmphasized
            )
            OutlinedTextField(
                value = state.username,
                onValueChange = viewModel::setUsername,
                label = { Text(stringResource(R.string.username)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next)
            )
            PasswordField(viewModel.password)
            state.error?.let { Text(context.errorText(it), color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { viewModel.login(onBack) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isLoading && state.username.isNotBlank() && viewModel.password.text.isNotEmpty()
            ) {
                if (state.isLoading) LoadingIndicator(Modifier.size(24.dp)) else Text(stringResource(R.string.login))
            }
        }
    }
}
