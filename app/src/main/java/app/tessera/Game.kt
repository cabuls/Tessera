package app.tessera

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

const val DAILY = 8
val SIZES = listOf(6, 7, 8, 9, 10, 11, 12)
val LABEL = mapOf(6 to "Easy", 7 to "Medium", 8 to "Hard", 9 to "Expert", 10 to "Master", 11 to "Grandmaster", 12 to "Legend")
private val CHEERS = listOf("Brilliant!", "Nailed it!", "Flawless!", "Puzzle master!", "Beautifully done!", "Sharp thinking!",
    "That’s how it’s done!", "Superb!", "Genius at work!", "Wonderful!")
private val PUNS = mapOf(
    "cow" to listOf("Udderly brilliant!", "Moo-velous!"), "chip" to listOf("Nuts about it!", "Chip-tastic!"),
    "bat" to listOf("Fang-tastic!", "Bat-tastic!"), "panda" to listOf("Pand-tastic!", "Bam-boo-yah!"),
    "frog" to listOf("Toad-ally awesome!", "Ribbit-ing work!"), "beaver" to listOf("Gnaw-some!", "Dam fine work!"),
)
val ALL_FX = listOf("hop", "spin", "dance", "ripple", "rainbow", "confetti", "fireworks", "hearts", "balloons", "stars")

/** A puzzle is either the daily (with its date) or a practice board of a given size. */
data class Mode(val daily: String? = null, val size: Int = 0) {
    val isDaily get() = daily != null
    val slot get() = if (isDaily) "daily" else "practice"
    val n get() = if (isDaily) DAILY else size
}

class GameState(
    var mode: Mode,
    var p: Puzzle? = null,
    var marks: IntArray = IntArray(0),
    var solved: Boolean = false,
    var newBest: Boolean = false,
    var acc: Long = 0,
    var hints: Int = 0,
    var misses: Int = 0,
    var cheer: String? = null,
) {
    fun copy() = GameState(mode, p, marks.copyOf(), solved, newBest, acc, hints, misses, cheer)
}

class Kept(val s: GameState, val undo: MutableList<IntArray>)
class Flash(val i: Int, val t: Long, val bad: Boolean)
class Celebration(val type: String, val t0: Long, val dur: Long) { var particles: List<Particle>? = null }

fun now() = SystemClock.uptimeMillis()
fun today(): String = LocalDate.now().toString()
fun fmt(ms: Long): String {
    val s = ms / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

class Game(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("tessera", Context.MODE_PRIVATE)
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= 31)
        (app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    else @Suppress("DEPRECATION") (app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)

    /** Bumped on every change, so the screens redraw. */
    var version by mutableIntStateOf(0); private set
    fun kick() { version++ }

    var S = GameState(Mode(daily = today())); private set
    var view = "game"; private set
    var loading = false; private set
    var piece = prefs.getString("piece", "cow")!!.let { k -> if (Pieces.KINDS.any { it.first == k }) k else "cow" }; private set
    var autoX = prefs.getBoolean("autox", false); private set
    var showTimer = prefs.getBoolean("timer", true); private set
    var strict = prefs.getBoolean("strict", true); private set
    var message = ""; private set
    var penaltyAt = -100_000L; private set

    private var undo = mutableListOf<IntArray>()
    val canUndo get() = undo.isNotEmpty()
    private var since = 0L
    private var running = false
    private var visible = true
    val born = HashMap<Int, Long>()
    var winAt = 0L; private set
    var flash: Flash? = null
    var cel: Celebration? = null
    private var lastFx = ""
    private var gen = 0
    private var wasDead = false
    private var msgJob: Job? = null
    var parked = HashMap<String, Kept>(); private set

    fun elapsed() = S.acc + if (running) now() - since else 0

    init { boot() }

    // ---------- settings ----------
    fun setAutoX(on: Boolean) { autoX = on; prefs.edit { putBoolean("autox", on) }; kick() }
    fun setStrict(on: Boolean) { strict = on; prefs.edit { putBoolean("strict", on) }; kick() }
    fun setTimer(on: Boolean) { showTimer = on; prefs.edit { putBoolean("timer", on) }; kick() }
    fun setPiece(k: String) { piece = k; prefs.edit { putString("piece", k) }; kick() }

    fun best(size: Int): Long? = prefs.getLong("best.$size", -1).takeIf { it >= 0 }
    fun dailyTime(day: String): Long? = prefs.getLong("daily.$day", -1).takeIf { it >= 0 }
    fun lastSize(): Int = prefs.getInt("lastSize", 8).let { if (it in SIZES) it else 8 }

    // ---------- views and slots ----------
    fun show(v: String) {
        view = v
        if (v == "menu") pause() else start()
        kick()
    }

    /** Put the current unfinished puzzle aside so it can be picked up again later. */
    private fun park() {
        if (S.p == null || S.solved) return
        pause(); parked[S.mode.slot] = Kept(S.copy(), undo.toMutableList()); saveGame()
    }

    private fun unpark(key: String): Boolean {
        val g = parked.remove(key) ?: return false
        resumeGame(g.s, g.undo); saveGame(); return true
    }

    private fun resetTransient() {
        born.clear(); winAt = 0; flash = null; cel = null; wasDead = false; msgJob?.cancel(); message = ""
    }

    private fun resumeGame(st: GameState, un: MutableList<IntArray>) {
        gen++; running = false
        S = st.copy().also { it.solved = false }
        undo = un
        resetTransient()
        S.marks.forEachIndexed { i, v -> if (v == 2) born[i] = -1_000_000_000L }
        loading = false
        show("game")
    }

    fun goDaily() {
        val d = today()
        if (S.mode.daily == d && S.p != null && !S.solved) { show("game"); return }
        if (S.p != null && !S.solved) park()
        val pd = parked["daily"]
        if (!(pd != null && pd.s.mode.daily == d && unpark("daily"))) open(Mode(daily = d))
    }

    fun goPractice() {
        if (!S.mode.isDaily && S.p != null && !S.solved) { show("game"); return }
        if (S.p != null && !S.solved) park()
        if (!unpark("practice")) open(Mode(size = lastSize()))
    }

    fun resume() {
        if (S.p != null && !S.solved) show("game") else unpark(if (parked.containsKey("practice")) "practice" else "daily")
    }

    fun next() { if (S.mode.isDaily) goPractice() else open(Mode(size = S.mode.size)) }

    fun open(mode: Mode) {
        if (S.p != null && !S.solved && S.mode.slot != mode.slot) park()
        parked.remove(mode.slot)
        if (!mode.isDaily) prefs.edit { putInt("lastSize", mode.size) }
        running = false
        S = GameState(mode)
        undo = mutableListOf()
        resetTransient()
        val n = mode.n
        val seed = if (mode.isDaily) mode.daily!!.replace("-", "").toLong() * 7919 else Random.nextInt(0, Int.MAX_VALUE).toLong()
        val my = ++gen
        loading = true
        show("game")
        viewModelScope.launch {
            val p = withContext(Dispatchers.Default) { Engine.make(n, seed) }
            if (my != gen) return@launch
            S.p = p; S.marks = IntArray(n * n); loading = false
            start(); kick(); saveGame()
        }
    }

    private fun start() {
        if (!running && !S.solved && S.p != null && view == "game" && visible) { running = true; since = now() }
    }

    private fun pause() { if (running) { S.acc += now() - since; running = false } }

    /** The app went to the background or came back. */
    fun setVisible(v: Boolean) {
        visible = v
        if (v) start() else { pause(); saveGame() }
    }

    // ---------- moves ----------
    private fun setMarks(m: IntArray) {
        S.marks = m; checkDead()
        val t = now()
        m.forEachIndexed { i, v -> if (v == 2) { if (!born.containsKey(i)) born[i] = t } else born.remove(i) }
        val p = S.p!!
        if (m.count { it == 2 } == p.n && Engine.conflicts(p, m).isEmpty()) win()
        kick(); saveGame()
    }

    private fun push() { undo.add(S.marks.copyOf()); if (undo.size > 500) undo.removeAt(0) }

    fun tap(i: Int) {
        val p = S.p ?: return
        if (S.solved || S.marks[i] == 3) return
        push()
        val m = S.marks.copyOf(); val n = p.n
        m[i] = (m[i] + 1) % 3
        if (m[i] == 2 && strict && p.sol[i / n] != i % n) {
            m[i] = 3; S.acc += 10_000; S.misses++; flash = Flash(i, now(), true); penaltyAt = now()
            vibrate(longArrayOf(0, 30, 40, 30))
            setMarks(m); say("Wrong spot: +10 seconds."); return
        }
        buzz(); setMarks(m)
    }

    private var paint = -1
    fun dragStart(i: Int) {
        if (S.solved || S.p == null) return
        push(); paint = if (S.marks[i] == 1) 0 else 1; dragOver(i)
    }

    fun dragOver(i: Int) {
        if (paint < 0 || S.p == null) return
        val v = S.marks[i]
        if (v == 2 || v == 3 || v == paint) return
        val m = S.marks.copyOf(); m[i] = paint; buzz(); setMarks(m)
    }

    fun dragEnd() { paint = -1 }

    fun doUndo() {
        if (S.solved || undo.isEmpty() || S.p == null) return
        val prev = undo.removeAt(undo.size - 1); val cur = S.marks
        setMarks(IntArray(prev.size) { if (cur[it] == 3) 3 else prev[it] })
    }

    fun doClear() {
        if (S.solved || S.p == null || S.marks.all { it == 0 || it == 3 }) return
        push(); setMarks(IntArray(S.marks.size) { if (S.marks[it] == 3) 3 else 0 })
    }

    fun hint() {
        val p = S.p ?: return
        if (S.solved) return
        val n = p.n; val sol = p.sol; val m = S.marks.copyOf()
        fun isSol(i: Int) = sol[i / n] == i % n
        push(); S.hints++
        val wrong = m.indices.firstOrNull { m[it] == 2 && !isSol(it) }
        if (wrong != null) { m[wrong] = 0; flash = Flash(wrong, now(), true); setMarks(m); say("That animal was in the wrong spot."); return }
        val badX = m.indices.firstOrNull { m[it] == 1 && isSol(it) }
        if (badX != null) { m[badX] = 0; flash = Flash(badX, now(), true); setMarks(m); say("That × was covering the right cell."); return }
        val out = Engine.ruledOut(p, m); val open = IntArray(n); val has = BooleanArray(n)
        m.forEachIndexed { i, v -> if (v == 2) has[p.reg[i]] = true else if (v == 0 && !out[i]) open[p.reg[i]]++ }
        var g = -1
        for (k in 0 until n) if (!has[k] && (g < 0 || open[k] < open[g])) g = k
        if (g < 0) return
        val y = (0 until n).first { p.reg[it * n + sol[it]] == g }; val target = y * n + sol[y]
        m[target] = 2; flash = Flash(target, now(), false); setMarks(m); say("Placed one in the tightest region.")
    }

    private fun win() {
        pause(); S.solved = true; winAt = now(); val ms = S.acc; S.cheer = pickCheer()
        if (S.mode.isDaily) { if (dailyTime(S.mode.daily!!) == null) prefs.edit { putLong("daily.${S.mode.daily}", ms) } }
        else if (S.hints == 0) {
            val old = best(S.mode.size)
            if (old == null || ms < old) { prefs.edit { putLong("best.${S.mode.size}", ms) }; S.newBest = true }
        }
        celebrate()
    }

    private fun pickCheer(): String {
        val pun = PUNS[piece]
        return if (pun != null && Random.nextDouble() < .35) pun.random() else CHEERS.random()
    }

    private fun checkDead() {
        val p = S.p ?: return
        val d = Engine.deadAreas(p, S.marks)
        if (d.any && !wasDead) say(if (d.regs.isNotEmpty()) "A color has no room left, so an animal is in the wrong spot. Try Hint."
            else "A row or column has no room left, so an animal is in the wrong spot.")
        wasDead = d.any
    }

    private fun say(text: String) {
        message = text; kick(); msgJob?.cancel()
        msgJob = viewModelScope.launch { delay(3500); message = ""; kick() }
    }

    private fun celebrate() {
        val scale = Settings.Global.getFloat(getApplication<Application>().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) return
        var k: String
        do k = ALL_FX.random() while (k == lastFx)
        lastFx = k
        cel = Celebration(k, now(), if (k == "balloons") 6400 else 5400)
    }

    // ---------- haptics ----------
    private fun buzz() = vibrate(longArrayOf(0, 10))
    private fun vibrate(pattern: LongArray) {
        val v = vibrator ?: return
        try {
            if (!v.hasVibrator()) return
            if (pattern.size == 2) v.vibrate(VibrationEffect.createOneShot(pattern[1], VibrationEffect.DEFAULT_AMPLITUDE))
            else v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {}
    }

    // ---------- saved games (kept on this device) ----------
    private fun puzzleJson(p: Puzzle) = JSONObject().put("n", p.n).put("reg", JSONArray(p.reg.toList()))
        .put("sol", JSONArray(p.sol.toList())).put("col", JSONArray(p.col.toList()))

    private fun stateJson(st: GameState, acc: Long) = JSONObject().apply {
        put("mode", JSONObject().apply { if (st.mode.isDaily) put("daily", st.mode.daily) else put("size", st.mode.size) })
        put("p", puzzleJson(st.p!!)); put("marks", JSONArray(st.marks.toList()))
        put("acc", acc); put("hints", st.hints); put("misses", st.misses)
    }

    private fun undoJson(u: List<IntArray>) = JSONArray(u.takeLast(100).map { JSONArray(it.toList()) })

    fun saveGame() {
        try {
            val o = JSONObject().put("v", 1)
            val p = S.p
            if (p != null && !S.solved && parked.values.none { it.s.p === p })
                o.put("active", JSONObject().put("S", stateJson(S, elapsed())).put("undo", undoJson(undo)))
            val pk = JSONObject()
            for ((k, g) in parked) pk.put(k, JSONObject().put("S", stateJson(g.s, g.s.acc)).put("undo", undoJson(g.undo)))
            o.put("parked", pk)
            prefs.edit { putString("saved", o.toString()) }
        } catch (_: Exception) {}
    }

    private fun ints(a: JSONArray) = IntArray(a.length()) { a.getInt(it) }

    private fun readKept(o: JSONObject?): Kept? = try {
        val s = o!!.getJSONObject("S"); val m = s.getJSONObject("mode"); val pj = s.getJSONObject("p")
        val mode = if (m.has("daily")) Mode(daily = m.getString("daily")) else Mode(size = m.getInt("size"))
        val n = pj.getInt("n")
        val p = Puzzle(n, ints(pj.getJSONArray("reg")), ints(pj.getJSONArray("sol")),
            if (pj.has("col")) ints(pj.getJSONArray("col")) else IntArray(0))
        if (p.col.size != n) p.col = Engine.assignColors(p)
        val marks = ints(s.getJSONArray("marks"))
        require(marks.size == n * n && p.reg.size == n * n && p.sol.size == n)
        val ua = o.optJSONArray("undo") ?: JSONArray()
        val un = MutableList(ua.length()) { ints(ua.getJSONArray(it)) }.filter { it.size == n * n }.toMutableList()
        Kept(GameState(mode, p, marks, acc = s.optLong("acc"), hints = s.optInt("hints"), misses = s.optInt("misses")), un)
    } catch (_: Exception) { null }

    private fun boot() {
        try {
            val sv = prefs.getString("saved", null)?.let { JSONObject(it) }
            if (sv != null && sv.optInt("v") == 1) {
                val pk = sv.optJSONObject("parked")
                for (k in listOf("practice", "daily")) readKept(pk?.optJSONObject(k))?.let { parked[k] = it }
                val active = readKept(sv.optJSONObject("active"))
                if (active != null) { resumeGame(active.s, active.undo); return }
                if (unpark("practice")) return
            }
        } catch (_: Exception) {}
        open(Mode(size = lastSize()))
    }
}
