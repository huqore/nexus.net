package net.nexus.app.diag

import net.nexus.app.ui.Perf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class StartGuardTest {
    @Test fun `one death turns on plain graphics, two bring the rescue screen`() {
        assertEquals(StartGuard.Mode.NORMAL, StartGuard.modeFor(0, keptSafe = false))
        assertEquals(StartGuard.Mode.SAFE, StartGuard.modeFor(1, keptSafe = false))
        assertEquals(StartGuard.Mode.SAFE, StartGuard.modeFor(0, keptSafe = true))
        assertEquals(StartGuard.Mode.RESCUE, StartGuard.modeFor(2, keptSafe = true))
    }

    @Test fun `entry-level graphics chips are told from the stronger ones`() {
        for (weak in listOf("PowerVR Rogue GE8320", "Mali-G52 MC2", "Mali-G52", "Mali-G31", "Mali-T830", "Adreno (TM) 506", "Adreno (TM) 610")) assertTrue(weak, Perf.weakGpu(weak))
        for (ok in listOf("", "Mali-G57 MC2", "Mali-G68", "Mali-G610", "Mali-G710", "Mali-G715-Immortalis MC11", "Adreno (TM) 619", "Adreno (TM) 650", "Adreno (TM) 740", "Xclipse 920")) assertFalse(ok, Perf.weakGpu(ok))
    }

    private class Msg {
        val out = ByteArrayOutputStream()
        fun num(v: Long) { var x = v; while (x and 0x7FL.inv() != 0L) { out.write(((x and 0x7F) or 0x80).toInt()); x = x ushr 7 }; out.write(x.toInt()) }
        fun int(n: Int, v: Long) { num((n shl 3).toLong()); num(v) }
        fun text(n: Int, v: String) = bytes(n, v.toByteArray())
        fun bytes(n: Int, v: ByteArray) { num((n shl 3 or 2).toLong()); num(v.size.toLong()); out.write(v) }
        fun msg(n: Int, f: Msg.() -> Unit) = bytes(n, Msg().apply(f).out.toByteArray())
    }

    @Test fun `a native crash record gives the signal and the stack of the fallen thread only`() {
        val b = Msg().apply {
            int(5, 100); int(6, 4021)
            msg(10) { int(1, 11); text(2, "SIGSEGV"); int(3, 1); text(4, "SEGV_MAPERR") }
            text(14, "shader compile failed")
            msg(16) { int(1, 100); msg(2) { int(1, 100); text(2, "main"); msg(4) { int(1, 1); text(6, "/system/lib64/libc.so") } } }
            msg(16) { int(1, 4021); msg(2) { int(1, 4021); text(2, "RenderThread"); msg(4) { int(1, 0x1f3c); text(4, "glLinkProgram"); text(6, "/vendor/lib64/egl/libGLES_mali.so") } } }
            text(18, "private log")
        }.out.toByteArray()
        assertEquals("signal: SIGSEGV SEGV_MAPERR\nabort: shader compile failed\nthread: RenderThread\n  libGLES_mali.so +0x1f3c  glLinkProgram", Tombstone.read(b))
        assertNull(Tombstone.read(byteArrayOf(0x12, 0x7F, 1)))
    }
}
