package app.tessera.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tessera.Pieces
import app.tessera.R

/** Colours, the same as the web version's CSS variables. */
data class Pal(
    val bg: Color, val ink: Color, val muted: Color, val panel: Color, val line: Color,
    val btn: Color, val btnInk: Color, val dark: Boolean,
)

val LightPal = Pal(Color(0xFFFAF8F5), Color(0xFF1F1D2B), Color(0xFF6B6878), Color(0xFFF0ECE6), Color(0xFFD9D4CC),
    Color(0xFF1F1D2B), Color.White, false)
val DarkPal = Pal(Color(0xFF121117), Color(0xFFECE9F2), Color(0xFF9D9AAB), Color(0xFF1E1D26), Color(0xFF2E2C38),
    Color(0xFFECE9F2), Color(0xFF1F1D2B), true)
val GoldText = Color(0xFFB8862B)
val PenaltyRed = Color(0xFFE03B3B)

val LocalPal = staticCompositionLocalOf { LightPal }

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun figtree(w: Int) = Font(R.font.figtree, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Figtree = FontFamily(figtree(400), figtree(500), figtree(600), figtree(700))

@Composable
fun T(
    text: String, size: TextUnit = 16.sp, weight: Int = 400, color: Color = LocalPal.current.ink,
    modifier: Modifier = Modifier, align: TextAlign? = null, lineHeight: TextUnit = TextUnit.Unspecified, tabular: Boolean = false,
) {
    BasicText(
        text, modifier,
        style = TextStyle(
            fontFamily = Figtree, fontSize = size, fontWeight = FontWeight(weight), color = color,
            textAlign = align ?: TextAlign.Unspecified, lineHeight = lineHeight,
            fontFeatureSettings = if (tabular) "tnum" else null,
        ),
    )
}

/** An outlined button like the web version's .btn (solid = the dark filled one). */
@Composable
fun Btn(text: String, onClick: () -> Unit, enabled: Boolean = true, solid: Boolean = false, icon: (@Composable () -> Unit)? = null) {
    val pal = LocalPal.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier
            .alpha(if (enabled) 1f else .4f)
            .defaultMinSize(minWidth = 92.dp, minHeight = 44.dp)
            .clip(shape)
            .then(if (solid) Modifier.background(pal.btn) else Modifier)
            .border(1.dp, if (solid) pal.btn else pal.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) { icon(); Spacer(Modifier.width(8.dp)) }
        T(text, 16.sp, if (solid) 600 else 500, if (solid) pal.btnInk else pal.ink)
    }
}

/** The small on/off switch. */
@Composable
fun Toggle(on: Boolean, onChange: (Boolean) -> Unit, label: String) {
    val pal = LocalPal.current
    Box(
        Modifier
            .size(42.dp, 24.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) pal.btn else pal.line)
            .clickable(role = Role.Switch) { onChange(!on) }
            .semantics { contentDescription = label + if (on) ", on" else ", off" },
    ) {
        Box(
            Modifier
                .offset(x = if (on) 21.dp else 3.dp, y = 3.dp)
                .size(18.dp)
                .background(if (on) pal.btnInk else Color.White, CircleShape),
        )
    }
}

@Composable
fun Spinner() {
    val pal = LocalPal.current
    val a by rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart), label = "spin",
    )
    Canvas(Modifier.size(28.dp)) {
        val w = 2.dp.toPx()
        drawCircle(pal.line, size.minDimension / 2 - w / 2, style = Stroke(w))
        drawArc(pal.muted, a - 90f, 90f, false, topLeft = Offset(w / 2, w / 2),
            size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w), style = Stroke(w))
    }
}

/** Line icons drawn from the web version's SVG paths. */
@Composable
fun LineIcon(kind: String, color: Color, box: Float, sizeDp: Dp = box.dp, stroke: Float = 2f) {
    Canvas(Modifier.size(sizeDp)) {
        scale(size.width / box, pivot = Offset.Zero) { linePaths(kind, color, stroke) }
    }
}

private fun DrawScope.linePaths(kind: String, color: Color, sw: Float) {
    val st = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val p = Path()
    when (kind) {
        "back" -> { p.moveTo(17f, 10f); p.lineTo(3f, 10f); p.moveTo(9f, 4f); p.lineTo(3f, 10f); p.lineTo(9f, 16f) }
        "menu" -> { for (y in listOf(4.5f, 9f, 13.5f)) { p.moveTo(3f, y); p.lineTo(15f, y) } }
        "cal" -> {
            drawRoundRect(color, Offset(2.5f, 3.5f), androidx.compose.ui.geometry.Size(13f, 12f),
                androidx.compose.ui.geometry.CornerRadius(2.5f), style = st)
            p.moveTo(2.5f, 7.5f); p.lineTo(15.5f, 7.5f); p.moveTo(6f, 2f); p.lineTo(6f, 5f); p.moveTo(12f, 2f); p.lineTo(12f, 5f)
        }
        "return" -> {
            p.moveTo(7f, 4f); p.lineTo(3f, 8f); p.lineTo(7f, 12f)
            p.moveTo(3f, 8f); p.lineTo(10.5f, 8f); p.cubicTo(12.98f, 8f, 15f, 10.02f, 15f, 12.5f); p.cubicTo(15f, 14.98f, 12.98f, 17f, 10.5f, 17f); p.lineTo(8f, 17f)
        }
    }
    drawPath(p, color, style = st)
}

/** One of the animals, drawn by the same code as the board. */
@Composable
fun PieceIcon(kind: String, sizeDp: Dp = 38.dp) {
    Canvas(Modifier.size(sizeDp)) {
        drawIntoCanvas { Pieces.draw(it.nativeCanvas, size.width / 2, size.height * 20f / 38f, size.width * 15f / 38f, "", kind) }
    }
}

/** A grid whose columns are at least [min] wide (like CSS repeat(auto-fill, minmax(min, 1fr))). */
@Composable
fun AutoGrid(min: Dp, gap: Dp, count: Int, item: @Composable (Int, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = maxOf(1, ((maxWidth + gap) / (min + gap)).toInt())
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (r in 0 until (count + cols - 1) / cols) {
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (c in 0 until cols) {
                        val i = r * cols + c
                        if (i < count) item(i, Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
fun Card(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val pal = LocalPal.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(pal.panel)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(18.dp),
    ) { content() }
}

@Composable
fun Pill(text: String) {
    val pal = LocalPal.current
    Box(Modifier.clip(RoundedCornerShape(99.dp)).background(pal.btn).padding(horizontal = 14.dp, vertical = 6.dp)) {
        T(text, 16.sp, 600, pal.btnInk)
    }
}

@Composable
fun Gap(h: Dp) = Spacer(Modifier.height(h))
