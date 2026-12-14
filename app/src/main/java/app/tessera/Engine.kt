package app.tessera

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * The puzzle engine. It is a line-for-line port of the web version's engine, using the same
 * random number generator, so a seed gives the same board on the web and in the app
 * (the daily puzzle is the same everywhere).
 */
class Puzzle(val n: Int, val reg: IntArray, val sol: IntArray, var col: IntArray = IntArray(0))

/** mulberry32, matching the JavaScript version bit for bit. */
class Rng(seed: Int) {
    private var a = seed
    fun next(): Double {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
        return ((t xor (t ushr 14)).toLong() and 0xFFFFFFFFL).toDouble() / 4294967296.0
    }
}

private val DIRS = arrayOf(intArrayOf(1, 0), intArrayOf(-1, 0), intArrayOf(0, 1), intArrayOf(0, -1))

object Engine {
    val PAL = intArrayOf(
        0xC4372B, 0xDC6A1C, 0xD29E12, 0x6F9E24, 0x1F7F4A, 0x10857F,
        0x2A6FBA, 0x3F49AE, 0x7340B0, 0xA8357E, 0x7E5029, 0x566776,
    )

    private fun <T> shuffle(a: MutableList<T>, r: Rng): MutableList<T> {
        for (i in a.size - 1 downTo 1) {
            val j = (r.next() * (i + 1)).toInt()
            val t = a[i]; a[i] = a[j]; a[j] = t
        }
        return a
    }

    private fun placement(n: Int, r: Rng): IntArray {
        val s = IntArray(n); val used = BooleanArray(n)
        fun go(k: Int): Boolean {
            if (k == n) return true
            for (c in shuffle(MutableList(n) { it }, r)) {
                if (used[c] || (k > 0 && abs(c - s[k - 1]) < 2)) continue
                used[c] = true; s[k] = c
                if (go(k + 1)) return true
                used[c] = false
            }
            return false
        }
        go(0)
        return s
    }

    private fun grow(n: Int, sol: IntArray, r: Rng): IntArray {
        val reg = IntArray(n * n) { -1 }; val w = DoubleArray(n)
        for (i in 0 until n) { reg[i * n + sol[i]] = i; val v = r.next(); w[i] = .15 + v * v }
        val cand = IntArray(n * n * 8)
        for (left in n * n - n downTo 1) {
            var cl = 0; var tot = 0.0
            for (p in 0 until n * n) {
                if (reg[p] >= 0) continue
                val y = p / n; val x = p % n
                for (d in DIRS) {
                    val yy = y + d[0]; val xx = x + d[1]
                    if (yy < 0 || xx < 0 || yy >= n || xx >= n) continue
                    val g = reg[yy * n + xx]
                    if (g >= 0) { cand[cl++] = p; cand[cl++] = g; tot += w[g] }
                }
            }
            var v = r.next() * tot; var k = cl - 2
            var i = 0
            while (i < cl) { v -= w[cand[i + 1]]; if (v <= 0) { k = i; break }; i += 2 }
            reg[cand[k]] = cand[k + 1]
        }
        return reg
    }

    /** A second solution that differs from [sol], or null if [sol] is the only one. */
    fun altSolution(n: Int, reg: IntArray, sol: IntArray): IntArray? {
        var found: IntArray? = null
        val cu = BooleanArray(n); val ru = BooleanArray(n); val cur = IntArray(n)
        fun go(y: Int, prev: Int) {
            if (found != null) return
            if (y == n) { if ((0 until n).any { cur[it] != sol[it] }) found = cur.copyOf(); return }
            var x = 0
            while (x < n && found == null) {
                if (!cu[x]) {
                    val g = reg[y * n + x]
                    if (!ru[g] && !(y > 0 && abs(x - prev) < 2)) {
                        cu[x] = true; ru[g] = true; cur[y] = x
                        go(y + 1, x)
                        cu[x] = false; ru[g] = false
                    }
                }
                x++
            }
        }
        go(0, -9)
        return found
    }

    fun connectedWithout(n: Int, reg: IntArray, g: Int, skip: Int): Boolean {
        var total = 0; var first = -1
        for (p in 0 until n * n) if (reg[p] == g && p != skip) { total++; if (first < 0) first = p }
        if (total == 0) return false
        val seen = BooleanArray(n * n); val st = ArrayDeque<Int>()
        seen[first] = true; st.addLast(first); var count = 1
        while (st.isNotEmpty()) {
            val p = st.removeLast(); val y = p / n; val x = p % n
            for (d in DIRS) {
                val yy = y + d[0]; val xx = x + d[1]
                if (yy < 0 || xx < 0 || yy >= n || xx >= n) continue
                val q = yy * n + xx
                if (q != skip && reg[q] == g && !seen[q]) { seen[q] = true; count++; st.addLast(q) }
            }
        }
        return count == total
    }

    /**
     * Grow random regions, then nudge single cells until only the intended solution remains.
     * Boards with too many one-square regions are thrown away: at most 1 up to 7×7, 2 from 8×8.
     */
    fun generate(n: Int, seed: Int): Puzzle {
        val r = Rng(seed)
        while (true) {
            val sol = placement(n, r); val reg = grow(n, sol, r)
            val seeds = HashSet<Int>(); for (i in 0 until n) seeds.add(i * n + sol[i])
            for (it in 0 until n * n) {
                val alt = altSolution(n, reg, sol)
                if (alt == null) {
                    val size = IntArray(n); for (g in reg) size[g]++
                    if (size.count { it == 1 } <= (if (n <= 7) 1 else 2)) return Puzzle(n, reg, sol)
                    break
                }
                var done = false
                val cells = alt.mapIndexed { y, c -> y * n + c }.filter { it !in seeds }.toMutableList()
                for (p in shuffle(cells, r)) {
                    val g = reg[p]; val y = p / n; val x = p % n
                    for (d in shuffle(DIRS.toMutableList(), r)) {
                        val yy = y + d[0]; val xx = x + d[1]
                        if (yy < 0 || xx < 0 || yy >= n || xx >= n) continue
                        val h = reg[yy * n + xx]
                        if (h != g && connectedWithout(n, reg, g, p)) { reg[p] = h; done = true; break }
                    }
                    if (done) break
                }
                if (!done) break
            }
        }
    }

    /** Independent double-check: every region present and in one piece, the answer valid, and unique. */
    fun verify(p: Puzzle?): Boolean {
        if (p == null) return false
        val n = p.n; val reg = p.reg; val sol = p.sol
        if (reg.size != n * n || sol.size != n) return false
        for (g in 0 until n) if (g !in reg || !connectedWithout(n, reg, g, -1)) return false
        if (sol.toSet().size != n || sol.mapIndexed { r, c -> reg[r * n + c] }.toSet().size != n) return false
        for (r in 1 until n) if (abs(sol[r] - sol[r - 1]) < 2) return false
        return altSolution(n, reg, sol) == null
    }

    fun safeGenerate(n: Int, seed: Long): Puzzle? {
        for (k in 0 until 20) {
            val p = generate(n, (seed + k * 7907L).toInt())
            if (verify(p)) return p
        }
        return null
    }

    /** Generate, double-check and colour a puzzle (what the web version's requestPuzzle does). */
    fun make(n: Int, seed: Long): Puzzle {
        var p = safeGenerate(n, seed)
        if (!verify(p)) p = safeGenerate(n, seed + 1)
        val out = p!!
        out.col = assignColors(out)
        return out
    }

    /** Give touching regions colours that are far apart, so no two neighbours look alike. */
    fun assignColors(p: Puzzle): IntArray {
        val n = p.n; val adj = Array(n) { HashSet<Int>() }
        for (i in 0 until n * n) {
            val y = i / n; val x = i % n; val g = p.reg[i]
            if (x + 1 < n && p.reg[i + 1] != g) { adj[g].add(p.reg[i + 1]); adj[p.reg[i + 1]].add(g) }
            if (y + 1 < n && p.reg[i + n] != g) { adj[g].add(p.reg[i + n]); adj[p.reg[i + n]].add(g) }
        }
        val rgb = PAL.map { intArrayOf(it shr 16 and 255, it shr 8 and 255, it and 255) }
        fun dist(a: Int, b: Int): Double {
            val A = rgb[a]; val B = rgb[b]; val r = (A[0] + B[0]) / 2.0
            val d0 = (A[0] - B[0]).toDouble(); val d1 = (A[1] - B[1]).toDouble(); val d2 = (A[2] - B[2]).toDouble()
            return sqrt((2 + r / 256) * d0 * d0 + 4 * d1 * d1 + (2 + (255 - r) / 256) * d2 * d2)
        }
        val col = IntArray(n) { -1 }; val used = LinkedHashSet<Int>()
        val order = (0 until n).sortedWith(compareBy<Int>({ -adj[it].size }, { it }))
        for (g in order) {
            var best = -1; var bs = -1.0
            for (c in PAL.indices) {
                if (c in used) continue
                var m = 1e9; for (h in adj[g]) if (col[h] >= 0) m = min(m, dist(c, col[h]))
                var far = 1e9; for (u in used) far = min(far, dist(c, u))
                val score = min(m, 1e9) * 10 + min(far, 1e9) * .01
                if (score > bs) { bs = score; best = c }
            }
            col[g] = best; used.add(best)
        }
        return col
    }

    // ---------- rules ----------
    // Mark states: 0 empty, 1 ×, 2 animal, 3 red × (wrong guess).

    fun conflicts(p: Puzzle, m: IntArray): Set<Int> {
        val n = p.n; val gems = m.indices.filter { m[it] == 2 }; val bad = HashSet<Int>()
        for (i in gems.indices) for (j in i + 1 until gems.size) {
            val a = gems[i]; val b = gems[j]; val ay = a / n; val ax = a % n; val by = b / n; val bx = b % n
            if (ay == by || ax == bx || p.reg[a] == p.reg[b] || (abs(ay - by) <= 1 && abs(ax - bx) <= 1)) { bad.add(a); bad.add(b) }
        }
        return bad
    }

    fun ruledOut(p: Puzzle, m: IntArray): BooleanArray {
        val n = p.n; val out = BooleanArray(n * n)
        for (i in m.indices) {
            if (m[i] != 2) continue
            val y = i / n; val x = i % n
            for (j in 0 until n * n) {
                val yy = j / n; val xx = j % n
                if (j != i && (yy == y || xx == x || p.reg[j] == p.reg[i] || (abs(yy - y) <= 1 && abs(xx - x) <= 1))) out[j] = true
            }
        }
        return out
    }

    class Dead(val regs: Set<Int>, val rows: Set<Int>, val cols: Set<Int>) {
        val any get() = regs.isNotEmpty() || rows.isNotEmpty() || cols.isNotEmpty()
    }

    /** Regions, rows or columns that have no animal and no cell left where one could go. */
    fun deadAreas(p: Puzzle, m: IntArray): Dead {
        val n = p.n; val out = ruledOut(p, m)
        val hasR = BooleanArray(n); val hasY = BooleanArray(n); val hasX = BooleanArray(n)
        val openR = IntArray(n); val openY = IntArray(n); val openX = IntArray(n)
        for (i in m.indices) {
            val g = p.reg[i]; val y = i / n; val x = i % n
            if (m[i] == 2) { hasR[g] = true; hasY[y] = true; hasX[x] = true }
            else if (!out[i]) { openR[g]++; openY[y]++; openX[x]++ }
        }
        val regs = HashSet<Int>(); val rows = HashSet<Int>(); val cols = HashSet<Int>()
        for (k in 0 until n) {
            if (!hasR[k] && openR[k] == 0) regs.add(k)
            if (!hasY[k] && openY[k] == 0) rows.add(k)
            if (!hasX[k] && openX[k] == 0) cols.add(k)
        }
        return Dead(regs, rows, cols)
    }
}
