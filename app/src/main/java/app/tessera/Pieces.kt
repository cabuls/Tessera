package app.tessera

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** The six animals, drawn in a unit box (about -1..1) so they scale to any cell. */
object Pieces {
    const val INK = 0xFF1F1D2B.toInt()
    const val GOLD = 0xFFC9962E.toInt()
    const val RED = 0xFFE03B3B.toInt()

    val KINDS = listOf("cow" to "Cow", "chip" to "Chipmunk", "bat" to "Bat", "panda" to "Panda", "frog" to "Frog", "beaver" to "Beaver")

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = INK }
    private val rect = RectF()
    private val path = Path()

    private fun c(hex: Long) = hex.toInt()
    private fun rad(r: Float) = Math.toDegrees(r.toDouble()).toFloat()

    /** A filled (and optionally outlined) ellipse, like the web version's E(). */
    private fun E(cv: Canvas, x: Float, y: Float, rx: Float, ry: Float, rot: Float, fillColor: Int?, stroke: Float = 0f) {
        cv.save(); cv.translate(x, y); if (rot != 0f) cv.rotate(rad(rot))
        rect.set(-rx, -ry, rx, ry)
        if (fillColor != null) { fill.color = fillColor; cv.drawOval(rect, fill) }
        if (stroke > 0f) { line.color = INK; line.strokeWidth = stroke; line.strokeCap = Paint.Cap.BUTT; cv.drawOval(rect, line) }
        cv.restore()
    }

    private fun eye(cv: Canvas, x: Float, y: Float) { E(cv, x, y, .1f, .11f, 0f, INK); E(cv, x + .035f, y - .04f, .035f, .035f, 0f, -1) }

    private fun strokePath(cv: Canvas, color: Int, w: Float, round: Boolean = true) {
        line.color = color; line.strokeWidth = w
        line.strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
        line.strokeJoin = Paint.Join.ROUND
        cv.drawPath(path, line)
    }

    private fun cow(cv: Canvas) {
        val L = .07f
        for (s in intArrayOf(-1, 1)) {
            E(cv, s * .42f, -.8f, .1f, .2f, s * .5f, c(0xFFEFE0BD), L)
            E(cv, s * .8f, -.42f, .3f, .15f, s * .35f, c(0xFFF7F3EC), L)
            E(cv, s * .8f, -.42f, .17f, .07f, s * .35f, c(0xFFF2A7B5))
        }
        E(cv, 0f, -.08f, .66f, .74f, 0f, c(0xFFFBF8F2), L)
        cv.save(); path.reset(); rect.set(-.62f, -.78f, .62f, .62f); path.addOval(rect, Path.Direction.CW); cv.clipPath(path)
        E(cv, -.42f, -.5f, .34f, .26f, .4f, c(0xFF2B2730)); E(cv, .5f, .12f, .2f, .16f, -.3f, c(0xFF2B2730))
        cv.restore()
        E(cv, 0f, .47f, .56f, .35f, 0f, c(0xFFF4A9B8), L)
        E(cv, -.2f, .48f, .07f, .1f, 0f, c(0xFF7A3A4A)); E(cv, .2f, .48f, .07f, .1f, 0f, c(0xFF7A3A4A))
        eye(cv, -.27f, -.06f); eye(cv, .27f, -.06f)
    }

    private fun chip(cv: Canvas) {
        val L = .07f; val dark = c(0xFF4E2C14); val cream = c(0xFFF6E2C2)
        for (s in intArrayOf(-1, 1)) { E(cv, s * .5f, -.64f, .2f, .2f, 0f, c(0xFF9A5A2B), L); E(cv, s * .5f, -.62f, .1f, .1f, 0f, c(0xFFE9B98F)) }
        E(cv, 0f, 0f, .78f, .7f, 0f, c(0xFFC07A3E), L)
        for (s in intArrayOf(-1, 1)) {
            E(cv, s * .4f, .3f, .34f, .27f, 0f, cream)
            E(cv, s * .33f, -.29f, .2f, .055f, s * .25f, cream)
            E(cv, s * .36f, -.09f, .23f, .07f, -s * .12f, dark)
        }
        E(cv, 0f, -.42f, .075f, .22f, 0f, dark); E(cv, 0f, .3f, .24f, .19f, 0f, cream)
        eye(cv, -.3f, -.09f); eye(cv, .3f, -.09f); E(cv, 0f, .17f, .085f, .06f, 0f, c(0xFF3A2418))
        path.reset(); path.moveTo(0f, .22f); path.lineTo(0f, .3f); path.moveTo(-.09f, .34f); path.quadTo(0f, .4f, .09f, .34f)
        strokePath(cv, c(0xFF3A2418), .045f)
    }

    private fun bat(cv: Canvas) {
        val L = .07f; val body = c(0xFF6A5A86); val wing = c(0xFF463A5E); val pink = c(0xFFE9A2B8)
        for (s in intArrayOf(-1, 1)) {
            path.reset(); path.moveTo(s * .35f, -.15f); path.quadTo(s * .7f, -.55f, s * 1.02f, -.32f); path.quadTo(s * .9f, -.05f, s * .98f, .18f)
            path.quadTo(s * .8f, .08f, s * .72f, .28f); path.quadTo(s * .6f, .12f, s * .48f, .3f); path.quadTo(s * .42f, .1f, s * .3f, .12f); path.close()
            fill.color = wing; cv.drawPath(path, fill); strokePath(cv, INK, L, round = false)
            path.reset(); path.moveTo(s * .1f, -.36f); path.lineTo(s * .4f, -.86f); path.lineTo(s * .47f, -.26f); path.close()
            fill.color = body; cv.drawPath(path, fill); strokePath(cv, INK, L, round = false)
            path.reset(); path.moveTo(s * .2f, -.4f); path.lineTo(s * .38f, -.7f); path.lineTo(s * .41f, -.36f); path.close()
            fill.color = pink; cv.drawPath(path, fill)
        }
        E(cv, 0f, 0f, .5f, .48f, 0f, body, L)
        for (s in intArrayOf(-1, 1)) {
            E(cv, s * .19f, -.06f, .14f, .15f, 0f, -1); E(cv, s * .17f, -.04f, .075f, .085f, 0f, INK); E(cv, s * .15f, -.08f, .025f, .025f, 0f, -1)
        }
        E(cv, 0f, .12f, .05f, .035f, 0f, c(0xFF2A2236))
        path.reset(); path.moveTo(-.14f, .22f); path.quadTo(0f, .3f, .14f, .22f); strokePath(cv, INK, .045f)
        fill.color = -1
        for (s in intArrayOf(-1, 1)) {
            path.reset(); path.moveTo(s * .1f, .235f); path.lineTo(s * .035f, .255f); path.lineTo(s * .075f, .37f); path.close(); cv.drawPath(path, fill)
        }
    }

    private fun panda(cv: Canvas) {
        val L = .07f; val blk = c(0xFF24212B)
        for (s in intArrayOf(-1, 1)) E(cv, s * .55f, -.55f, .22f, .22f, 0f, blk, L)
        E(cv, 0f, 0f, .74f, .66f, 0f, c(0xFFFBFAF7), L)
        for (s in intArrayOf(-1, 1)) {
            E(cv, s * .3f, -.06f, .17f, .23f, -s * .5f, blk); E(cv, s * .3f, -.09f, .07f, .075f, 0f, -1)
            E(cv, s * .31f, -.08f, .038f, .042f, 0f, INK); E(cv, s * .5f, .24f, .1f, .06f, 0f, c(0x8CF08CA0))
        }
        E(cv, 0f, .2f, .11f, .075f, 0f, blk)
        path.reset(); path.moveTo(0f, .26f); path.lineTo(0f, .33f); path.moveTo(-.12f, .37f)
        path.quadTo(-.06f, .43f, 0f, .34f); path.quadTo(.06f, .43f, .12f, .37f); strokePath(cv, blk, .05f)
    }

    private fun frog(cv: Canvas) {
        val L = .07f; val g = c(0xFF78C44C); val dk = c(0xFF3C7F27)
        for (s in intArrayOf(-1, 1)) E(cv, s * .4f, -.42f, .27f, .27f, 0f, g, L)
        E(cv, 0f, .12f, .82f, .56f, 0f, g, L)
        for (s in intArrayOf(-1, 1)) {
            E(cv, s * .4f, -.44f, .18f, .18f, 0f, -1); E(cv, s * .4f, -.42f, .09f, .11f, 0f, INK); E(cv, s * .36f, -.47f, .03f, .03f, 0f, -1)
            E(cv, s * .58f, .26f, .11f, .07f, 0f, c(0x8CF0788C)); E(cv, s * .1f, .02f, .03f, .025f, 0f, dk)
        }
        path.reset(); path.moveTo(-.42f, .22f); path.quadTo(0f, .5f, .42f, .22f); strokePath(cv, dk, .06f)
    }

    private fun beaver(cv: Canvas) {
        val L = .07f; val fur = c(0xFF8B5A2B); val lite = c(0xFFC9935E); val dark = c(0xFF3B2412)
        for (s in intArrayOf(-1, 1)) { E(cv, s * .56f, -.52f, .17f, .17f, 0f, fur, L); E(cv, s * .56f, -.5f, .08f, .08f, 0f, dark) }
        E(cv, 0f, 0f, .74f, .68f, 0f, fur, L); E(cv, 0f, .26f, .42f, .3f, 0f, lite)
        for (s in intArrayOf(-1, 1)) E(cv, s * .38f, .06f, .08f, .05f, 0f, c(0x73F08C8C))
        path.reset(); path.moveTo(-.2f, .32f); path.quadTo(0f, .4f, .2f, .32f); strokePath(cv, dark, .045f)
        path.reset(); rect.set(-.13f, .35f, .13f, .61f)
        path.addRoundRect(rect, floatArrayOf(0f, 0f, 0f, 0f, .06f, .06f, .06f, .06f), Path.Direction.CW)
        fill.color = c(0xFFFFF8E8); cv.drawPath(path, fill); strokePath(cv, INK, .04f, round = false)
        path.reset(); path.moveTo(0f, .35f); path.lineTo(0f, .61f); strokePath(cv, INK, .04f, round = false)
        E(cv, 0f, .14f, .15f, .1f, 0f, dark); E(cv, -.05f, .11f, .04f, .025f, 0f, c(0x8CFFFFFF))
        eye(cv, -.3f, -.14f); eye(cv, .3f, -.14f)
    }

    /** state: "" normal (with a soft shadow), "bad" red disc, "gold" gold disc. */
    fun draw(cv: Canvas, x: Float, y: Float, r: Float, state: String, kind: String, rot: Float = 0f) {
        cv.save(); cv.translate(x, y); cv.scale(r, r); if (rot != 0f) cv.rotate(rad(rot))
        when (state) {
            "bad" -> E(cv, 0f, 0f, 1.02f, 1.02f, 0f, RED)
            "gold" -> E(cv, 0f, 0f, 1.02f, 1.02f, 0f, GOLD)
            else -> E(cv, 0f, .82f, .62f, .13f, 0f, 0x38000000)
        }
        when (kind) {
            "chip" -> chip(cv); "bat" -> bat(cv); "panda" -> panda(cv)
            "frog" -> frog(cv); "beaver" -> beaver(cv); else -> cow(cv)
        }
        cv.restore()
    }
}
