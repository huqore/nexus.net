package net.nexus.app.diag

/**
 * Reads the system's record of a native crash (Android 12+, protobuf from debuggerd): the signal, the abort
 * message and the stack of the thread that fell. Everything else in it (memory, logs) is left out.
 */
internal object Tombstone {
    private class Reader(val b: ByteArray, var at: Int, val end: Int) {
        fun more() = at < end
        fun varint(): Long {
            var v = 0L; var s = 0
            while (true) { val x = b[at++].toInt(); v = v or ((x and 0x7F).toLong() shl s); if (x >= 0) return v; s += 7 }
        }
        /** Calls [on] with the field number and its value: Long, or a Reader for bytes, text and messages. */
        inline fun fields(on: (Int, Any) -> Unit) {
            while (more()) {
                val tag = varint().toInt()
                when (tag and 7) {
                    0 -> on(tag ushr 3, varint())
                    1 -> at += 8
                    2 -> { val n = varint().toInt(); require(n >= 0 && at + n <= end); val r = Reader(b, at, at + n); at += n; on(tag ushr 3, r) }
                    5 -> at += 4
                    else -> error("wire type")
                }
            }
        }
        fun text() = String(b, at, end - at, Charsets.UTF_8)
    }

    fun read(bytes: ByteArray, frames: Int = 24): String? = runCatching {
        var tid = -1L; var signal = ""; var abort = ""
        val threads = ArrayList<Reader>()
        Reader(bytes, 0, bytes.size).fields { n, v ->
            when {
                n == 6 && v is Long -> tid = v
                n == 10 && v is Reader -> { val s = ArrayList<String>(); v.fields { k, x -> if ((k == 2 || k == 4) && x is Reader) s += x.text() }; signal = s.joinToString(" ") }
                n == 14 && v is Reader -> abort = v.text()
                n == 16 && v is Reader -> threads += v
            }
        }
        var body: Reader? = null
        for (entry in threads) { var id = -2L; var t: Reader? = null; entry.fields { k, x -> if (k == 1 && x is Long) id = x; if (k == 2 && x is Reader) t = x }; if (id == tid) body = t }
        buildString {
            append("signal: ").append(signal.ifBlank { "?" })
            if (abort.isNotBlank()) append("\nabort: ").append(abort.take(300))
            var left = frames
            body?.fields { k, x ->
                if (k == 2 && x is Reader) append("\nthread: ").append(x.text())
                if (k == 4 && x is Reader && left-- > 0) {
                    var fn = ""; var file = ""; var pc = 0L
                    x.fields { m, y -> when { m == 1 && y is Long -> pc = y; m == 4 && y is Reader -> fn = y.text(); m == 6 && y is Reader -> file = y.text() } }
                    append("\n  ").append(file.substringAfterLast('/')).append(" +0x").append(java.lang.Long.toHexString(pc))
                    if (fn.isNotBlank()) append("  ").append(fn.take(120))
                }
            }
        }
    }.getOrNull()
}
