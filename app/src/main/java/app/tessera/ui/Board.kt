package app.tessera.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import app.tessera.Mark
import app.tessera.Puzzle
import kotlinx.coroutines.launch

@Composable
fun Board(
    puzzle: Puzzle,
    marks: List<Mark>,
    conflicts: Set<Int>,
    solved: Boolean,
    onTap: (Int) -> Unit,
    onDragStart: (Int) -> Unit,
    onDragOver: (Int) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = puzzle.n
    val dark = isSystemInDarkTheme()
    val palette = if (dark) RegionColorsDark else RegionColors
    val haptics = LocalHapticFeedback.current

    // Pop-in animation for each gem.
    val gemScale = remember(puzzle) { mutableStateMapOf<Int, Animatable<Float, AnimationVector1D>>() }
    LaunchedEffect(marks) {
        val gems = marks.indices.filter { marks[it] == Mark.GEM }.toSet()
        gemScale.keys.retainAll(gems)
        for (g in gems) if (g !in gemScale) {
            val a = Animatable(0.3f)
            gemScale[g] = a
            launch { a.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        }
    }
    val win by animateFloatAsState(if (solved) 1f else 0f, tween(700), label = "win")

    // Rows, columns and regions holding 2+ gems get a warning tint.
    val badCells = remember(marks, puzzle) {
        val rows = IntArray(n); val cols = IntArray(n); val regs = IntArray(n)
        marks.forEachIndexed { i, m ->
            if (m == Mark.GEM) { rows[i / n]++; cols[i % n]++; regs[puzzle.regions[i]]++ }
        }
        BooleanArray(n * n) { i -> rows[i / n] > 1 || cols[i % n] > 1 || regs[puzzle.regions[i]] > 1 }
    }

    val tap by rememberUpdatedState(onTap)
    val dStart by rememberUpdatedState(onDragStart)
    val dOver by rememberUpdatedState(onDragOver)
    val dEnd by rememberUpdatedState(onDragEnd)

    Canvas(
        modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(n) {
                fun cellAt(o: Offset): Int? {
                    val cs = size.width.toFloat() / n
                    val r = (o.y / cs).toInt(); val c = (o.x / cs).toInt()
                    return if (o.x >= 0 && o.y >= 0 && r < n && c < n) r * n + c else null
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = cellAt(down.position) ?: return@awaitEachGesture
                    var dragging = false
                    var last = start
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val cell = cellAt(ch.position)
                        if (cell != null && cell != last) {
                            if (!dragging) { dragging = true; dStart(start) }
                            dOver(cell)
                            last = cell
                        }
                        ch.consume()
                    }
                    if (dragging) dEnd() else {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        tap(start)
                    }
                }
            }
    ) {
        val cs = size.width / n
        val thin = 1.dp.toPx()
        val thick = 2.5.dp.toPx()

        // Cells
        for (i in 0 until n * n) {
            val r = i / n; val c = i % n
            val tl = Offset(c * cs, r * cs)
            var color = palette[puzzle.regions[i] % palette.size]
            if (win > 0f) color = lerp(color, lerp(color, Color.White, 0.35f), win * 0.6f)
            drawRect(color, tl, Size(cs, cs))
            if (badCells[i] && !solved) hatch(tl, cs, ConflictRed.copy(alpha = 0.35f))
        }

        // Thin grid lines inside regions
        val gridColor = Ink.copy(alpha = 0.18f)
        for (k in 1 until n) {
            drawLine(gridColor, Offset(k * cs, 0f), Offset(k * cs, size.height), thin)
            drawLine(gridColor, Offset(0f, k * cs), Offset(size.width, k * cs), thin)
        }
        // Thick borders between regions
        for (r in 0 until n) for (c in 0 until n) {
            val g = puzzle.region(r, c)
            if (c + 1 < n && puzzle.region(r, c + 1) != g)
                drawLine(Ink, Offset((c + 1) * cs, r * cs - thick / 2), Offset((c + 1) * cs, (r + 1) * cs + thick / 2), thick, StrokeCap.Square)
            if (r + 1 < n && puzzle.region(r + 1, c) != g)
                drawLine(Ink, Offset(c * cs - thick / 2, (r + 1) * cs), Offset((c + 1) * cs + thick / 2, (r + 1) * cs), thick, StrokeCap.Square)
        }
        drawRoundRect(Ink, style = Stroke(thick * 2), cornerRadius = CornerRadius(14.dp.toPx()))

        // Marks
        for (i in 0 until n * n) {
            val center = Offset((i % n + 0.5f) * cs, (i / n + 0.5f) * cs)
            when (marks.getOrNull(i)) {
                Mark.CROSS -> {
                    val d = cs * 0.11f
                    val sw = (cs * 0.045f).coerceAtLeast(1.5f)
                    val col = Ink.copy(alpha = 0.55f)
                    drawLine(col, center + Offset(-d, -d), center + Offset(d, d), sw, StrokeCap.Round)
                    drawLine(col, center + Offset(-d, d), center + Offset(d, -d), sw, StrokeCap.Round)
                }
                Mark.GEM -> {
                    val s = gemScale[i]?.value ?: 1f
                    val col = when {
                        i in conflicts && !solved -> ConflictRed
                        else -> lerp(Ink, Gold, win)
                    }
                    sparkle(center, cs * 0.34f * s, col)
                }
                else -> {}
            }
        }
    }
}

/** Four-pointed sparkle — the game piece. */
private fun DrawScope.sparkle(center: Offset, radius: Float, color: Color) {
    val k = 0.22f // waist of the curves; lower = sharper points
    val p = Path().apply {
        moveTo(0f, -1f)
        quadraticTo(k, -k, 1f, 0f)
        quadraticTo(k, k, 0f, 1f)
        quadraticTo(-k, k, -1f, 0f)
        quadraticTo(-k, -k, 0f, -1f)
        close()
    }
    translate(center.x, center.y) {
        scale(radius, radius, pivot = Offset.Zero) { drawPath(p, color) }
    }
}

private fun DrawScope.hatch(topLeft: Offset, cs: Float, color: Color) {
    val step = cs / 4f
    val sw = cs * 0.06f
    clipRect(topLeft.x, topLeft.y, topLeft.x + cs, topLeft.y + cs) {
        var x = -cs
        while (x < cs) {
            drawLine(color, Offset(topLeft.x + x, topLeft.y + cs), Offset(topLeft.x + x + cs, topLeft.y), sw)
            x += step
        }
    }
}
