package com.zacky.docar.gambar

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Port murni dari `crates/engine/src/camera_edges.rs` di
 * https://github.com/bearcraft-studios/pdfcraft-android
 *
 * Algoritma PdfCraft:
 * shrink → binomial blur ×2 → Sobel + NMS + ambang p98 →
 * Hough yang vote sesuai arah gradient (±6°) dengan sisi terang/gelap dipisah,
 * bobot 0,5–1,0 → ambil 16H + 16V terkuat dengan supresi puncak →
 * pasangkan 2H+2V → tolak quad di luar margin, luas minimum, dan yang sisinya
 * tidak cukup bertumpu pada tepi → pilih area × meanSupport² → refine TLS.
 *
 * Tidak memakai OpenCV, murni array [Float]/[Byte] supaya cocok dengan aturan
 * proyek: tidak ada dependensi baru. Port 1:1 logika; lihat `NOTICE` untuk lisensi.
 */
object DeteksiPdfCraft {
    const val WORK: Int = 400
    const val MAX_LINES: Int = 16
    const val MIN_SUPPORT: Double = 0.55
    const val MIN_AREA: Double = 0.12
    const val MARGIN: Double = 0.02
    const val EDGE_FLOOR: Float = 24f

    /** Masukan RGBA8 premultiplied, long-side paling panjang [WORK] px keluar. */
    fun shrink(rgba: ByteArray, w: Int, h: Int): Grey {
        if (rgba.size != w * h * 4 || w < 1 || h < 1) return Grey(0, 0, FloatArray(0))
        val step = (maxOf(w, h) + WORK - 1) / WORK
        val sw = (w + step - 1) / step
        val sh = (h + step - 1) / step
        val out = FloatArray(sw * sh)
        var oi = 0
        for (sy in 0 until sh) {
            for (sx in 0 until sw) {
                var sum = 0f
                var n = 0f
                val y0 = sy * step
                val y1 = minOf(y0 + step, h)
                for (y in y0 until y1) {
                    val row = y * w
                    for (x in sx * step until minOf((sx + 1) * step, w)) {
                        val o = (row + x) * 4
                        if (o + 3 >= rgba.size) continue
                        val r = rgba[o].toInt() and 0xFF
                        val g = rgba[o + 1].toInt() and 0xFF
                        val b = rgba[o + 2].toInt() and 0xFF
                        val a = rgba[o + 3].toInt() and 0xFF
                        val white = 255 - a
                        sum += 0.299f * (r + white) + 0.587f * (g + white) + 0.114f * (b + white)
                        n += 1f
                    }
                }
                out[oi++] = if (n > 0) sum / n else 255f
            }
        }
        return Grey(sw, sh, out)
    }

    /** Blur binomial 3×3 kali: kernel [1 2 1; 2 4 2; 1 2 1] / 16. */
    fun blur(g: Grey): Grey {
        val out = FloatArray(g.w * g.h)
        for (y in 0 until g.h) {
            for (x in 0 until g.w) {
                var s = 0f
                for (dy in -1..1) {
                    val wy = if (dy == 0) 2f else 1f
                    for (dx in -1..1) {
                        val wx = if (dx == 0) 2f else 1f
                        s += wy * wx * g.at(x + dx, y + dy)
                    }
                }
                out[y * g.w + x] = s / 16f
            }
        }
        return Grey(g.w, g.h, out)
    }

    /** Gradien Sobel, ambang dari p98, simpan maksimum lokal seberang tepi. */
    fun edges(g: Grey): Array<Edge?> {
        val n = g.w * g.h
        if (n == 0) return emptyArray()
        val grad = Array(n) { Edge(0f, 0f) }
        for (y in 0 until g.h) {
            for (x in 0 until g.w) {
                fun at(dx: Int, dy: Int) = g.at(x + dx, y + dy)
                val gx = (at(1, -1) + 2 * at(1, 0) + at(1, 1)) -
                    (at(-1, -1) + 2 * at(-1, 0) + at(-1, 1))
                val gy = (at(-1, 1) + 2 * at(0, 1) + at(1, 1)) -
                    (at(-1, -1) + 2 * at(0, -1) + at(1, -1))
                grad[y * g.w + x] = Edge(hypot(gx, gy), atan2(gy.toDouble(), gx.toDouble()).toFloat())
            }
        }
        val mags = grad.map { it.mag }.filter { it.isFinite() }.sortedBy { it }
        val p98 = mags.getOrElse(mags.size * 98 / 100) { 0f }
        val threshold = maxOf(0.08f * p98, EDGE_FLOOR)

        fun mag(x: Int, y: Int): Float =
            if (x < 0 || y < 0 || x >= g.w || y >= g.h) 0f else grad[y * g.w + x].mag

        return Array(n) { i ->
            val x = i % g.w
            val y = i / g.w
            val inside = x > 1 && y > 1 && x < g.w - 2 && y < g.h - 2
            if (!inside) return@Array null
            val e = grad[i]
            if (e.mag < threshold) return@Array null
            val dx = cos(e.dir).toInt()
            val dy = sin(e.dir).toInt()
            val ok = e.mag >= mag(x + dx, y + dy) && e.mag >= mag(x - dx, y - dy)
            if (ok) e else null
        }
    }

    data class Line(val theta: Double, val rho: Double)
    fun isFlat(l: Line): Boolean = abs(l.theta * 180 / Math.PI - 90) <= 45

    /**
     * Hough yang hanya vote dalam ±6° dari normal edge sendiri, dengan sisi
     * terang/gelap dipisah, bobot clamp(mag/(2*EDGE_FLOOR), 0.5, 1.0), lalu smooth
     * ±2px di rho dan supresi puncak ±6°/±6px.
     */
    fun hough(edges: Array<Edge?>, w: Int, h: Int): List<Line> {
        if (w == 0 || h == 0) return emptyList()
        val steps = 180
        val diag = sqrt((w * w + h * h).toDouble()).toInt().coerceAtLeast(1)
        val rows = 2 * diag + 1

        fun cell(side: Int, t: Int, r: Int) = (side * steps + t) * rows + r
        val acc = FloatArray(2 * steps * rows)
        val trig = Array(steps) { t -> cos(t * Math.PI / 180.0) to sin(t * Math.PI / 180.0) }

        for ((i, eo) in edges.withIndex()) {
            val e = eo ?: continue
            val x = (i % w).toDouble()
            val y = (i / w).toDouble()
            val deg = Math.toDegrees(e.dir.toDouble()).let { ((it % 360) + 360) % 360 }
            val normal = (deg.roundToInt()) % steps
            val side = if (deg >= steps) 1 else 0
            for (t in normal - 6..normal + 6) {
                val flip = t !in 0 until steps
                val tt = ((t % steps) + steps) % steps
                val side2 = if (flip) 1 - side else side
                val (c, s) = trig[tt]
                val r = (x * c + y * s).roundToInt() + diag
                if (r !in 0 until rows) continue
                val w8 = (e.mag / (2f * EDGE_FLOOR)).coerceIn(0.5f, 1f)
                acc[cell(side2, tt, r)] += w8
            }
        }
        // smooth ±2px ρ
        val smoothed = acc.copyOf()
        for (row in 0 until 2 * steps) {
            for (r in 0 until rows) {
                var sum = 0f
                for (q in (r - 2).coerceAtLeast(0)..(r + 2).coerceAtMost(rows - 1)) {
                    sum += acc[row * rows + q]
                }
                smoothed[row * rows + r] = sum
            }
        }

        val lines = mutableListOf<Line>()
        var flat = 0
        var upright = 0
        val first = smoothed.maxOrNull() ?: 0f

        val acc2 = smoothed
        while (flat < MAX_LINES || upright < MAX_LINES) {
            val best = acc2.indices.filter { acc2[it] > 0 }.maxByOrNull { acc2[it] } ?: break
            val v = acc2[best]
            if (v <= 0 || v < 0.08f * first) break
            val t = (best / rows) % steps
            val r = best % rows
            val line = Line(t * Math.PI / 180.0, r.toDouble() - diag)
            val want = if (isFlat(line)) flat < MAX_LINES else upright < MAX_LINES
            if (want) {
                if (isFlat(line)) flat++ else upright++
                lines += line
            }
            for (dt in -6..6) {
                val tt = t + dt
                val flip = tt < 0 || tt >= steps
                val t2 = ((tt % steps) + steps) % steps
                val base = if (flip) 2 * diag - r else r
                for (dr in -6..6) {
                    val q = base + dr
                    if (q !in 0 until rows) continue
                    for (side in 0..1) {
                        acc2[cell(side, t2, q)] = 0f
                    }
                }
            }
        }
        return lines
    }

    fun intersect(a: Line, b: Line): DoubleArray? {
        val (c1, s1, c2, s2) = listOf(cos(a.theta), sin(a.theta), cos(b.theta), sin(b.theta))
        val det = c1 * s2 - s1 * c2
        if (abs(det) < 1e-6) return null
        val x = (a.rho * s2 - b.rho * s1) / det
        val y = (c1 * b.rho - c2 * a.rho) / det
        if (!x.isFinite() || !y.isFinite()) return null
        return doubleArrayOf(x, y)
    }

    fun support(a: DoubleArray, b: DoubleArray, edges: Array<Edge?>, w: Int, h: Int): Double {
        val len = hypot(b[0] - a[0], b[1] - a[1])
        if (len < 1.0) return 0.0
        val ux = (b[0] - a[0]) / len
        val uy = (b[1] - a[1]) / len
        val normal = atan2(ux, -uy).toFloat()
        val n = len.div(2.0).coerceIn(8.0, 200.0).toInt().coerceAtLeast(1)
        var hits = 0
        for (i in 0 until n) {
            val t = 0.05 + 0.9 * (i + 0.5) / n
            val px = a[0] + (b[0] - a[0]) * t
            val py = a[1] + (b[1] - a[1]) * t
            val hit = (-2..2).any { o ->
                val x = (px - uy * o).roundToInt()
                val y = (py + ux * o).roundToInt()
                if (x < 0 || y < 0 || x >= w || y >= h) return@any false
                val e = edges[y * w + x] ?: return@any false
                val d = ((e.dir - normal) % Math.PI.toFloat() + Math.PI.toFloat()) % Math.PI.toFloat()
                if (d.isNaN()) return@any false
                d <= 0.35f || d >= Math.PI.toFloat() - 0.35f
            }
            if (hit) hits++
        }
        return hits.toDouble() / n
    }

    fun refine(
        q: Array<DoubleArray>,
        edges: Array<Edge?>,
        w: Int,
        h: Int,
    ): Array<DoubleArray>? {
        val sides = mutableListOf<Pair<DoubleArray, DoubleArray>>()
        for (k in 0..3) {
            val a = q[k]
            val b = q[(k + 1) % 4]
            val len = hypot(b[0] - a[0], b[1] - a[1])
            if (len < 4.0) return null
            val ux = (b[0] - a[0]) / len
            val uy = (b[1] - a[1]) / len
            val normal = atan2(ux, -uy).toFloat()
            val pts = mutableListOf<DoubleArray>()
            val x0 = minOf(a[0], b[0]).toInt() - 3
            val x1 = maxOf(a[0], b[0]).toInt() + 3
            val y0 = minOf(a[1], b[1]).toInt() - 3
            val y1 = maxOf(a[1], b[1]).toInt() + 3
            for (yy in y0.coerceAtLeast(0)..y1.coerceAtMost(h - 1)) {
                for (xx in x0.coerceAtLeast(0)..x1.coerceAtMost(w - 1)) {
                    val e = edges[yy * w + xx] ?: continue
                    val d = ((e.dir - normal) % Math.PI.toFloat() + Math.PI.toFloat()) % Math.PI.toFloat()
                    if (d > 0.35f && d < Math.PI.toFloat() - 0.35f) continue
                    val dx = xx - a[0]
                    val dy = yy - a[1]
                    val t = (dx * ux + dy * uy) / len
                    val off = -dx * uy + dy * ux
                    if (t in 0.05..0.95 && abs(off) <= 3.0) pts += doubleArrayOf(xx.toDouble(), yy.toDouble())
                }
            }
            if (pts.size < 10) return null
            val cx = pts.sumOf { it[0] } / pts.size
            val cy = pts.sumOf { it[1] } / pts.size
            var sxx = 0.0; var sxy = 0.0; var syy = 0.0
            for (p in pts) {
                val dx = p[0] - cx; val dy = p[1] - cy
                sxx += dx * dx; sxy += dx * dy; syy += dy * dy
            }
            val angle = 0.5 * atan2(2 * sxy, sxx - syy)
            sides += doubleArrayOf(cx, cy) to doubleArrayOf(cos(angle), sin(angle))
        }
        fun meet(a: Pair<DoubleArray, DoubleArray>, b: Pair<DoubleArray, DoubleArray>): DoubleArray? {
            val (p, u) = a; val (r, v) = b
            val det = u[0] * v[1] - u[1] * v[0]
            if (abs(det) < 1e-6) return null
            val t = ((r[0] - p[0]) * v[1] - (r[1] - p[1]) * v[0]) / det
            val out = doubleArrayOf(p[0] + t * u[0], p[1] + t * u[1])
            return if (out[0].isFinite() && out[1].isFinite()) out else null
        }
        val corners = Array(4) { k ->
            val a = sides[(k + 3) % 4]; val b = sides[k]
            meet(a, b) ?: return null
        }
        if (corners.zip(q).any { (r, o) -> hypot(r[0] - o[0], r[1] - o[1]) > 6.0 }) return null
        return orderQuad(corners)
    }

    fun orderQuad(points: Array<DoubleArray>): Array<DoubleArray>? {
        if (points.any { it[0].isNaN() || it[1].isNaN() }) return null
        val cx = points.sumOf { it[0] } / 4.0
        val cy = points.sumOf { it[1] } / 4.0
        val sorted = points.sortedBy { atan2(it[1] - cy, it[0] - cx) }
        val first = (0..3).minByOrNull { sorted[it][0] + sorted[it][1] } ?: 0
        val q = sorted.drop(first).plus(sorted.take(first)).toTypedArray()
        fun cross(o: DoubleArray, a: DoubleArray, b: DoubleArray) = (a[0] - o[0]) * (b[1] - o[1]) - (a[1] - o[1]) * (b[0] - o[0])
        val turns = (0..3).map { i -> cross(q[i], q[(i + 1) % 4], q[(i + 2) % 4]) }
        val area = turns.sum() / 2.0
        val span = q.maxOf { it[0] } - q.minOf { it[0] }
        val rise = q.maxOf { it[1] } - q.minOf { it[1] }
        val size = maxOf(span, rise)
        val convex = turns.all { it > 1e-9 * size * size }
        if (!convex || area <= 1e-6 * size * size) return null
        return q
    }

    fun quadScore(q: Array<DoubleArray>, edges: Array<Edge?>, w: Int, h: Int): Double? {
        val fw = w.toDouble()
        val fh = h.toDouble()
        val mx = MARGIN * fw
        val my = MARGIN * fh
        if (q.any { it[0] < -mx || it[1] < -my || it[0] > fw + mx || it[1] > fh + my }) return null
        val area = (0..3).sumOf { k ->
            val p = q[k]; val n = q[(k + 1) % 4]; p[0] * n[1] - n[0] * p[1]
        }.let { abs(it) / 2.0 }
        if (area < MIN_AREA * fw * fh) return null
        val sides = (0..3).map { k -> support(q[k], q[(k + 1) % 4], edges, w, h) }
        if (sides.any { it < MIN_SUPPORT }) return null
        val mean = sides.average()
        return area * mean * mean
    }

    fun bestQuad(lines: List<Line>, edges: Array<Edge?>, w: Int, h: Int): Array<DoubleArray>? {
        val flat = lines.filter { isFlat(it) }
        val vert = lines.filter { !isFlat(it) }
        var best: Pair<Double, Array<DoubleArray>>? = null
        for (i in flat.indices) for (j in i + 1..flat.lastIndex) {
            for (k in vert.indices) for (l in k + 1..vert.lastIndex) {
                val h1 = flat[i]; val h2 = flat[j]
                val v1 = vert[k]; val v2 = vert[l]
                val corners = listOf(
                    intersect(h1, v1), intersect(h1, v2),
                    intersect(h2, v2), intersect(h2, v1),
                )
                if (corners.any { it == null }) continue
                val pts = corners.map { it!! }.toTypedArray()
                val q = orderQuad(pts) ?: continue
                val score = quadScore(q, edges, w, h) ?: continue
                if (best == null || score > best.first) best = score to q
            }
        }
        return best?.second
    }

    /**
     * Titik dokumen di gambar asli (px): kiri-atas, kanan-atas, kanan-bawah,
     * kiri-bawah. Null saat tidak ada quad yang meyakinkan, sehingga caller
     * fallback ke sudut manual.
     */
    fun detectDocument(
        rgba: ByteArray,
        width: Int,
        height: Int,
    ): Array<DoubleArray>? {
        val w = width
        val h = height
        if (w < 16 || h < 16 || rgba.size != w * h * 4) return null
        val grey = shrink(rgba, w, h)
        if (grey.w == 0 || grey.h == 0) return null
        val k = maxOf(w, h).toDouble() / maxOf(grey.w, grey.h).toDouble()
        val blurred = blur(blur(grey))
        val edges = edges(blurred)
        val lines = hough(edges, grey.w, grey.h)
        var quad = bestQuad(lines, edges, grey.w, grey.h) ?: return null
        refine(quad, edges, grey.w, grey.h)?.let { quad = it }
        return quad.map { p -> doubleArrayOf((p[0] + 0.5) * k, (p[1] + 0.5) * k) }.toTypedArray()
    }
}

data class Grey(val w: Int, val h: Int, val v: FloatArray) {
    fun at(x: Int, y: Int): Float {
        val cx = x.coerceIn(0, w - 1)
        val cy = y.coerceIn(0, h - 1)
        return v.getOrElse(cy * w + cx) { 0f }
    }
}

data class Edge(val mag: Float, val dir: Float)

private fun Double.roundToInt(): Int = Math.round(this).toInt()
