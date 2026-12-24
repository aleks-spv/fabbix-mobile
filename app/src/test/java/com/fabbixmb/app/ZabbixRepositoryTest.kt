package com.fabbixmb.app

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fabbixmb.app.data.local.AppDatabase
import com.fabbixmb.app.data.local.SecurePreferences
import com.fabbixmb.app.data.local.ServerEntity
import com.fabbixmb.app.data.remote.AuthRequiredException
import com.fabbixmb.app.data.remote.ZabbixApiClientFactory
import com.fabbixmb.app.data.remote.ZabbixRemote
import com.fabbixmb.app.data.repository.ZabbixRepositoryImpl
import com.fabbixmb.app.di.appJson
import com.fabbixmb.app.domain.model.CacheKind
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.Severity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import mockwebserver3.Dispatcher
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.RecordedRequest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ZabbixRepositoryTest {
    private data class Call(val method: String, val body: String, val header: String?)

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val plainPrefs = context.getSharedPreferences("test", Context.MODE_PRIVATE)
    private val prefs = SecurePreferences { plainPrefs }
    private val repo = ZabbixRepositoryImpl(
        ZabbixRemote(ZabbixApiClientFactory(appJson), prefs, appJson), db.cacheDao(), db.serverDao(), prefs, appJson
    )
    private val web = MockWebServer()
    private val calls = CopyOnWriteArrayList<Call>()

    private var version = "7.0.4"
    private var validToken = "fresh"
    private var password = "secret"
    private var online = true
    private lateinit var server: ServerEntity

    @Before
    fun setUp() = runBlocking {
        web.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                if (!online) return MockResponse(code = 503)
                val body = request.body!!.utf8()
                val method = appJson.parseToJsonElement(body).jsonObject["method"]!!.jsonPrimitive.content
                calls += Call(method, body, request.headers["Authorization"])
                return MockResponse(body = answer(calls.last()))
            }
        }
        web.start()
        val draft = ServerEntity(
            name = "Test", url = web.url("/zabbix").toString(), username = "admin", hasPassword = true, ignoreSsl = false
        )
        server = draft.copy(id = db.serverDao().insert(draft).toInt())
        prefs.savePassword(server.id, "secret")
        prefs.saveToken(server.id, "fresh")
    }

    @After
    fun tearDown() {
        web.close()
        db.close()
    }

    private fun answer(call: Call): String {
        val anonymous = call.method == "apiinfo.version" || call.method == "user.login"
        if (!anonymous && call.header != "Bearer $validToken" && "\"auth\":\"$validToken\"" !in call.body) {
            return error("Session terminated, re-login, please.")
        }
        return when (call.method) {
            "apiinfo.version" -> """{"result":"$version"}"""
            "user.login" ->
                if ("\"password\":\"$password\"" in call.body) """{"result":"$validToken"}"""
                else error("Incorrect user name or password or account is temporarily blocked.")
            "problem.get" -> """{"result":[{"eventid":"10","objectid":"20","name":"Disk is full","severity":"5",
                "acknowledged":"0","clock":"1700000000","opdata":"99 %","tags":[{"tag":"scope","value":"capacity"}]}]}"""
            "trigger.get" -> """{"result":[{"triggerid":"20","hosts":[{"hostid":"30","name":"db-1"}]}]}"""
            "host.get" -> """{"result":[{"hostid":"30","host":"db-1.lan","name":"db-1","status":"0",
                "active_available":"0","proxyid":"0","proxy_hostid":"0",
                "interfaces":[{"ip":"10.0.0.9","dns":"","port":"161","type":"2","main":"0","available":"1"},
                              {"ip":"10.0.0.5","dns":"","port":"10050","type":"1","main":"1","available":"1"}],
                "parentTemplates":[{"templateid":"1","name":"Linux by Zabbix agent"}],
                "macros":[{"macro":"{${'$'}SECRET}"}],"hostgroups":[{"groupid":"1","name":"Databases"}]}]}"""
            else -> error("unexpected ${call.method}")
        }
    }

    private fun error(text: String) =
        """{"error":{"code":-32602,"message":"Invalid params.","data":"$text"}}"""

    private fun methods() = calls.map { it.method }

    @Test
    fun `cached data stays readable when the server is down`() = runBlocking {
        assertNull("nothing is cached before the first sync", repo.problems(server.id).first())
        repo.refresh(server, CacheKind.PROBLEMS).getOrThrow()

        online = false
        assertTrue(repo.refresh(server, CacheKind.PROBLEMS).isFailure)

        val problem = repo.problems(server.id).first()!!.items.single()
        assertEquals("Disk is full", problem.name)
        assertEquals(Severity.DISASTER, problem.severity)
        assertEquals("10.0.0.5", problem.hosts.single().address)
        assertEquals("capacity", problem.tags.single().value)
    }

    @Test
    fun `availability comes from interfaces when active checks are unknown`() = runBlocking {
        repo.refresh(server, CacheKind.HOSTS).getOrThrow()

        val host = repo.hosts(server.id).first()!!.items.single()
        assertEquals(HostAvailability.AVAILABLE, host.availability)
        assertEquals("the main interface goes first", "10.0.0.5", host.address)
        assertEquals(listOf("Linux by Zabbix agent"), host.templates)
        assertNull(host.proxy)
    }

    @Test
    fun `expired session is renewed with the saved password`() = runBlocking {
        prefs.saveToken(server.id, "stale")

        repo.refresh(server, CacheKind.PROBLEMS).getOrThrow()

        assertEquals(1, methods().count { it == "user.login" })
        assertEquals("fresh", prefs.getToken(server.id))
    }

    @Test
    fun `rejected password is not retried on every sync`() = runBlocking {
        prefs.saveToken(server.id, "stale")
        password = "changed on the server"

        repeat(3) {
            assertTrue(repo.refresh(server, CacheKind.PROBLEMS).exceptionOrNull() is AuthRequiredException)
        }
        assertEquals(1, methods().count { it == "user.login" })
    }

    @Test
    fun `token goes to the header on new servers and to the body on old ones`() = runBlocking {
        repo.refresh(server, CacheKind.HOSTS).getOrThrow()
        val modern = calls.last { it.method == "host.get" }
        assertEquals("Bearer fresh", modern.header)
        assertFalse("\"auth\"" in modern.body)
        assertTrue("selectHostGroups" in modern.body)

        version = "6.0.30"
        // Another path, because the version is remembered per address.
        repo.refresh(server.copy(url = web.url("/old").toString()), CacheKind.HOSTS).getOrThrow()
        val old = calls.last { it.method == "host.get" }
        assertNull(old.header)
        assertTrue("\"auth\":\"fresh\"" in old.body)
        assertTrue("selectGroups" in old.body)
        assertTrue("proxy_hostid" in old.body)
    }

    @Test
    fun `deleting a server drops its cache`() = runBlocking {
        repo.refresh(server, CacheKind.PROBLEMS).getOrThrow()
        db.serverDao().delete(server)
        assertNull(repo.problems(server.id).first())
        assertTrue(db.cacheDao().items(server.id, CacheKind.PROBLEMS).isEmpty())
    }
}
