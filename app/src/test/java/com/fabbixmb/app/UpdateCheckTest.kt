package com.fabbixmb.app

import com.fabbixmb.app.data.worker.newerVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UpdateCheckTest {
    private val installed = 10_200L // 1.2.0

    private fun release(tag: String, asset: String = "fabbix-mobile.apk") =
        """{"tag_name":"$tag","draft":false,"assets":[{"name":"$asset","size":1}]}"""

    @Test
    fun `only a higher version is offered`() {
        assertEquals("1.2.1", newerVersion(release("v1.2.1"), installed))
        assertEquals("1.10.0", newerVersion(release("v1.10.0"), installed))
        assertEquals("2.0.0", newerVersion(release("v2.0.0"), installed))
        assertNull(newerVersion(release("v1.2.0"), installed))
        assertNull(newerVersion(release("v1.1.99"), installed))
    }

    @Test
    fun `odd tags and releases without an apk are skipped`() {
        assertNull(newerVersion(release("nightly"), installed))
        assertNull(newerVersion(release("v9.0"), installed))
        assertNull(newerVersion(release("v2.0.0-beta"), installed))
        assertNull(newerVersion(release("v2.0.0", asset = "notes.txt"), installed))
        assertNull(newerVersion("""{"tag_name":"v2.0.0","assets":[]}""", installed))
    }
}
