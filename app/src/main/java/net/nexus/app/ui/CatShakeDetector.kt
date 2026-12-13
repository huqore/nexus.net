package net.nexus.app.ui

/** Require two strong, opposing impulses. A single bump or a gentle tilt is insufficient. */
internal class CatShakeDetector(private val linear: Boolean) {
    private var previous = -1L
    private var first = -1L
    private var cooldownUntil = 0L
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var ax = 0f
    private var ay = 0f
    private var az = 0f

    fun sample(ms: Long, x: Float, y: Float, z: Float): Boolean {
        if (!linear) {
            // Remove gravity on devices with only a raw accelerometer. Re-seed after a gap.
            val dt = ms - previous
            val alpha = if (previous < 0L || dt > 500) 1f else dt / (260f + dt)
            previous = ms
            gx += alpha * (x - gx)
            gy += alpha * (y - gy)
            gz += alpha * (z - gz)
        }
        if (ms < cooldownUntil) return false
        val dx = x - gx
        val dy = y - gy
        val dz = z - gz
        val power = dx * dx + dy * dy + dz * dz
        if (power < 14f * 14f) return false
        if (first < 0L || ms - first > 370L) {
            first = ms
            ax = dx
            ay = dy
            az = dz
            return false
        }
        if (ms - first < 55L) return false
        val dot = ax * dx + ay * dy + az * dz
        if (dot >= 0f || dot * dot < .16f * power * (ax * ax + ay * ay + az * az)) return false
        first = -1L
        cooldownUntil = ms + 600L
        return true
    }
}
