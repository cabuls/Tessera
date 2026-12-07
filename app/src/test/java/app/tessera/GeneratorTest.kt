package app.tessera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GeneratorTest {
    @Test
    fun everyPuzzleHasExactlyOneSolution() {
        for (n in 6..10) repeat(5) { seed ->
            val p = Generator.generate(n, Random(seed * 31 + n))
            assertEquals(1, Solver.countSolutions(n, p.regions, 2))
            assertEquals(n, p.regions.toSet().size)
            val marks = Array(n * n) { Mark.EMPTY }
            p.solution.forEachIndexed { r, c -> marks[r * n + c] = Mark.GEM }
            assertTrue(Rules.isSolved(p, marks))
        }
    }

    @Test
    fun dailyIsDeterministic() {
        val a = Generator.generate(8, Random(42))
        val b = Generator.generate(8, Random(42))
        assertTrue(a.regions.contentEquals(b.regions))
    }
}
