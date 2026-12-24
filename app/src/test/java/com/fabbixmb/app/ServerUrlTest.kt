package com.fabbixmb.app

import com.fabbixmb.app.domain.model.normalizeServerUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerUrlTest {
    @Test
    fun `accepts what users type`() {
        assertEquals("https://zbx.lan", normalizeServerUrl("zbx.lan"))
        assertEquals("https://zbx.lan/zabbix", normalizeServerUrl(" https://zbx.lan/zabbix/ "))
        assertEquals("https://zbx.lan/zabbix", normalizeServerUrl("https://zbx.lan/zabbix/api_jsonrpc.php/"))
        assertEquals("http://10.0.0.1:8080", normalizeServerUrl("http://10.0.0.1:8080"))
    }

    @Test
    fun `rejects what is not a URL`() {
        assertNull(normalizeServerUrl("  "))
        assertNull(normalizeServerUrl("my server"))
        assertNull(normalizeServerUrl("ftp://zbx.lan"))
    }
}
