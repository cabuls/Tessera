package app.tessera.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import app.tessera.DAILY
import app.tessera.Game
import app.tessera.GameState
import app.tessera.LABEL
import app.tessera.Mode
import app.tessera.Pieces
import app.tessera.SIZES
import app.tessera.fmt
import app.tessera.now
import app.tessera.today
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

private fun niceDate(iso: String, long: Boolean = false): String =
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern(if (long) "EEEE, MMM d" else "MMM d"))

private fun modeName(m: Mode) = if (m.isDaily) "Daily · " + niceDate(m.daily!!) else "${m.size}×${m.size}"

@Composable
fun App(g: Game) {
    val pal = if (isSystemInDarkTheme()) DarkPal else LightPal
    CompositionLocalProvider(LocalPal provides pal) {
        g.version // recompose on every change
        BackHandler(enabled = g.view == "game") { g.show("menu") }
        Box(
            Modifier
                .fillMaxSize()
                .background(pal.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp),
        ) {
            if (g.view == "menu") Menu(g) else GameScreen(g)
        }
    }
}

// ---------- the puzzle screen ----------

@Composable
private fun GameScreen(g: Game) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val short = LocalConfiguration.current.screenHeightDp < 600
    Column(Modifier.fillMaxSize()) {
        TopBar(g)
        Stage(g, Modifier.weight(1f))
        Footer(g, short)
    }
}

@Composable
private fun TopBar(g: Game) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val pal = LocalPal.current
    val S = g.S
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) { while (true) { tick = now(); delay(250) } }
    tick
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Row(Modifier.widthIn(max = 720.dp).fillMaxWidth().height(60.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button) { g.show("menu") }
                    .semantics { contentDescription = "Menu" },
                contentAlignment = Alignment.Center,
            ) { LineIcon("back", pal.ink, 20f) }
            T(modeName(S.mode), 18.sp, 600, modifier = Modifier.weight(1f))
            if (g.showTimer) {
                val pen = now() - g.penaltyAt < 700
                T(fmt(g.elapsed()), 18.sp, 600, if (pen) PenaltyRed else if (S.solved) GoldText else pal.ink,
                    modifier = Modifier.padding(end = 4.dp), tabular = true)
            }
            DayButton(g)
        }
    }
}

@Composable
private fun DayButton(g: Game) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val pal = LocalPal.current
    val onDaily = g.S.mode.isDaily
    val pp = g.parked["practice"]
    val label: String; val desc: String
    if (!onDaily) { label = "Daily"; desc = "Play today's daily puzzle" }
    else {
        val sz = pp?.s?.mode?.size ?: g.lastSize()
        label = if (pp != null) "$sz×$sz" else "Practice"
        desc = if (pp != null) "Back to your $sz×$sz puzzle" else "Start a practice puzzle"
    }
    val done = !onDaily && g.dailyTime(today()) != null
    Row(
        Modifier
            .padding(start = 8.dp)
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(99.dp))
            .border(1.dp, pal.line, RoundedCornerShape(99.dp))
            .clickable(role = Role.Button) { if (onDaily) g.goPractice() else g.goDaily() }
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(start = 10.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        LineIcon(if (onDaily) "return" else "cal", pal.ink, 18f, stroke = 1.8f)
        T(label, 14.sp, 600)
        if (done) T("✓", 14.sp, 600, GoldText)
    }
}

@Composable
private fun Stage(g: Game, modifier: Modifier) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val pal = LocalPal.current
    var frame by remember { mutableLongStateOf(0L) }
    val busy = remember { BooleanArray(2) }
    val version = g.version
    // Redraw every frame while something is moving, then stop.
    LaunchedEffect(version) {
        var k = 0
        while (true) { withFrameNanos { frame = it }; k++; if (k > 2 && !busy[0] && !busy[1]) break }
    }
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val bw = min(min(maxWidth, maxHeight), 720.dp)
        val p = g.S.p
        if (g.loading || p == null) Spinner()
        else Canvas(
            Modifier
                .size(bw)
                .clip(RoundedCornerShape(14.dp))
                .semantics { contentDescription = "Puzzle board" }
                .pointerInput(Unit) { boardInput(g) },
        ) {
            frame; g.version
            drawIntoCanvas { busy[0] = app.tessera.BoardPainter.draw(it.nativeCanvas, g, size.width, density, pal.dark) }
        }
        val sw = maxWidth; val sh = maxHeight
        if (g.cel != null) Canvas(Modifier.fillMaxSize()) {
            frame
            val d = density
            drawIntoCanvas {
                val c = it.nativeCanvas
                c.save(); c.scale(d, d)
                busy[1] = app.tessera.FxPainter.draw(c, g, sw.value, sh.value, (sw.value - bw.value) / 2, (sh.value - bw.value) / 2, bw.value)
                c.restore()
            }
        } else busy[1] = false
    }
}

/** Tap a cell to cycle it; drag to mark (or erase) a line of ×, one buzz per square. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.boardInput(g: Game) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val p = g.S.p ?: return@awaitEachGesture
        val n = p.n
        fun cell(x: Float, y: Float): Int? {
            val cx = floor(x / size.width * n).toInt(); val cy = floor(y / size.height * n).toInt()
            return if (cx in 0 until n && cy in 0 until n) cy * n + cx else null
        }
        val start = cell(down.position.x, down.position.y) ?: return@awaitEachGesture
        down.consume()
        var last = start; var drag = false
        try {
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) { if (!drag && g.S.p === p) g.tap(start); break }
                ch.consume()
                val c = cell(ch.position.x, ch.position.y) ?: continue
                if (c == last || g.S.p !== p) continue
                if (!drag) { drag = true; g.dragStart(start) }
                val y0 = last / n; val x0 = last % n; val y1 = c / n; val x1 = c % n
                val steps = max(abs(y1 - y0), abs(x1 - x0))
                for (k in 1..steps) {
                    val yy = (y0 + (y1 - y0) * k.toFloat() / steps).roundToInt(); val xx = (x0 + (x1 - x0) * k.toFloat() / steps).roundToInt()
                    g.dragOver(yy * n + xx)
                }
                last = c
            }
        } finally { g.dragEnd() }
    }
}

@Composable
private fun Footer(g: Game, short: Boolean) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val pal = LocalPal.current
    val S = g.S
    val mod = if (short) Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp) else Modifier.fillMaxWidth().height(150.dp).padding(top = 16.dp)
    Column(mod, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (short) 6.dp else 8.dp)) {
        val hs = (if (S.hints > 0) " · ${S.hints} hint${if (S.hints > 1) "s" else ""}" else "") +
            (if (S.misses > 0) " · ${S.misses} miss${if (S.misses > 1) "es" else ""} (+${S.misses * 10}s)" else "")
        if (S.solved) {
            T(S.cheer ?: "Solved!", 22.sp, 700, align = TextAlign.Center)
            T((if (S.newBest) "New best · " else "Solved in ") + fmt(S.acc) + hs, 15.sp, color = pal.muted, align = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Btn("Menu", { g.show("menu") })
                val pp = g.parked["practice"]
                val next = if (S.mode.isDaily) (if (pp != null) "Back to ${pp.s.mode.size}×${pp.s.mode.size}" else "Practice ${g.lastSize()}×${g.lastSize()}") else "Next puzzle"
                Btn(next, { g.next() }, solid = true)
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Btn("Undo", { g.doUndo() }, enabled = g.canUndo)
            Btn("Clear", { g.doClear() }, enabled = S.marks.any { it == 1 || it == 2 })
            Btn("Hint", { g.hint() }, enabled = S.p != null)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn("Menu", { g.show("menu") }, icon = { LineIcon("menu", pal.ink, 18f) })
            Row(
                Modifier.heightIn(min = 40.dp).clickable(role = Role.Switch) { g.setAutoX(!g.autoX) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Toggle(g.autoX, { g.setAutoX(it) }, "Auto ×"); Spacer(Modifier.width(10.dp)); T("Auto ×", 16.sp, 500)
            }
        }
        if (!short) T(g.message, 14.sp, color = pal.muted, align = TextAlign.Center, modifier = Modifier.heightIn(min = 21.dp))
    }
}

// ---------- the menu ----------

@Composable
private fun Menu(g: Game) {
    g.version // read so this redraws on every change (Game itself is not observable)
    val pal = LocalPal.current
    val d = today()
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(top = 28.dp, bottom = 40.dp)) {
            T("Tessera", 44.sp, 700, lineHeight = 46.sp)
            Gap(4.dp)
            T("One animal per row, column and color.", 16.sp, color = pal.muted)
            Gap(28.dp)

            val live = g.S.p != null && !g.S.solved
            val kept: GameState? = if (live) g.S else (g.parked["practice"] ?: g.parked["daily"])?.s
            if (kept != null) {
                val info = modeName(kept.mode) + if (g.showTimer) " · " + fmt(if (live) g.elapsed() else kept.acc) else ""
                Card({ g.resume() }) { CardRow("Continue puzzle", info, "Resume") }
                Gap(12.dp)
            }
            val t = g.dailyTime(d)
            Card({ g.goDaily() }) { CardRow("Daily puzzle", "${niceDate(d, true)} · $DAILY×$DAILY", if (t == null) "Play" else "✓ " + fmt(t)) }

            H3("Practice")
            AutoGrid(124.dp, 12.dp, SIZES.size) { i, m ->
                val s = SIZES[i]; val b = g.best(s)
                Card({ g.open(Mode(size = s)) }, m) {
                    Column { T("$s×$s", 22.sp, 600); T(if (b == null) LABEL[s]!! else "Best " + fmt(b), 14.sp, color = pal.muted) }
                }
            }

            H3("Settings")
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(pal.panel).padding(horizontal = 18.dp, vertical = 8.dp)) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    T("Piece", 16.sp, 400); Gap(10.dp)
                    AutoGrid(132.dp, 8.dp, Pieces.KINDS.size) { i, m ->
                        val (k, name) = Pieces.KINDS[i]
                        val sel = g.piece == k
                        Row(
                            m.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).background(pal.bg)
                                .border(if (sel) 2.dp else 1.dp, if (sel) pal.ink else pal.line, RoundedCornerShape(12.dp))
                                .clickable(role = Role.RadioButton) { g.setPiece(k) }
                                .padding(start = 6.dp, end = 14.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) { PieceIcon(k); Spacer(Modifier.width(8.dp)); T(name, 16.sp, 500) }
                    }
                }
                Divider()
                SettingRow("Auto ×", "Mark cells each piece rules out", g.autoX) { g.setAutoX(it) }
                Divider()
                SettingRow("Show timer", "Your time still shows when you finish", g.showTimer) { g.setTimer(it) }
                Divider()
                SettingRow("Only allow correct animals", "Wrong guesses get a red × and add 10 seconds, so you can't get stuck", g.strict) { g.setStrict(it) }
            }
            HowTo()
        }
    }
}

@Composable
private fun CardRow(title: String, sub: String, pill: String) {
    val pal = LocalPal.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { T(title, 17.sp, 600); T(sub, 14.sp, color = pal.muted) }
        Spacer(Modifier.width(12.dp))
        Pill(pill)
    }
}

@Composable
private fun H3(text: String) { Gap(30.dp); T(text, 17.sp, 600); Gap(12.dp) }

@Composable
private fun Divider() = Box(Modifier.fillMaxWidth().height(1.dp).background(LocalPal.current.line))

@Composable
private fun SettingRow(title: String, sub: String, on: Boolean, set: (Boolean) -> Unit) {
    val pal = LocalPal.current
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { set(!on) }.padding(vertical = 8.dp).heightIn(min = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) { T(title, 16.sp, 500); T(sub, 13.sp, color = pal.muted) }
        Spacer(Modifier.width(12.dp))
        Toggle(on, set, title)
    }
}

@Composable
private fun HowTo() {
    val pal = LocalPal.current
    var open by remember { mutableStateOf(false) }
    Gap(26.dp)
    Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        T(if (open) "▾" else "▸", 16.sp, 500, pal.muted); Spacer(Modifier.width(6.dp)); T("How to play", 16.sp, 500, pal.muted)
    }
    if (open) Column(Modifier.padding(start = 6.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            "Place exactly one animal in every row, every column and every colored region.",
            "Animals may not touch each other, not even diagonally.",
            "Tap a cell once to mark it ×, twice for an animal, three times to clear.",
            "Drag across cells to mark many × at once. Drag from a × to erase them.",
            "With “Only allow correct animals” on (the default), an animal tapped onto a wrong square is refused: the square gets a red × and 10 seconds are added to your time.",
            "Hint fixes a mistake if you have one, otherwise it places one correct animal. Solves with hints don't count toward best times.",
            "Every puzzle has exactly one solution, reachable by logic alone. If a color, row or column runs out of room, it gets hatched: one of your animals is in the wrong spot.",
            "Pick your animal and turn the timer or Auto × on or off under Settings.",
            "Unfinished puzzles are saved on this device, so you can close the app and pick up where you left off.",
        ).forEach { line ->
            Row { T("•", 16.sp, color = pal.muted); Spacer(Modifier.width(10.dp)); T(line, 16.sp, color = pal.muted, lineHeight = 23.sp) }
        }
    }
}
