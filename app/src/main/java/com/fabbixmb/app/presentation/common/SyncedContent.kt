package com.fabbixmb.app.presentation.common

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fabbixmb.app.R
import com.fabbixmb.app.data.remote.AuthRequiredException

/** Sync status of the visible tab and what the user can do about it. */
@Immutable
data class SyncUi(
    val running: Boolean,
    val error: Throwable?,
    val onRefresh: () -> Unit,
    val onLogin: () -> Unit
)

/**
 * Shows [data] whenever there is any, however old. The full-screen loader appears only before the very first
 * sync, and errors never replace data already on screen.
 */
@Composable
fun <T : Any> SyncedContent(data: T?, sync: SyncUi, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val context = LocalContext.current
    if (data == null) {
        if (sync.error != null && !sync.running) {
            val auth = sync.error is AuthRequiredException
            MessageState(
                icon = if (auth) R.drawable.sym_login else R.drawable.sym_cloud_off,
                title = context.errorText(sync.error),
                modifier = modifier,
                action = {
                    Button(onClick = if (auth) sync.onLogin else sync.onRefresh) {
                        Text(stringResource(if (auth) R.string.login else R.string.retry))
                    }
                }
            )
        } else {
            Box(modifier.fillMaxSize(), Alignment.Center) { ContainedLoadingIndicator(Modifier.size(72.dp)) }
        }
        return
    }

    Column(modifier.fillMaxSize()) {
        if (sync.error != null) ErrorBanner(sync, context.errorText(sync.error))

        // Background syncs must not pull the indicator down: only the user's own gesture does.
        var pulled by remember { mutableStateOf(false) }
        LaunchedEffect(sync.running) { if (!sync.running) pulled = false }
        val pullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = pulled && sync.running,
            onRefresh = { pulled = true; sync.onRefresh() },
            state = pullState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullState,
                    isRefreshing = pulled && sync.running,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        ) { content(data) }
    }
}

@Composable
private fun ErrorBanner(sync: SyncUi, message: String) {
    val auth = sync.error is AuthRequiredException
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = MaterialTheme.shapes.large
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            SymbolIcon(if (auth) R.drawable.sym_login else R.drawable.sym_cloud_off, null, Modifier.size(20.dp))
            Text(
                stringResource(R.string.offline_data, message),
                Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp),
                style = MaterialTheme.typography.bodySmall
            )
            TextButton(
                onClick = if (auth) sync.onLogin else sync.onRefresh,
                enabled = !sync.running,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer)
            ) {
                Text(stringResource(if (auth) R.string.login else R.string.retry))
            }
        }
    }
}
