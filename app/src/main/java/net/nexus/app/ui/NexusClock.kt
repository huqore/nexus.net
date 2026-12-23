package net.nexus.app.ui

/**
 * One drawing beat for everything that moves by itself in the NEXUS style (wave, ring, grid, drop).
 * Loops that slept on their own drew on different frames, so a fast screen showed an uneven ~30 fps.
 * Here all of them get the same answer for the same frame: 60-90 fps on any screen, 30 on weak phones.
 */
internal object NexusClock {
    private var seen = 0L
    private var last = 0L
    private var due = false

    fun due(frame: Long): Boolean {
        if (frame != seen) {
            seen = frame
            due = frame < last || frame - last >= if (Perf.low) 28_000_000L else 10_000_000L
            if (due) last = frame
        }
        return due
    }
}
