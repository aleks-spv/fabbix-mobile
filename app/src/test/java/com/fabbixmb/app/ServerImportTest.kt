package com.fabbixmb.app

import com.fabbixmb.app.di.appJson
import com.fabbixmb.app.presentation.settings.readExport
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class ServerImportTest {
    private val export =
        """{"exportDate":"2026-12-24T03:58:00Z","servers":[{"ignoreSsl":true,"name":"zabbix","url":"https://zabbix.example.com","username":"admin"}],"version":1}"""

    private fun read(text: String) = appJson.readExport(text.byteInputStream())

    @Test
    fun `the tail 1_0 left after a shorter export is ignored`() {
        val servers = read(export).also { assertEquals(it, read(export + "ersion\":1}")) }!!.servers
        assertEquals("https://zabbix.example.com", servers.single().url)
    }

    @Test
    fun `a wrong file is reported as such`() {
        assertThrows(SerializationException::class.java) { read("just text") }
        assertThrows(SerializationException::class.java) { read(export.dropLast(20)) }
        assertNull(read(""))
    }
}
