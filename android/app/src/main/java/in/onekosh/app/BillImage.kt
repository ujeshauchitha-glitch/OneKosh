package `in`.onekosh.app

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/** A greyscale picture: 0 is black, 255 is white. No Android classes, so the same code runs in the tests on a laptop. */
class Gray(val w: Int, val h: Int, val px: ByteArray = ByteArray(w * h)) {
    operator fun get(x: Int, y: Int) = px[y * w + x].toInt() and 255
    operator fun set(x: Int, y: Int, v: Int) { px[y * w + x] = v.toByte() }
}

/**
 * Gets a photo of a bill ready for the text reader: evens out shadows, straightens the page and rubs out table lines.
 * Plain arithmetic, no model.
 */
object BillImage {
    /** The longest side the text reader works on. Smaller loses small print; bigger only gets slower. */
    const val LONG_SIDE = 2600

    fun clean(src: Gray): Gray {
        val even = eraseDesk(evenLight(resize(src, LONG_SIDE.toFloat() / max(src.w, src.h))))
        val tilt = tilt(even)
        return eraseRules(if (abs(tilt) < .1f) even else rotate(even, -tilt))
    }

    /** Never enlarges by more than 2×: beyond that there is nothing more to read. */
    fun resize(s: Gray, factor: Float): Gray {
        val f = factor.coerceAtMost(2f)
        if (f in .95f..1.05f) return s
        val out = Gray(max(1, (s.w * f).toInt()), max(1, (s.h * f).toInt()))
        val kx = s.w / out.w.toFloat(); val ky = s.h / out.h.toFloat()
        if (f < 1f) {                                   // shrinking: average the pixels that fall into each new one
            for (y in 0 until out.h) for (x in 0 until out.w) {
                val x0 = (x * kx).toInt(); val x1 = min(s.w, max(x0 + 1, ((x + 1) * kx).toInt()))
                val y0 = (y * ky).toInt(); val y1 = min(s.h, max(y0 + 1, ((y + 1) * ky).toInt()))
                var sum = 0
                for (yy in y0 until y1) for (xx in x0 until x1) sum += s[xx, yy]
                out[x, y] = sum / ((x1 - x0) * (y1 - y0))
            }
        } else for (y in 0 until out.h) for (x in 0 until out.w) out[x, y] = sample(s, (x + .5f) * kx - .5f, (y + .5f) * ky - .5f)
        return out
    }

    private fun sample(s: Gray, fx: Float, fy: Float): Int {
        val x = fx.coerceIn(0f, s.w - 1f); val y = fy.coerceIn(0f, s.h - 1f)
        val x0 = x.toInt(); val y0 = y.toInt(); val x1 = min(x0 + 1, s.w - 1); val y1 = min(y0 + 1, s.h - 1)
        val a = x - x0; val b = y - y0
        return ((s[x0, y0] * (1 - a) + s[x1, y0] * a) * (1 - b) + (s[x0, y1] * (1 - a) + s[x1, y1] * a) * b + .5f).toInt()
    }

    /** Turns the page a quarter to the right. */
    fun quarterTurn(s: Gray): Gray { val out = Gray(s.h, s.w); for (y in 0 until s.h) for (x in 0 until s.w) out[s.h - 1 - y, x] = s[x, y]; return out }

    /** The top [share] of a page. */
    fun top(s: Gray, share: Float): Gray { val h = (s.h * share).toInt().coerceIn(1, s.h); return Gray(s.w, h, s.px.copyOf(s.w * h)) }

    /** Divides every pixel by the brightness of the paper around it, so a shadowed corner looks like the rest of the page. */
    fun evenLight(s: Gray): Gray {
        val cell = max(16, max(s.w, s.h) / 60)
        val cw = (s.w + cell - 1) / cell; val ch = (s.h + cell - 1) / cell
        val paper = FloatArray(cw * ch)
        val hist = IntArray(256)
        for (cy in 0 until ch) for (cx in 0 until cw) {
            hist.fill(0); var n = 0
            for (y in cy * cell until min(s.h, (cy + 1) * cell)) for (x in cx * cell until min(s.w, (cx + 1) * cell)) { hist[s[x, y]]++; n++ }
            var left = n / 5; var v = 255                // the brighter fifth of a cell is paper, even between letters
            while (v > 0 && left - hist[v] > 0) { left -= hist[v]; v-- }
            paper[cy * cw + cx] = v.toFloat()
        }
        val calm = FloatArray(cw * ch)                   // bold text can fill a cell: borrow the brightest neighbour, softened
        for (cy in 0 until ch) for (cx in 0 until cw) {
            var sum = 0f; var n = 0; var best = 0f
            for (y in max(0, cy - 1)..min(ch - 1, cy + 1)) for (x in max(0, cx - 1)..min(cw - 1, cx + 1)) { val v = paper[y * cw + x]; sum += v; n++; best = max(best, v) }
            calm[cy * cw + cx] = max(24f, (sum / n + best) / 2)
        }
        val out = Gray(s.w, s.h)
        for (y in 0 until s.h) {
            val fy = ((y + .5f) / cell - .5f).coerceIn(0f, ch - 1f); val y0 = fy.toInt(); val y1 = min(y0 + 1, ch - 1); val b = fy - y0
            for (x in 0 until s.w) {
                val fx = ((x + .5f) / cell - .5f).coerceIn(0f, cw - 1f); val x0 = fx.toInt(); val x1 = min(x0 + 1, cw - 1); val a = fx - x0
                val p = (calm[y0 * cw + x0] * (1 - a) + calm[y0 * cw + x1] * a) * (1 - b) + (calm[y1 * cw + x0] * (1 - a) + calm[y1 * cw + x1] * a) * b
                // paper goes to white and ink towards black, with a soft edge in between
                out[x, y] = (((s[x, y] / p) - .35f) / .50f * 255f).coerceIn(0f, 255f).toInt()
            }
        }
        return out
    }

    /**
     * The table around the bill comes out as a thick black frame. It is painted out where it wraps round the page or runs off the
     * picture; bold letters and dark header bands stay.
     */
    fun eraseDesk(s: Gray): Gray {
        val cell = max(8, max(s.w, s.h) / 110)
        val out = Gray(s.w, s.h, s.px.copyOf())
        val seen = BooleanArray(s.w * s.h)
        val rim = max(s.w, s.h) / 40
        for (cy in 0..(s.h - 1) / cell) for (cx in 0..(s.w - 1) / cell) {
            val xs = cx * cell until min(s.w, (cx + 1) * cell); val ys = cy * cell until min(s.h, (cy + 1) * cell)
            var sum = 0L
            for (y in ys) for (x in xs) sum += s[x, y]
            if (sum >= 40L * xs.count() * ys.count()) continue
            var blob = IntArray(4096); var n = 0; var next = 0        // everything dark that is joined to this cell
            fun take(x: Int, y: Int) {
                val i = y * s.w + x
                if (!seen[i] && s[x, y] < 235) { seen[i] = true; if (n == blob.size) blob = blob.copyOf(n * 2); blob[n++] = i }
            }
            for (y in ys) for (x in xs) take(x, y)
            var x0 = s.w; var x1 = 0; var y0 = s.h; var y1 = 0
            while (next < n) {
                val x = blob[next] % s.w; val y = blob[next] / s.w; next++
                x0 = min(x0, x); x1 = max(x1, x); y0 = min(y0, y); y1 = max(y1, y)
                if (x > 0) take(x - 1, y); if (x < s.w - 1) take(x + 1, y); if (y > 0) take(x, y - 1); if (y < s.h - 1) take(x, y + 1)
            }
            val wraps = x1 - x0 > s.w * .4f && y1 - y0 > s.h * .4f
            if (wraps || x0 < rim || y0 < rim || x1 > s.w - rim || y1 > s.h - rim) for (k in 0 until n) out.px[blob[k]] = -1    // white
        }
        return out
    }

    /** How far the lines of text lean, in degrees: the angle at which rows of ink and rows of paper separate most sharply. */
    fun tilt(s: Gray): Float {
        val step = max(1, max(s.w, s.h) / 900)
        val xs = ArrayList<Int>(); val ys = ArrayList<Int>()
        val mx = s.w / 20; val my = s.h / 20              // skip the rim, where the table often shows
        for (y in my until s.h - my step step) for (x in mx until s.w - mx step step) if (s[x, y] < 110) { xs += x; ys += y }
        if (xs.size < 200) return 0f
        fun sharp(deg: Float): Double {
            val t = tan(Math.toRadians(deg.toDouble())).toFloat(); val off = (s.w * abs(t)).toInt() + 1
            val rows = IntArray((s.h + 2 * off) / step + 2)
            for (i in xs.indices) rows[((ys[i] - xs[i] * t + off) / step).toInt()]++
            var sum = 0.0
            for (i in 1 until rows.size) { val d = (rows[i] - rows[i - 1]).toDouble(); sum += d * d }
            return sum
        }
        var best = 0f; var top = -1.0
        fun look(from: Float, to: Float, by: Float) { var d = from; while (d <= to) { val v = sharp(d); if (v > top) { top = v; best = d }; d += by } }
        look(-12f, 12f, .5f)
        val near = best
        look(near - .4f, near + .4f, .1f)
        return best
    }

    fun rotate(s: Gray, deg: Float): Gray {
        val r = Math.toRadians(deg.toDouble()); val c = cos(r).toFloat(); val n = sin(r).toFloat()
        val out = Gray(ceil(s.w * abs(c) + s.h * abs(n)).toInt(), ceil(s.w * abs(n) + s.h * abs(c)).toInt())
        for (y in 0 until out.h) for (x in 0 until out.w) {
            val dx = x - out.w / 2f; val dy = y - out.h / 2f
            val sx = dx * c + dy * n + s.w / 2f; val sy = -dx * n + dy * c + s.h / 2f
            out[x, y] = if (sx < 0 || sy < 0 || sx > s.w - 1 || sy > s.h - 1) 255 else sample(s, sx, sy)
        }
        return out
    }

    /** Table borders touch the figures beside them and get read as letters, so long thin lines are painted white. */
    fun eraseRules(s: Gray): Gray {
        val long = max(s.w, s.h)
        val out = Gray(s.w, s.h, s.px.copyOf())
        eraseAlong(s, out, across = true, need = long / 5)      // much longer than the headline over a Hindi word
        eraseAlong(s, out, across = false, need = long / 20)    // taller than the letters of any shop name
        return out
    }

    /** Follows each thin dark streak as it drifts up or down (photos are never quite square) and erases it if it runs far enough. */
    private fun eraseAlong(s: Gray, out: Gray, across: Boolean, need: Int) {
        val n = if (across) s.w else s.h; val m = if (across) s.h else s.w
        fun at(i: Int, j: Int) = if (across) s[i, j] else s[j, i]
        val thick = max(5, max(s.w, s.h) / 260)
        /** The dark band through (i, j), as first..last, or null where there is none or it is too thick to be a rule. */
        fun band(i: Int, j: Int): IntArray? {
            var c = -1
            for (d in 0..2) { if (j - d >= 0 && at(i, j - d) < 170) { c = j - d; break }; if (j + d < m && at(i, j + d) < 170) { c = j + d; break } }
            if (c < 0) return null
            var a = c; var b = c
            while (a > 0 && at(i, a - 1) < 170 && c - a <= thick) a--
            while (b < m - 1 && at(i, b + 1) < 170 && b - c <= thick) b++
            return intArrayOf(a, b)
        }
        val used = BooleanArray(s.w * s.h)
        val gap = 6
        for (i0 in 0 until n step max(1, need / 4)) for (j0 in 0 until m) {
            if (at(i0, j0) >= 170 || used[j0 * n + i0]) continue
            val first = band(i0, j0) ?: continue
            if (first[1] - first[0] >= thick) continue
            val bands = HashMap<Int, IntArray>(); bands[i0] = first
            for (dir in intArrayOf(-1, 1)) {
                var j = (first[0] + first[1]) / 2; var i = i0 + dir; var miss = 0; var wide = 0
                while (i in 0 until n && miss <= gap && wide <= thick * 3) {
                    val b = band(i, j)
                    if (b == null) miss++
                    else if (b[1] - b[0] >= thick) { wide++; miss = 0 }       // a letter or a crossing line touches it here
                    else { bands[i] = b; j = (b[0] + b[1]) / 2; miss = 0; wide = 0 }
                    i += dir
                }
            }
            val span = bands.keys.max() - bands.keys.min()
            val keep = span < need || bands.size < span * .8f
            for ((i, b) in bands) for (j in b[0]..b[1]) used[j * n + i] = true
            if (!keep) for ((i, b) in bands) for (j in max(0, b[0] - 1)..min(m - 1, b[1] + 1)) if (across) out[i, j] = 255 else out[j, i] = 255
        }
    }
}
