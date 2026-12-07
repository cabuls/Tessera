package app.tessera

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

sealed interface Mode {
    data class Daily(val date: LocalDate) : Mode
    data class Practice(val size: Int) : Mode
}

const val DAILY_SIZE = 8
val PRACTICE_SIZES = 6..10

class Records(context: Context) {
    private val prefs = context.getSharedPreferences("records", Context.MODE_PRIVATE)

    fun best(size: Int): Long? = prefs.getLong("best_$size", -1).takeIf { it >= 0 }
    fun daily(date: LocalDate): Long? = prefs.getLong("daily_$date", -1).takeIf { it >= 0 }

    /** Returns true if this is a new best. */
    fun record(mode: Mode, ms: Long): Boolean = when (mode) {
        is Mode.Daily -> {
            if (daily(mode.date) == null) prefs.edit().putLong("daily_${mode.date}", ms).apply()
            false
        }
        is Mode.Practice -> {
            val old = best(mode.size)
            if (old == null || ms < old) {
                prefs.edit().putLong("best_${mode.size}", ms).apply(); true
            } else false
        }
    }
}

class GameViewModel(app: Application) : AndroidViewModel(app) {
    val records = Records(app)

    var inGame by mutableStateOf(false); private set
    var mode: Mode by mutableStateOf(Mode.Practice(7)); private set
    var puzzle: Puzzle? by mutableStateOf(null); private set
    var marks: List<Mark> by mutableStateOf(emptyList()); private set
    var conflicts: Set<Int> by mutableStateOf(emptySet()); private set
    var solved by mutableStateOf(false); private set
    var newBest by mutableStateOf(false); private set
    var elapsedMs by mutableLongStateOf(0L); private set
    /** Bumped to let the UI restart its "records" read after a win. */
    var recordsVersion by mutableStateOf(0); private set

    private val undo = ArrayDeque<List<Mark>>()
    var canUndo by mutableStateOf(false); private set

    private var accumulated = 0L
    private var resumedAt = 0L
    private var running = false
    private var foreground = true
    private var ticker: Job? = null
    private var loadJob: Job? = null

    fun open(newMode: Mode) {
        mode = newMode
        inGame = true
        puzzle = null
        solved = false
        newBest = false
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val seed = when (newMode) {
                is Mode.Daily -> newMode.date.let { it.year * 10_000 + it.monthValue * 100 + it.dayOfMonth }.toLong() * 7919
                is Mode.Practice -> System.nanoTime()
            }
            val size = when (newMode) {
                is Mode.Daily -> DAILY_SIZE
                is Mode.Practice -> newMode.size
            }
            val p = withContext(Dispatchers.Default) { Generator.generate(size, Random(seed)) }
            puzzle = p
            applyMarks(List(size * size) { Mark.EMPTY })
            undo.clear(); canUndo = false
            accumulated = 0; elapsedMs = 0
            startClock()
        }
    }

    fun close() {
        stopClock()
        loadJob?.cancel()
        inGame = false
    }

    fun next() = open(
        when (val m = mode) {
            is Mode.Daily -> Mode.Practice(DAILY_SIZE)
            is Mode.Practice -> m
        }
    )

    // ---- input ----

    fun tap(cell: Int) {
        if (solved || puzzle == null) return
        pushUndo()
        val next = when (marks[cell]) {
            Mark.EMPTY -> Mark.CROSS
            Mark.CROSS -> Mark.GEM
            Mark.GEM -> Mark.EMPTY
        }
        applyMarks(marks.toMutableList().also { it[cell] = next })
    }

    private var dragPaint: Mark? = null

    fun dragStart(cell: Int) {
        if (solved || puzzle == null) return
        pushUndo()
        // Dragging from a crossed cell erases crosses; otherwise it lays them down.
        dragPaint = if (marks[cell] == Mark.CROSS) Mark.EMPTY else Mark.CROSS
        dragOver(cell)
    }

    fun dragOver(cell: Int) {
        val paint = dragPaint ?: return
        if (marks[cell] == Mark.GEM || marks[cell] == paint) return
        applyMarks(marks.toMutableList().also { it[cell] = paint })
    }

    fun dragEnd() { dragPaint = null }

    fun undo() {
        if (solved) return
        val prev = undo.removeLastOrNull() ?: return
        canUndo = undo.isNotEmpty()
        applyMarks(prev)
    }

    fun clear() {
        if (solved || marks.all { it == Mark.EMPTY }) return
        pushUndo()
        applyMarks(List(marks.size) { Mark.EMPTY })
    }

    private fun pushUndo() {
        undo.addLast(marks)
        if (undo.size > 500) undo.removeFirst()
        canUndo = true
    }

    private fun applyMarks(m: List<Mark>) {
        val p = puzzle ?: return
        marks = m
        val arr = m.toTypedArray()
        conflicts = Rules.conflicts(p, arr)
        if (Rules.isSolved(p, arr)) win()
    }

    private fun win() {
        stopClock()
        solved = true
        newBest = records.record(mode, elapsedMs)
        recordsVersion++
    }

    // ---- clock ----

    fun setForeground(fg: Boolean) {
        foreground = fg
        if (fg) { if (running) resumeTicker() } else pauseTicker()
    }

    private fun startClock() {
        running = true
        if (foreground) resumeTicker()
    }

    private fun stopClock() {
        pauseTicker()
        running = false
    }

    private fun resumeTicker() {
        if (ticker?.isActive == true) return
        resumedAt = SystemClock.elapsedRealtime()
        ticker = viewModelScope.launch {
            while (isActive) {
                elapsedMs = accumulated + SystemClock.elapsedRealtime() - resumedAt
                delay(200)
            }
        }
    }

    private fun pauseTicker() {
        if (ticker?.isActive != true) return
        ticker?.cancel()
        accumulated += SystemClock.elapsedRealtime() - resumedAt
        elapsedMs = accumulated
    }
}

fun formatTime(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60)
    else "%d:%02d".format(s / 60, s % 60)
}
