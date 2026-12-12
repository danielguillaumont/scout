package io.github.danielguillaumont.scout.walk

import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.engine.Verdict
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkTest {
    private val content: WalkContent by lazy {
        val f = listOf(File("../content/walk/scenarios.json"), File("content/walk/scenarios.json")).first { it.exists() }
        WalkContent.parse(f.readText())
    }

    @Test
    fun `at least 55 scenarios with unique ids`() {
        assertTrue(content.scenarios.size >= 55)
        assertEquals(content.scenarios.size, content.scenarios.map { it.id }.toSet().size)
    }

    @Test
    fun `every red flag appears in at least one scenario`() {
        val covered = content.scenarios.flatMap { s -> s.tells.map { it.flag } }.toSet()
        val missing = RedFlags.all.map { it.id }.toSet() - covered
        assertTrue("Not in any Walk: $missing", missing.isEmpty())
    }

    @Test
    fun `every tell is a real flag and its phrase is in the text`() {
        val ids = RedFlags.all.map { it.id }.toSet()
        for (s in content.scenarios) {
            for (t in s.tells) {
                assertTrue("${s.id}: unknown flag ${t.flag}", t.flag in ids)
                assertTrue("${s.id}: '${t.phrase}' not in text", s.text.contains(t.phrase))
            }
            if (s.answer == Answer.REAL) assertTrue("${s.id}: real messages have no tells", s.tells.isEmpty())
            if (s.answer != Answer.REAL) assertTrue("${s.id}: needs at least one tell to point out", s.tells.isNotEmpty())
            assertTrue("${s.id}: needs a lesson", s.lesson.isNotBlank())
        }
    }

    @Test
    fun `at least a quarter of the messages are real`() {
        val real = content.scenarios.count { it.answer == Answer.REAL }
        assertTrue("Only $real real messages", real * 4 >= content.scenarios.size)
    }

    /**
     * The game must never teach something the checker contradicts. Real messages must come back clean.
     * Scams must not come back clean, except for red flags only Scout's server or model can see,
     * which are listed here on purpose until the M7 server lands (site age, redirect chains).
     */
    @Test
    fun `the engine agrees with the walk`() {
        val engine = ScoutEngine()
        val needsServerOrModel = setOf("w027", "w028")
        val disagreements = mutableListOf<String>()
        for (s in content.scenarios) {
            val v = engine.analyze(s.text).verdict
            val ok = when (s.answer) {
                Answer.REAL -> v == Verdict.NO_RED_FLAGS
                Answer.SCAM, Answer.NOT_SURE -> v != Verdict.NO_RED_FLAGS || s.id in needsServerOrModel
            }
            if (!ok) disagreements += "${s.id} (${s.answer}) -> $v: ${s.text}"
        }
        assertTrue("Engine disagrees with the Walk:\n" + disagreements.joinToString("\n"), disagreements.isEmpty())
    }

    @Test
    fun `tells map to text offsets`() {
        val s = content.scenarios.first { it.id == "w005" }
        val i = s.text.indexOf("Google Play")
        assertEquals("PY01", s.tellAt(i)?.flag)
        assertEquals(null, s.tellAt(0))
    }

    @Test
    fun `a daily walk has 5 messages, at least one real, and is the same all day`() {
        for (day in 20_000L until 20_200L) {
            val walk = DailyWalk.pick(content.scenarios, day)
            assertEquals(5, walk.size)
            assertEquals(5, walk.map { it.id }.toSet().size)
            assertTrue("day $day has no real message", walk.any { it.answer == Answer.REAL })
            assertEquals(walk, DailyWalk.pick(content.scenarios, day))
        }
        assertFalse(DailyWalk.pick(content.scenarios, 20_000) == DailyWalk.pick(content.scenarios, 20_001))
    }

    @Test
    fun `not sure is never punished, wrong answers never lose biscuits`() {
        assertEquals(Biscuits.RIGHT, Biscuits.forAnswer(Answer.SCAM, Answer.SCAM))
        assertEquals(Biscuits.CAREFUL, Biscuits.forAnswer(Answer.NOT_SURE, Answer.SCAM))
        assertEquals(0, Biscuits.forAnswer(Answer.REAL, Answer.SCAM))
        assertEquals(0, Biscuits.forAnswer(Answer.NOT_SURE, Answer.REAL))
        assertTrue(Biscuits.isRight(Answer.SCAM, Answer.NOT_SURE))
    }

    @Test
    fun `streak grows daily and survives one rest day a week`() {
        // 2026-12-07 is a Monday.
        val mon = java.time.LocalDate.of(2026, 12, 7).toEpochDay()
        var s = Streak().afterWalk(mon)
        assertEquals(1, s.days)
        s = s.afterWalk(mon) // twice in one day counts once
        assertEquals(1, s.days)
        s = s.afterWalk(mon + 1)
        assertEquals(2, s.days)
        // Skip Wednesday: the rest day keeps it alive.
        assertTrue(s.alive(mon + 3))
        s = s.afterWalk(mon + 3)
        assertEquals(3, s.days)
        // Skip Friday too: second rest day in the same week breaks it.
        assertFalse(s.alive(mon + 5))
        s = s.afterWalk(mon + 5)
        assertEquals(1, s.days)
        // Two missed days in a row always break it.
        val t = Streak().afterWalk(mon).afterWalk(mon + 3)
        assertEquals(1, t.days)
        assertEquals(0, Streak().afterWalk(mon).shown(mon + 5))
    }
}
