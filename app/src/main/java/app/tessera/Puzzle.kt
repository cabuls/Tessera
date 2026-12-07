package app.tessera

import kotlin.math.abs
import kotlin.random.Random

/**
 * An n×n board split into n colored regions.
 * Goal: place n gems so every row, column and region holds exactly one,
 * and no two gems touch — not even diagonally.
 */
class Puzzle(val n: Int, val regions: IntArray, val solution: IntArray) {
    fun region(r: Int, c: Int) = regions[r * n + c]
}

object Generator {

    fun generate(n: Int, random: Random): Puzzle {
        while (true) {
            val solution = randomPlacement(n, random)
            val regions = growRegions(n, solution, random)
            if (Solver.countSolutions(n, regions, limit = 2) == 1) {
                return Puzzle(n, regions, solution)
            }
        }
    }

    /** One gem per row and column, no two in neighbouring rows within one column of each other. */
    private fun randomPlacement(n: Int, random: Random): IntArray {
        val sol = IntArray(n)
        val used = BooleanArray(n)
        fun place(r: Int): Boolean {
            if (r == n) return true
            for (c in (0 until n).shuffled(random)) {
                if (used[c] || (r > 0 && abs(c - sol[r - 1]) < 2)) continue
                used[c] = true; sol[r] = c
                if (place(r + 1)) return true
                used[c] = false
            }
            return false
        }
        place(0)
        return sol
    }

    /** Grow one region from each gem by weighted random flood-fill; uneven weights give varied shapes. */
    private fun growRegions(n: Int, solution: IntArray, random: Random): IntArray {
        val reg = IntArray(n * n) { -1 }
        val weight = DoubleArray(n) { 0.15 + random.nextDouble().let { it * it } }
        for (r in 0 until n) reg[r * n + solution[r]] = r

        val cells = IntArray(n * n * 4)
        val owners = IntArray(n * n * 4)
        repeat(n * n - n) {
            var count = 0
            var total = 0.0
            for (p in 0 until n * n) {
                if (reg[p] >= 0) continue
                val r = p / n
                val c = p % n
                for ((dr, dc) in DIRS) {
                    val rr = r + dr
                    val cc = c + dc
                    if (rr !in 0 until n || cc !in 0 until n) continue
                    val g = reg[rr * n + cc]
                    if (g >= 0) {
                        cells[count] = p; owners[count] = g; count++
                        total += weight[g]
                    }
                }
            }
            var x = random.nextDouble() * total
            var pick = count - 1
            for (i in 0 until count) {
                x -= weight[owners[i]]
                if (x <= 0) { pick = i; break }
            }
            reg[cells[pick]] = owners[pick]
        }
        return reg
    }

    private val DIRS = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
}

object Solver {
    fun countSolutions(n: Int, regions: IntArray, limit: Int): Int {
        var count = 0
        val colUsed = BooleanArray(n)
        val regUsed = BooleanArray(n)
        fun go(r: Int, prev: Int) {
            if (r == n) { count++; return }
            for (c in 0 until n) {
                if (colUsed[c]) continue
                val g = regions[r * n + c]
                if (regUsed[g] || (r > 0 && abs(c - prev) < 2)) continue
                colUsed[c] = true; regUsed[g] = true
                go(r + 1, c)
                colUsed[c] = false; regUsed[g] = false
                if (count >= limit) return
            }
        }
        go(0, -10)
        return count
    }
}

enum class Mark { EMPTY, CROSS, GEM }

object Rules {
    /** Cells whose gem breaks a rule. */
    fun conflicts(p: Puzzle, marks: Array<Mark>): Set<Int> {
        val n = p.n
        val gems = marks.indices.filter { marks[it] == Mark.GEM }
        val bad = HashSet<Int>()
        for (i in gems.indices) for (j in i + 1 until gems.size) {
            val a = gems[i]
            val b = gems[j]
            val ar = a / n; val ac = a % n
            val br = b / n; val bc = b % n
            val clash = ar == br || ac == bc ||
                p.regions[a] == p.regions[b] ||
                (abs(ar - br) <= 1 && abs(ac - bc) <= 1)
            if (clash) { bad += a; bad += b }
        }
        return bad
    }

    fun isSolved(p: Puzzle, marks: Array<Mark>): Boolean =
        marks.count { it == Mark.GEM } == p.n && conflicts(p, marks).isEmpty()
}
