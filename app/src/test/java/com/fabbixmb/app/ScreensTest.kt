package com.fabbixmb.app

import android.app.Application
import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.domain.model.Host
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.HostInterface
import com.fabbixmb.app.presentation.common.SyncUi
import com.fabbixmb.app.presentation.common.SyncedContent
import com.fabbixmb.app.presentation.hosts.HostCard
import com.fabbixmb.app.presentation.servers.ServerListContent
import com.fabbixmb.app.presentation.servers.ServerListState
import com.fabbixmb.app.theme.FabbixTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w411dp-h891dp")
class ScreensTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val server = ServerEntity(
        id = 1, name = "Prod", url = "https://zbx.lan", username = "admin", hasPassword = true, ignoreSsl = false
    )

    @Test
    fun `active server can be edited and deleted`() {
        var edited: ServerEntity? = null
        var deleted: ServerEntity? = null
        compose.setContent {
            FabbixTheme {
                ServerListContent(ServerListState(listOf(server), activeId = 1), {}, { edited = it }, { deleted = it })
            }
        }
        compose.onNodeWithContentDescription("Active server", useUnmergedTree = true).assertIsDisplayed()

        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Edit server").performClick()
        assertEquals(server, edited)

        compose.onNodeWithContentDescription("More options").performClick()
        compose.onNodeWithText("Delete").performClick()
        assertNull("deleting asks first", deleted)
        compose.onNodeWithText("Delete").performClick()
        assertEquals(server, deleted)
    }

    @Test
    fun `expanded host copies its address and templates`() {
        val host = Host(
            hostId = "1", technicalName = "db-1.lan", visibleName = "db-1", enabled = true,
            availability = HostAvailability.AVAILABLE,
            interfaces = listOf(HostInterface("10.0.0.5", "", "10050", 1)),
            templates = listOf("Linux by Zabbix agent")
        )
        compose.setContent { FabbixTheme { HostCard(host) } }
        val clipboard = compose.activity.getSystemService(ClipboardManager::class.java)
        fun copied() = clipboard.primaryClip!!.getItemAt(0).text.toString()

        compose.onNodeWithText("db-1").performClick()
        compose.onNodeWithText("Agent · 10050").performClick()
        assertEquals("10.0.0.5", copied())
        compose.onNodeWithText("Linux by Zabbix agent").performClick()
        assertEquals("Linux by Zabbix agent", copied())
    }

    @Test
    fun `failed sync does not hide data already on screen`() {
        compose.setContent {
            FabbixTheme {
                SyncedContent("cached list", SyncUi(running = false, error = IOException(), {}, {})) {
                    androidx.compose.material3.Text(it)
                }
            }
        }
        compose.onNodeWithText("cached list").assertIsDisplayed()
        compose.onNodeWithText("Showing saved data. Server is unreachable").assertIsDisplayed()
    }
}
