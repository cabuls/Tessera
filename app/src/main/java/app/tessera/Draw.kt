package app.tessera

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private fun mix(a: Int, b: Int, t: Float): Int {
    fun ch(v: Int, s: Int) = (v shr s) and 255
    fun m(s: Int) = Math.round(ch(a, s) + (ch(b, s) - ch(a, s)) * t)
    return Color.rgb(m(16), m(8), m(0))
}

private fun lum(c: Int): Double =
    .2126 * ((c shr 16) and 255) / 255.0 + .7152 * ((c shr 8) and 255) / 255.0 + .0722 * (c and 255) / 255.0

private fun withAlpha(c: Int, a: Float) = (Math.round(a.coerceIn(0f, 1f) * 255) shl 24) or (c and 0xFFFFFF)

/** Draws the board (cells, borders, marks, animals and the board-based celebrations). */
object BoardPainter {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    /** Returns true while something is still animating. */
    fun draw(cv: Canvas, g: Game, W: Float, dpr: Float, dark: Boolean): Boolean {
        val S = g.S; val p = S.p ?: return false
        val n = p.n; val cs = W / n; val t = now()
        val pal = Engine.PAL.map { val c = it or (0xFF shl 24); if (dark) mix(c, 0xFF26242E.toInt(), .14f) else c }
        fun colOf(r: Int) = if (p.col.size == n) p.col[r] else r % pal.size
        val dead = Engine.deadAreas(p, S.marks)
        val wp = if (S.solved) min(1f, (t - g.winAt) / 700f) else 0f
        var busy = wp > 0 && wp < 1
        val rows = IntArray(n); val cols = IntArray(n); val regs = IntArray(n)
        S.marks.forEachIndexed { i, v -> if (v == 2) { rows[i / n]++; cols[i % n]++; regs[p.reg[i]]++ } }
        val bad = Engine.conflicts(p, S.marks)
        val out = if (g.autoX) Engine.ruledOut(p, S.marks) else null
        val cel = g.cel?.takeIf { S.solved }
        val te = if (cel != null) (t - cel.t0) / 1000f else 0f

        for (i in 0 until n * n) {
            val y = i / n; val x = i % n; val X = x * cs; val Y = y * cs
            var c = pal[colOf(p.reg[i])]
            if (wp > 0) c = mix(c, Color.WHITE, .15f * wp)
            fill.color = c; cv.drawRect(X, Y, X + cs + .5f, Y + cs + .5f, fill)
            if (cel != null) {
                var ov = 0
                if (cel.type == "ripple") {
                    val d = hypot(x - (n - 1) / 2f, y - (n - 1) / 2f)
                    val a = max(0f, 1 - abs(d - (te % 1.8f) * n * .5f) / 1.3f) * max(0f, 1 - te / 5.4f)
                    if (a > 0) ov = withAlpha(Color.WHITE, .6f * a)
                } else if (cel.type == "rainbow") {
                    val a = max(0f, 1 - abs((x + y) / (2f * n - 2) - ((te % 2.6f) / 2.4f * 1.6f - .3f)) / .22f) * min(1f, (5.4f - te) / .6f)
                    if (a > 0) ov = withAlpha(hsl(((x + y) * 28 + te * 120) % 360, .95f, .62f), .65f * a)
                }
                if (ov != 0) { fill.color = ov; cv.drawRect(X, Y, X + cs + .5f, Y + cs + .5f, fill) }
            }
            if (!S.solved && (rows[y] > 1 || cols[x] > 1 || regs[p.reg[i]] > 1 || y in dead.rows || x in dead.cols || p.reg[i] in dead.regs)) {
                cv.save(); cv.clipRect(X, Y, X + cs, Y + cs)
                line.color = Color.argb(82, 20, 18, 30)
                line.strokeWidth = cs * .06f; line.strokeCap = Paint.Cap.BUTT
                var d = -cs
                while (d < cs) { cv.drawLine(X + d, Y + cs, X + d + cs, Y, line); d += cs / 4 }
                cv.restore()
            }
        }
        // grid
        line.color = Color.argb(56, 20, 18, 30); line.strokeWidth = dpr; line.strokeCap = Paint.Cap.BUTT
        for (k in 1 until n) { cv.drawLine(k * cs, 0f, k * cs, W, line); cv.drawLine(0f, k * cs, W, k * cs, line) }
        // region borders
        line.color = Pieces.INK; line.strokeWidth = 2.5f * dpr; line.strokeCap = Paint.Cap.SQUARE
        path.reset()
        for (y in 0 until n) for (x in 0 until n) {
            val r = p.reg[y * n + x]
            if (x + 1 < n && p.reg[y * n + x + 1] != r) { path.moveTo((x + 1) * cs, y * cs); path.lineTo((x + 1) * cs, (y + 1) * cs) }
            if (y + 1 < n && p.reg[(y + 1) * n + x] != r) { path.moveTo(x * cs, (y + 1) * cs); path.lineTo((x + 1) * cs, (y + 1) * cs) }
        }
        cv.drawPath(path, line)
        line.strokeWidth = 5 * dpr; line.strokeCap = Paint.Cap.BUTT; cv.drawRect(0f, 0f, W, W, line)

        // marks and animals
        for (i in 0 until n * n) {
            val cx = (i % n + .5f) * cs; val cy = (i / n + .5f) * cs; val v = S.marks[i]
            if (v == 1 || (v == 0 && out != null && out[i])) {
                val d = cs * .11f; val light = lum(Engine.PAL[colOf(p.reg[i])]) < .3
                line.color = if (light) Color.argb(217, 255, 255, 255) else Color.argb(191, 20, 18, 30)
                line.strokeWidth = max(1.5f * dpr, cs * .05f); line.strokeCap = Paint.Cap.ROUND
                cv.drawLine(cx - d, cy - d, cx + d, cy + d, line); cv.drawLine(cx - d, cy + d, cx + d, cy - d, line)
            } else if (v == 3) {
                val d = cs * .2f; line.strokeCap = Paint.Cap.ROUND
                for ((col, w) in listOf(Color.WHITE to cs * .16f, Pieces.RED to cs * .09f)) {
                    line.color = col; line.strokeWidth = w
                    cv.drawLine(cx - d, cy - d, cx + d, cy + d, line); cv.drawLine(cx - d, cy + d, cx + d, cy - d, line)
                }
            } else if (v == 2) {
                val age = (t - (g.born[i] ?: 0L)) / 320f
                if (age < 1) busy = true
                val s = if (age < 1) .3f + .7f * (1 - exp(-age * 6)) + .12f * sin(age * PI.toFloat()) * (1 - age) else 1f
                var dy = 0f; var rot = 0f; var sc = 1f
                if (cel != null) {
                    val k = i / n
                    when (cel.type) {
                        "hop" -> { val ph = (te % 1.5f) - k * .07f; if (te < 5 && ph > 0 && ph < .45f) dy = -sin(ph / .45f * PI.toFloat()) * cs * .32f }
                        "spin" -> { val ph = min(1f, max(0f, ((te % 2.7f) - k * .09f) / .7f)); rot = (1 - cos(ph * PI.toFloat())) * PI.toFloat() }
                        "dance" -> { val env = max(0f, 1 - te / 5.2f); rot = sin(te * 11 + k) * .35f * env; sc = 1 + .14f * sin(te * 11 + k + 1) * env }
                    }
                }
                val state = if (i in bad && !S.solved) "bad" else if (wp > .5f) "gold" else ""
                Pieces.draw(cv, cx, cy + dy, cs * .42f * s * sc, state, g.piece, rot)
            }
        }
        val f = g.flash
        if (f != null) {
            val a = (t - f.t) / 1600f
            if (a >= 1) g.flash = null else {
                busy = true
                val X = (f.i % n) * cs; val Y = (f.i / n) * cs; val pad = cs * .06f * (1 + sin(a * PI.toFloat() * 4) * .5f)
                line.color = withAlpha(if (f.bad) Pieces.RED else Color.WHITE, 1 - a * a)
                line.strokeWidth = max(3 * dpr, cs * .08f); line.strokeCap = Paint.Cap.BUTT
                cv.drawRect(X + pad, Y + pad, X + cs - pad, Y + cs - pad, line)
            }
        }
        if (cel != null && t - cel.t0 < cel.dur) busy = true
        return busy
    }
}

fun hsl(h: Float, s: Float, l: Float): Int = run {
    val c = (1 - abs(2 * l - 1)) * s; val hp = h / 60f; val x = c * (1 - abs(hp % 2 - 1))
    val (r1, g1, b1) = when {
        hp < 1 -> Triple(c, x, 0f); hp < 2 -> Triple(x, c, 0f); hp < 3 -> Triple(0f, c, x)
        hp < 4 -> Triple(0f, x, c); hp < 5 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    val m = l - c / 2
    Color.rgb(Math.round((r1 + m) * 255), Math.round((g1 + m) * 255), Math.round((b1 + m) * 255))
}

/** One particle of an overlay celebration; which fields matter depends on the kind. */
class Particle(
    val x: Float = 0f, val y: Float = 0f, val vx: Float = 0f, val vy: Float = 0f, val rot: Float = 0f, val vr: Float = 0f,
    val w: Float = 0f, val h: Float = 0f, val f: Float = 0f, val vf: Float = 0f, val d: Float = 0f, val s: Float = 0f,
    val v: Float = 0f, val ph: Float = 0f, val r: Float = 0f, val c: Int = 0, val c2: Int = 0, val o: Float = 0f,
    val sp: FloatArray? = null,
)

/** Draws confetti, fireworks, hearts, balloons and stars over the whole play area (sizes in dp). */
object FxPainter {
    private val NEON = intArrayOf(0xFFFF2D55.toInt(), 0xFFFFD60A.toInt(), 0xFF30F06A.toInt(), 0xFF1E90FF.toInt(),
        0xFFC95BFF.toInt(), 0xFFFF9F0A.toInt(), 0xFF5CE1FF.toInt(), 0xFFFF4FD8.toInt())
    private val OVERLAY = setOf("confetti", "fireworks", "hearts", "balloons", "stars")
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val rect = RectF()

    private fun R() = Random.nextFloat()
    private fun col() = Engine.PAL[Random.nextInt(Engine.PAL.size)] or (0xFF shl 24)

    private fun make(type: String, FW: Float, FH: Float, bx: Float, by: Float, bw: Float, g: Game): List<Particle> {
        val P = ArrayList<Particle>(); val n = g.S.p!!.n; val cs = bw / n
        when (type) {
            "confetti" -> repeat(280) {
                P += Particle(x = R() * FW, y = -R() * FH * 1.9f - 10, vx = (R() - .5f) * 90, vy = 150 + R() * 170, rot = R() * 6.3f,
                    vr = (R() - .5f) * 10, w = 6 + R() * 5, h = 10 + R() * 7, c = col(), f = R() * 6.3f, vf = 4 + R() * 7)
            }
            "fireworks" -> for (i in 0 until 13) {
                val sp = FloatArray(52) { 80 + R() * 190 }
                P += Particle(d = i * .33f + R() * .12f, x = bx + bw * (.12f + R() * .76f), y = by + bw * (.1f + R() * .6f),
                    c = NEON[i % NEON.size], c2 = NEON[(i + 3) % NEON.size], o = R() * 6.3f, sp = sp)
            }
            "hearts" -> g.S.marks.forEachIndexed { i, v ->
                if (v != 2) return@forEachIndexed
                val hc = intArrayOf(0xFFFF5A7A.toInt(), 0xFFFF8FA8.toInt(), 0xFFE03B5A.toInt())
                for (j in 0 until 6) P += Particle(d = (i / n) * .06f + j * .6f + R() * .25f, x = bx + (i % n + .5f) * cs + (R() - .5f) * cs * .4f,
                    y = by + ((i / n) + .3f) * cs, s = 8 + R() * 8, v = 45 + R() * 45, ph = R() * 6.3f, c = hc[j % 3])
            }
            "balloons" -> repeat(26) { P += Particle(d = R() * 3.2f, x = FW * (.05f + R() * .9f), v = 120 + R() * 90, r = 15 + R() * 10, c = col(), ph = R() * 6.3f) }
            "stars" -> repeat(90) {
                P += Particle(d = R() * 4.4f, x = bx - 20 + R() * (bw + 40), y = by - 20 + R() * (bw + 40), s = 6 + R() * 12,
                    c = if (R() < .5f) Color.WHITE else 0xFFFFD45A.toInt())
            }
        }
        return P
    }

    private fun star4(cv: Canvas, x: Float, y: Float, r: Float, c: Int) {
        val k = .22f
        path.reset(); path.moveTo(x, y - r); path.quadTo(x + k * r, y - k * r, x + r, y); path.quadTo(x + k * r, y + k * r, x, y + r)
        path.quadTo(x - k * r, y + k * r, x - r, y); path.quadTo(x - k * r, y - k * r, x, y - r)
        fill.color = c; cv.drawPath(path, fill)
    }

    private fun heart(cv: Canvas, x: Float, y: Float, s: Float, c: Int) {
        path.reset(); path.moveTo(x, y + s * .35f)
        path.cubicTo(x - s, y - s * .3f, x - s * .45f, y - s, x, y - s * .45f)
        path.cubicTo(x + s * .45f, y - s, x + s, y - s * .3f, x, y + s * .35f)
        fill.color = c; cv.drawPath(path, fill)
    }

    private fun dot(cv: Canvas, x: Float, y: Float, r: Float, c: Int, a: Float) { fill.color = withAlpha(c, a); cv.drawCircle(x, y, r, fill) }

    /** Everything in dp; the caller scales the canvas. Returns true while animating. */
    fun draw(cv: Canvas, g: Game, FW: Float, FH: Float, bx: Float, by: Float, bw: Float): Boolean {
        val cel = g.cel ?: return false
        val te = (now() - cel.t0) / 1000f; val T = cel.dur / 1000f
        if (te > T) { g.cel = null; g.kick(); return false }
        if (cel.type !in OVERLAY) return true
        val P = cel.particles ?: make(cel.type, FW, FH, bx, by, bw, g).also { cel.particles = it }
        val ga = min(1f, (T - te) / .6f)
        when (cel.type) {
            "fireworks" -> {
                val dim = min(min(1f, te / .4f), (T - te) / .6f) * .5f
                fill.color = withAlpha(0xFF0B0A14.toInt(), dim); rect.set(bx, by, bx + bw, by + bw); cv.drawRoundRect(rect, 14f, 14f, fill)
                for (p in P) {
                    val lt = te - p.d; if (lt < 0 || lt > 1.5f) continue
                    val a = 1 - lt / 1.5f
                    if (lt < .15f) dot(cv, p.x, p.y, 26f, Color.WHITE, (1 - lt / .15f) * .9f * ga)
                    val sp = p.sp!!
                    for (j in sp.indices) {
                        val v = sp[j]; val ang = j.toFloat() / sp.size * 6.283f + p.o
                        val x = p.x + cos(ang) * v * lt; val y = p.y + sin(ang) * v * lt + 70 * lt * lt
                        val c = if (j % 2 == 1) p.c else p.c2
                        dot(cv, x, y, 9 * a + 3, c, a * .28f * ga)
                        dot(cv, x, y, 3.8f * a + 1.4f, c, a * ga)
                        if (lt < .9f) dot(cv, x, y, 1.4f, Color.WHITE, (1 - lt / .9f) * ga)
                    }
                }
            }
            "confetti" -> for (p in P) {
                cv.save(); cv.translate(p.x + p.vx * te, p.y + p.vy * te); cv.rotate(Math.toDegrees((p.rot + p.vr * te).toDouble()).toFloat())
                cv.scale(1f, cos(p.f + p.vf * te).let { if (abs(it) < .001f) .001f else it })
                fill.color = withAlpha(p.c, ga); cv.drawRect(-p.w / 2, -p.h / 2, p.w / 2, p.h / 2, fill); cv.restore()
            }
            "hearts" -> for (p in P) {
                val lt = te - p.d; if (lt < 0) continue
                val a = max(0f, 1 - lt / 1.9f) * ga
                heart(cv, p.x + sin(lt * 3 + p.ph) * 8, p.y - p.v * lt, p.s * (.6f + .4f * min(1f, lt * 4)), withAlpha(p.c, a))
            }
            "balloons" -> for (p in P) {
                val lt = te - p.d; if (lt < 0) continue
                val y = FH + p.r * 2.5f - p.v * lt; val x = p.x + sin(lt * 1.6f + p.ph) * 14
                line.color = withAlpha(Color.rgb(120, 110, 130), .7f * ga); line.strokeWidth = 1.2f
                path.reset(); path.moveTo(x, y + p.r * 1.2f); path.quadTo(x - 6, y + p.r * 1.2f + 18, x + 2, y + p.r * 1.2f + 40); cv.drawPath(path, line)
                fill.color = withAlpha(p.c, ga); rect.set(x - p.r, y - p.r * 1.2f, x + p.r, y + p.r * 1.2f); cv.drawOval(rect, fill)
                path.reset(); path.moveTo(x - 4, y + p.r * 1.28f); path.lineTo(x + 4, y + p.r * 1.28f); path.lineTo(x, y + p.r * 1.15f); path.close(); cv.drawPath(path, fill)
                fill.color = withAlpha(Color.WHITE, .35f * ga)
                cv.save(); cv.translate(x - p.r * .35f, y - p.r * .45f); cv.rotate(Math.toDegrees(-.5).toFloat())
                rect.set(-p.r * .22f, -p.r * .35f, p.r * .22f, p.r * .35f); cv.drawOval(rect, fill); cv.restore()
            }
            "stars" -> for (p in P) {
                val lt = te - p.d; if (lt < 0 || lt > .9f) continue
                star4(cv, p.x, p.y, sin(lt / .9f * PI.toFloat()) * p.s, withAlpha(p.c, ga))
            }
        }
        return true
    }
}
