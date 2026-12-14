package app.tessera

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineTest {
    /** Boards made by the web version's engine; the app must make exactly the same ones. */
    @Test fun matchesWebVersion() {
        val lines = javaClass.getResource("/web_reference.txt")!!.readText().trim().lines()
        for (line in lines) {
            val (seed, n, reg, sol, col) = line.split("|")
            fun ints(s: String) = s.split(",").map { it.toInt() }.toIntArray()
            val p = Engine.make(n.toInt(), seed.toLong())
            assertArrayEquals("regions for seed $seed", ints(reg), p.reg)
            assertArrayEquals("solution for seed $seed", ints(sol), p.sol)
            assertArrayEquals("colours for seed $seed", ints(col), p.col)
        }
    }

    @Test fun puzzlesAreValidAndUnique() {
        for (n in 6..11) for (s in 1..15) {
            val p = Engine.make(n, s * 104729L)
            assertTrue(Engine.verify(p))
            val size = IntArray(n); for (g in p.reg) size[g]++
            assertTrue(size.count { it == 1 } <= if (n <= 7) 1 else 2)
        }
    }
}
