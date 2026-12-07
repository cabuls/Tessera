package app.tessera.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tessera.DAILY_SIZE
import app.tessera.GameViewModel
import app.tessera.Mode
import app.tessera.PRACTICE_SIZES
import app.tessera.formatTime
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun App(vm: GameViewModel) {
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        AnimatedContent(vm.inGame, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "nav") { inGame ->
            if (inGame) GameScreen(vm) else HomeScreen(vm)
        }
    }
}

// ---------------- Home ----------------

@Composable
private fun HomeScreen(vm: GameViewModel) {
    @Suppress("UNUSED_VARIABLE") val v = vm.recordsVersion // re-read records after a win
    val today = remember { LocalDate.now() }
    val dailyTime = vm.records.daily(today)
    var showRules by rememberSaveable { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth()) {
            Text("Tessera", style = MaterialTheme.typography.displaySmall)
            Text("One gem per row, column and color.", color = muted)

            Spacer(Modifier.height(32.dp))

            // Daily
            Card(onClick = { vm.open(Mode.Daily(today)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Daily puzzle", style = MaterialTheme.typography.titleMedium)
                        Text(
                            today.format(DateTimeFormatter.ofPattern("EEEE, MMM d")) + " · ${DAILY_SIZE}×$DAILY_SIZE",
                            color = muted, style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    if (dailyTime != null) Pill("✓ ${formatTime(dailyTime)}")
                    else Pill("Play")
                }
            }

            Spacer(Modifier.height(28.dp))
            Text("Practice", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))

            PRACTICE_SIZES.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { s ->
                        val best = vm.records.best(s)
                        Card(onClick = { vm.open(Mode.Practice(s)) }, modifier = Modifier.weight(1f)) {
                            Text("$s×$s", style = MaterialTheme.typography.titleLarge)
                            Text(
                                best?.let { "Best ${formatTime(it)}" } ?: when (s) {
                                    6 -> "Easy"; 7 -> "Medium"; 8 -> "Hard"; 9 -> "Expert"; else -> "Master"
                                },
                                color = muted, style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
                Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(16.dp))
            Text(
                if (showRules) "Hide rules" else "How to play",
                color = muted,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showRules = !showRules }.padding(vertical = 8.dp),
            )
            AnimatedVisibility(showRules) {
                Text(
                    "• Place exactly one gem in every row, every column and every colored region.\n" +
                        "• Gems may not touch each other, not even diagonally.\n" +
                        "• Tap a cell once to mark it ×, twice for a gem, three times to clear.\n" +
                        "• Drag across cells to mark many × at once.\n" +
                        "• Every puzzle has exactly one solution and can be solved by logic alone.",
                    color = muted,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun Card(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(18.dp)
    ) { content() }
}

@Composable
private fun Pill(text: String) {
    Text(
        text,
        color = MaterialTheme.colorScheme.onPrimary,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}

// ---------------- Game ----------------

@Composable
private fun GameScreen(vm: GameViewModel) {
    BackHandler { vm.close() }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val title = when (val m = vm.mode) {
        is Mode.Daily -> "Daily · " + m.date.format(DateTimeFormatter.ofPattern("MMM d"))
        is Mode.Practice -> "${m.size}×${m.size}"
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // Top bar
        Row(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BackButton { vm.close() }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 4.dp))
            Text(formatTime(vm.elapsedMs), style = Mono, color = if (vm.solved) Gold else MaterialTheme.colorScheme.onBackground)
        }

        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight - 150.dp, 560.dp).coerceAtLeast(200.dp)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val p = vm.puzzle
                Box(Modifier.size(side), contentAlignment = Alignment.Center) {
                    if (p == null) CircularProgressIndicator(strokeWidth = 2.dp, color = muted)
                    else Board(
                        puzzle = p,
                        marks = vm.marks,
                        conflicts = vm.conflicts,
                        solved = vm.solved,
                        onTap = vm::tap,
                        onDragStart = vm::dragStart,
                        onDragOver = vm::dragOver,
                        onDragEnd = vm::dragEnd,
                        modifier = Modifier.size(side),
                    )
                }
                Spacer(Modifier.height(24.dp))
                Box(Modifier.width(side).height(110.dp), contentAlignment = Alignment.TopCenter) {
                    AnimatedContent(
                        vm.solved,
                        transitionSpec = { (fadeIn() + slideInVertically { it / 3 }) togetherWith fadeOut() },
                        label = "controls",
                    ) { solved ->
                        if (solved) WinPanel(vm) else Controls(vm)
                    }
                }
            }
        }
    }
}

@Composable
private fun Controls(vm: GameViewModel) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuietButton("Undo", enabled = vm.canUndo, onClick = vm::undo)
            QuietButton("Clear", enabled = vm.marks.any { it != app.tessera.Mark.EMPTY }, onClick = vm::clear)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            "Tap: × → gem → clear  ·  Drag: mark ×",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun WinPanel(vm: GameViewModel) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            if (vm.newBest) "Solved · new best ${formatTime(vm.elapsedMs)}" else "Solved in ${formatTime(vm.elapsedMs)}",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            QuietButton("Home", onClick = vm::close)
            Button(
                onClick = vm::next,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Text(if (vm.mode is Mode.Daily) "Practice ${DAILY_SIZE}×$DAILY_SIZE" else "Next puzzle", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun QuietButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onBackground),
        modifier = Modifier.widthIn(min = 104.dp),
    ) { Text(label) }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    val color = MaterialTheme.colorScheme.onBackground
    Box(
        Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(18.dp)) {
            val w = 2.dp.toPx()
            val y = size.height / 2
            drawLine(color, Offset(size.width * 0.9f, y), Offset(size.width * 0.1f, y), w, StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.1f, y), Offset(size.width * 0.45f, size.height * 0.15f), w, StrokeCap.Round)
            drawLine(color, Offset(size.width * 0.1f, y), Offset(size.width * 0.45f, size.height * 0.85f), w, StrokeCap.Round)
        }
    }
}
