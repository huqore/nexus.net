package net.nexus.app.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CdnPingTest {
    private fun read(s: String) = s.byteInputStream()

    @Test fun twoAnswersOnOneConnection() {
        val i = read("HTTP/1.1 400 Bad Request\r\nServer: nginx\r\ncontent-length: 3\r\n\r\nbadHTTP/1.1 502 Bad Gateway\r\nContent-Length: 0\r\n\r\n")
        CdnPing.answer(i)!!.let { assertEquals(400, it.status); assertTrue(it.reusable) }
        assertEquals(502, CdnPing.answer(i)!!.status)
        assertNull(CdnPing.answer(i))
    }

    @Test fun theConnectionIsNotReusedWhenTheEndIsUnknown() {
        assertFalse(CdnPing.answer(read("HTTP/1.1 404 Not Found\r\nTransfer-Encoding: chunked\r\n\r\n0\r\n\r\n"))!!.reusable)
        assertFalse(CdnPing.answer(read("HTTP/1.1 404 Not Found\r\nConnection: close\r\nContent-Length: 0\r\n\r\n"))!!.reusable)
        assertNull(CdnPing.answer(read("nonsense")))
    }
}
