package net.nexus.app.ui

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A small rigid-body engine for the crumbled interface (a Kotlin port of Erin Catto's Box2D-Lite):
 * every loose element is an oriented box of its own real size; boxes collide with each other and
 * with the screen edges (separating axis test + edge clipping -> up to two contact points),
 * contacts are solved with accumulated, warm-started impulses with friction, so elements stack,
 * slide, tip over and come to rest the way cards on a table do. Units: root px, radians, seconds.
 */
internal class PhysBody(val id: Int) {
    var px = 0f; var py = 0f          // centre
    var vx = 0f; var vy = 0f
    var ang = 0f; var w = 0f          // angle, angular velocity
    var hw = 1f; var hh = 1f          // half extents
    var invMass = 0f; var invI = 0f
    var friction = 0.55f
    private var mass = 0f; private var inertia = 0f

    /** Dynamic box of [w0] x [h0] px. Mass grows with area, so big cards push small ones around. */
    fun setBox(w0: Float, h0: Float) {
        hw = max(w0 / 2f, 4f); hh = max(h0 / 2f, 4f)
        mass = (4f * hw * hh) / 1000f
        inertia = mass * ((2 * hw) * (2 * hw) + (2 * hh) * (2 * hh)) / 12f
        invMass = 1f / mass; invI = 1f / inertia
    }

    /** Static (walls) or kinematic (held by the finger): infinite mass. */
    fun freeze() { invMass = 0f; invI = 0f }
    fun unfreeze() { if (mass > 0f) { invMass = 1f / mass; invI = 1f / inertia } }
    val isStatic get() = invMass == 0f
}

private class Feature(var in1: Int = 0, var in2: Int = 0, var out1: Int = 0, var out2: Int = 0) {
    fun key() = in1 or (in2 shl 8) or (out1 shl 16) or (out2 shl 24)
    fun copy() = Feature(in1, in2, out1, out2)
    fun flip() { var t = in1; in1 = in2; in2 = t; t = out1; out1 = out2; out2 = t }
}

private class ClipVertex(var x: Float = 0f, var y: Float = 0f, var fp: Feature = Feature()) {
    fun copyFrom(o: ClipVertex) { x = o.x; y = o.y; fp = o.fp.copy() }
}

private class Contact {
    var x = 0f; var y = 0f            // position
    var nx = 0f; var ny = 0f          // normal, from body 1 to body 2
    var sep = 0f
    var pn = 0f; var pt = 0f          // accumulated normal / tangent impulse
    var massN = 0f; var massT = 0f; var bias = 0f
    var feature = 0
}

private const val EDGE1 = 1; private const val EDGE2 = 2; private const val EDGE3 = 3; private const val EDGE4 = 4

private fun clipSegment(out: Array<ClipVertex>, input: Array<ClipVertex>, nx: Float, ny: Float, offset: Float, clipEdge: Int): Int {
    var n = 0
    val d0 = nx * input[0].x + ny * input[0].y - offset
    val d1 = nx * input[1].x + ny * input[1].y - offset
    if (d0 <= 0f) out[n++].copyFrom(input[0])
    if (d1 <= 0f) out[n++].copyFrom(input[1])
    if (d0 * d1 < 0f && n < 2) {
        val t = d0 / (d0 - d1)
        val o = out[n]
        o.x = input[0].x + t * (input[1].x - input[0].x)
        o.y = input[0].y + t * (input[1].y - input[0].y)
        if (d0 > 0f) { o.fp = input[0].fp.copy(); o.fp.in1 = clipEdge; o.fp.in2 = 0 }
        else { o.fp = input[1].fp.copy(); o.fp.out1 = clipEdge; o.fp.out2 = 0 }
        n++
    }
    return n
}

/** The incident box's edge most anti-parallel to the reference normal, in world space. */
private fun incidentEdge(c: Array<ClipVertex>, hx: Float, hy: Float, px: Float, py: Float, a: Float, nX: Float, nY: Float) {
    val co = cos(a); val si = sin(a)
    // n in the incident box frame, flipped
    val lx = -(co * nX + si * nY)
    val ly = -(-si * nX + co * nY)
    fun set(v: ClipVertex, x: Float, y: Float, inE: Int, outE: Int) { v.x = x; v.y = y; v.fp = Feature(0, inE, 0, outE) }
    if (abs(lx) > abs(ly)) {
        if (lx > 0f) { set(c[0], hx, -hy, EDGE3, EDGE4); set(c[1], hx, hy, EDGE4, EDGE1) }
        else { set(c[0], -hx, hy, EDGE1, EDGE2); set(c[1], -hx, -hy, EDGE2, EDGE3) }
    } else {
        if (ly > 0f) { set(c[0], hx, hy, EDGE4, EDGE1); set(c[1], -hx, hy, EDGE1, EDGE2) }
        else { set(c[0], -hx, -hy, EDGE2, EDGE3); set(c[1], hx, -hy, EDGE3, EDGE4) }
    }
    for (v in c) {
        val x = v.x; val y = v.y
        v.x = px + co * x - si * y
        v.y = py + si * x + co * y
    }
}

/** Box-box contact points (0..2), normals from [a] to [b]. */
private fun collide(a: PhysBody, b: PhysBody): List<Contact> {
    val cA = cos(a.ang); val sA = sin(a.ang); val cB = cos(b.ang); val sB = sin(b.ang)
    // rotation matrices: col1 = (c, s), col2 = (-s, c)
    val dpx = b.px - a.px; val dpy = b.py - a.py
    val dAx = cA * dpx + sA * dpy; val dAy = -sA * dpx + cA * dpy
    val dBx = cB * dpx + sB * dpy; val dBy = -sB * dpx + cB * dpy
    // C = RotA^T * RotB
    val c11 = cA * cB + sA * sB; val c12 = -cA * sB + sA * cB
    val c21 = -sA * cB + cA * sB; val c22 = sA * sB + cA * cB
    val a11 = abs(c11); val a12 = abs(c12); val a21 = abs(c21); val a22 = abs(c22)

    val faceAx = abs(dAx) - a.hw - (a11 * b.hw + a12 * b.hh)
    val faceAy = abs(dAy) - a.hh - (a21 * b.hw + a22 * b.hh)
    if (faceAx > 0f || faceAy > 0f) return emptyList()
    val faceBx = abs(dBx) - (a11 * a.hw + a21 * a.hh) - b.hw
    val faceBy = abs(dBy) - (a12 * a.hw + a22 * a.hh) - b.hh
    if (faceBx > 0f || faceBy > 0f) return emptyList()

    val relTol = 0.95f; val absTol = 0.01f
    var axis = 0; var sep = faceAx
    var nx = if (dAx > 0f) cA else -cA; var ny = if (dAx > 0f) sA else -sA
    if (faceAy > relTol * sep + absTol * a.hh) { axis = 1; sep = faceAy; nx = if (dAy > 0f) -sA else sA; ny = if (dAy > 0f) cA else -cA }
    if (faceBx > relTol * sep + absTol * b.hw) { axis = 2; sep = faceBx; nx = if (dBx > 0f) cB else -cB; ny = if (dBx > 0f) sB else -sB }
    if (faceBy > relTol * sep + absTol * b.hh) { axis = 3; sep = faceBy; nx = if (dBy > 0f) -sB else sB; ny = if (dBy > 0f) cB else -cB }

    val inc = arrayOf(ClipVertex(), ClipVertex())
    val fnx: Float; val fny: Float; val front: Float
    val snx: Float; val sny: Float; val negSide: Float; val posSide: Float
    val negEdge: Int; val posEdge: Int
    when (axis) {
        0 -> {
            fnx = nx; fny = ny; front = a.px * fnx + a.py * fny + a.hw
            snx = -sA; sny = cA; val side = a.px * snx + a.py * sny
            negSide = -side + a.hh; posSide = side + a.hh; negEdge = EDGE3; posEdge = EDGE1
            incidentEdge(inc, b.hw, b.hh, b.px, b.py, b.ang, fnx, fny)
        }
        1 -> {
            fnx = nx; fny = ny; front = a.px * fnx + a.py * fny + a.hh
            snx = cA; sny = sA; val side = a.px * snx + a.py * sny
            negSide = -side + a.hw; posSide = side + a.hw; negEdge = EDGE2; posEdge = EDGE4
            incidentEdge(inc, b.hw, b.hh, b.px, b.py, b.ang, fnx, fny)
        }
        2 -> {
            fnx = -nx; fny = -ny; front = b.px * fnx + b.py * fny + b.hw
            snx = -sB; sny = cB; val side = b.px * snx + b.py * sny
            negSide = -side + b.hh; posSide = side + b.hh; negEdge = EDGE3; posEdge = EDGE1
            incidentEdge(inc, a.hw, a.hh, a.px, a.py, a.ang, fnx, fny)
        }
        else -> {
            fnx = -nx; fny = -ny; front = b.px * fnx + b.py * fny + b.hh
            snx = cB; sny = sB; val side = b.px * snx + b.py * sny
            negSide = -side + b.hw; posSide = side + b.hw; negEdge = EDGE2; posEdge = EDGE4
            incidentEdge(inc, a.hw, a.hh, a.px, a.py, a.ang, fnx, fny)
        }
    }
    val cp1 = arrayOf(ClipVertex(), ClipVertex())
    val cp2 = arrayOf(ClipVertex(), ClipVertex())
    if (clipSegment(cp1, inc, -snx, -sny, negSide, negEdge) < 2) return emptyList()
    if (clipSegment(cp2, cp1, snx, sny, posSide, posEdge) < 2) return emptyList()
    val out = ArrayList<Contact>(2)
    for (v in cp2) {
        val s = fnx * v.x + fny * v.y - front
        if (s <= 0f) {
            val c = Contact()
            c.sep = s; c.nx = nx; c.ny = ny
            c.x = v.x - s * fnx; c.y = v.y - s * fny
            val f = v.fp.copy(); if (axis >= 2) f.flip()
            c.feature = f.key()
            out += c
        }
    }
    return out
}

private class Arbiter(val b1: PhysBody, val b2: PhysBody) {
    var contacts: List<Contact> = emptyList()
    val friction = sqrt(b1.friction * b2.friction)

    fun update(fresh: List<Contact>) {
        // warm start: keep the impulses of contacts that persist (same feature)
        for (n in fresh) {
            val old = contacts.firstOrNull { it.feature == n.feature } ?: continue
            n.pn = old.pn; n.pt = old.pt
        }
        contacts = fresh
    }

    fun preStep(invDt: Float) {
        val allowed = 0.8f   // px of overlap tolerated (keeps resting contacts from jittering)
        val biasFactor = 0.2f
        for (c in contacts) {
            val r1x = c.x - b1.px; val r1y = c.y - b1.py
            val r2x = c.x - b2.px; val r2y = c.y - b2.py
            val rn1 = r1x * c.nx + r1y * c.ny; val rn2 = r2x * c.nx + r2y * c.ny
            val kN = b1.invMass + b2.invMass + b1.invI * (r1x * r1x + r1y * r1y - rn1 * rn1) + b2.invI * (r2x * r2x + r2y * r2y - rn2 * rn2)
            c.massN = if (kN > 0f) 1f / kN else 0f
            val tx = c.ny; val ty = -c.nx
            val rt1 = r1x * tx + r1y * ty; val rt2 = r2x * tx + r2y * ty
            val kT = b1.invMass + b2.invMass + b1.invI * (r1x * r1x + r1y * r1y - rt1 * rt1) + b2.invI * (r2x * r2x + r2y * r2y - rt2 * rt2)
            c.massT = if (kT > 0f) 1f / kT else 0f
            c.bias = -biasFactor * invDt * min(0f, c.sep + allowed)
            val px = c.pn * c.nx + c.pt * tx; val py = c.pn * c.ny + c.pt * ty
            apply(r1x, r1y, r2x, r2y, px, py)
        }
    }

    private fun apply(r1x: Float, r1y: Float, r2x: Float, r2y: Float, px: Float, py: Float) {
        b1.vx -= b1.invMass * px; b1.vy -= b1.invMass * py; b1.w -= b1.invI * (r1x * py - r1y * px)
        b2.vx += b2.invMass * px; b2.vy += b2.invMass * py; b2.w += b2.invI * (r2x * py - r2y * px)
    }

    fun applyImpulse() {
        for (c in contacts) {
            val r1x = c.x - b1.px; val r1y = c.y - b1.py
            val r2x = c.x - b2.px; val r2y = c.y - b2.py
            // relative velocity at the contact: v2 + w2 x r2 - v1 - w1 x r1
            var dvx = b2.vx - b2.w * r2y - b1.vx + b1.w * r1y
            var dvy = b2.vy + b2.w * r2x - b1.vy - b1.w * r1x
            val vn = dvx * c.nx + dvy * c.ny
            var dPn = c.massN * (-vn + c.bias)
            val pn0 = c.pn
            c.pn = max(pn0 + dPn, 0f)
            dPn = c.pn - pn0
            apply(r1x, r1y, r2x, r2y, dPn * c.nx, dPn * c.ny)

            dvx = b2.vx - b2.w * r2y - b1.vx + b1.w * r1y
            dvy = b2.vy + b2.w * r2x - b1.vy - b1.w * r1x
            val tx = c.ny; val ty = -c.nx
            val vt = dvx * tx + dvy * ty
            var dPt = c.massT * (-vt)
            val maxPt = friction * c.pn
            val pt0 = c.pt
            c.pt = (pt0 + dPt).coerceIn(-maxPt, maxPt)
            dPt = c.pt - pt0
            apply(r1x, r1y, r2x, r2y, dPt * tx, dPt * ty)
        }
    }
}

/** The world: dynamic boxes inside four static walls, stepped at a fixed 120 Hz. */
internal class PhysWorld {
    val bodies = ArrayList<PhysBody>()
    private val walls = Array(4) { PhysBody(-1 - it).apply { freeze(); friction = 0.7f } }
    private val arbiters = HashMap<Long, Arbiter>()
    private var acc = 0f
    private var wl = 0f; private var wt = 0f; private var wr = 0f; private var wb = 0f

    fun setBounds(left: Float, top: Float, right: Float, bottom: Float) {
        if (left == wl && top == wt && right == wr && bottom == wb) return
        wl = left; wt = top; wr = right; wb = bottom
        val t = 2000f
        val w = right - left; val h = bottom - top
        fun wall(b: PhysBody, cx: Float, cy: Float, hw: Float, hh: Float) { b.px = cx; b.py = cy; b.hw = hw; b.hh = hh }
        wall(walls[0], left + w / 2f, bottom + t, w / 2f + t, t)   // floor
        wall(walls[1], left + w / 2f, top - t, w / 2f + t, t)      // ceiling
        wall(walls[2], left - t, top + h / 2f, t, h / 2f + t)      // left
        wall(walls[3], right + t, top + h / 2f, t, h / 2f + t)     // right
    }

    fun step(dt: Float, gravity: Float) {
        if (wr <= wl) return
        acc = min(acc + dt, 0.05f)
        val h = 1f / 120f
        while (acc >= h) { sub(h, gravity); acc -= h }
    }

    private fun key(a: PhysBody, b: PhysBody): Long = (a.id.toLong() shl 32) xor (b.id.toLong() and 0xffffffffL)

    private fun sub(h: Float, g: Float) {
        val all = ArrayList<PhysBody>(bodies.size + 4).apply { addAll(bodies); addAll(walls) }
        // forces + a little air drag so nothing spins forever
        for (b in bodies) if (!b.isStatic) {
            b.vy += g * h
            b.vx *= 1f - 0.15f * h; b.vy *= 1f - 0.05f * h
            b.w *= 1f - 0.9f * h
        }
        // narrow phase over every pair (a screen has a few dozen elements at most)
        val seen = HashSet<Long>()
        for (i in all.indices) for (j in i + 1 until all.size) {
            val a = all[i]; val b = all[j]
            if (a.isStatic && b.isStatic) continue
            // cheap bounding-circle reject
            val dx = a.px - b.px; val dy = a.py - b.py
            val ra = sqrt(a.hw * a.hw + a.hh * a.hh); val rb = sqrt(b.hw * b.hw + b.hh * b.hh)
            if (dx * dx + dy * dy > (ra + rb) * (ra + rb)) continue
            val k = key(a, b)
            val cs = collide(a, b)
            if (cs.isEmpty()) continue
            seen += k
            arbiters.getOrPut(k) { Arbiter(a, b) }.update(cs)
        }
        arbiters.keys.retainAll(seen)
        val invH = 1f / h
        for (ar in arbiters.values) ar.preStep(invH)
        repeat(10) { for (ar in arbiters.values) ar.applyImpulse() }
        for (b in bodies) {
            if (b.isStatic) continue
            // speed limits keep a wild throw from tunnelling through a thin card
            b.vx = b.vx.coerceIn(-5000f, 5000f); b.vy = b.vy.coerceIn(-5000f, 5000f); b.w = b.w.coerceIn(-25f, 25f)
            b.px += b.vx * h; b.py += b.vy * h; b.ang += b.w * h
        }
    }

    fun forget(b: PhysBody) {
        bodies.remove(b)
        arbiters.keys.removeAll { (it shr 32).toInt() == b.id || it.toInt() == b.id }
    }
}
