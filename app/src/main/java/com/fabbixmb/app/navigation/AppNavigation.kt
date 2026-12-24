package com.fabbixmb.app.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.fabbixmb.app.presentation.login.LoginScreen
import com.fabbixmb.app.presentation.main.MainScreen
import com.fabbixmb.app.presentation.servers.EditServerScreen
import com.fabbixmb.app.presentation.servers.ServerListScreen
import com.fabbixmb.app.presentation.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable data object Main : NavKey
@Serializable data object ServerList : NavKey
@Serializable data class EditServer(val id: Int?) : NavKey
@Serializable data class Login(val serverId: Int) : NavKey
@Serializable data object Settings : NavKey

@Composable
fun AppNavigation(hasActiveServer: Boolean) {
    val backStack = rememberNavBackStack(if (hasActiveServer) Main else ServerList)
    val back: () -> Unit = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
    // A double tap must not open the same screen twice.
    fun open(key: NavKey) { if (backStack.lastOrNull() != key) backStack.add(key) }
    fun reset(key: NavKey) {
        backStack.add(key)
        while (backStack.size > 1) backStack.removeAt(0)
    }

    NavDisplay(
        backStack = backStack,
        onBack = back,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        entryProvider = entryProvider {
            entry<Main> {
                MainScreen(
                    onManageServers = { open(ServerList) },
                    onNoServer = { reset(ServerList) },
                    onLogin = { open(Login(it)) },
                    onSettings = { open(Settings) }
                )
            }
            entry<ServerList> {
                ServerListScreen(
                    onBack = if (backStack.size > 1) back else null,
                    onAddServer = { open(EditServer(null)) },
                    onEditServer = { open(EditServer(it)) },
                    onServerSelected = { reset(Main) },
                    onSettings = { open(Settings) }
                )
            }
            entry<EditServer> { EditServerScreen(serverId = it.id, onBack = back) }
            entry<Login> { LoginScreen(serverId = it.serverId, onBack = back) }
            entry<Settings> { SettingsScreen(onBack = back) }
        }
    )
}
