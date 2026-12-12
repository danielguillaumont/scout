package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.LinkAnalyzer
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * PLAN.md M3 gate: zero false alarms on the Tranco top 1,000.
 * A bare link to a popular real website must never look like a scam.
 */
class FalseAlarmTest {
    private val domains = javaClass.getResourceAsStream("/tranco-top1k.txt")!!
        .bufferedReader().readLines()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }

    private val engine = ScoutEngine()

    @Test
    fun `list is loaded`() {
        assertTrue(domains.size >= 1000, "only ${domains.size} domains")
    }

    @Test
    fun `no look-alike flags on popular sites`() {
        val impersonation = setOf("PL01", "PL04", "PL05")
        val bad = domains.mapNotNull { d ->
            val r = LinkAnalyzer.analyze(Extractors.links("https://$d/").single())
            val hit = r.flagIds.filter { it in impersonation }
            if (hit.isEmpty()) null else "$d $hit ${r.notes}"
        }
        assertTrue(bad.isEmpty(), "${bad.size} false alarms:\n" + bad.joinToString("\n"))
    }

    @Test
    fun `no false alarms with the published rule pack either`() {
        RulePacks.install(RulePackTest.repoPack())
        try {
            val bad = domains.mapNotNull { d ->
                val a = engine.analyze("https://$d/")
                if (a.verdict == Verdict.NO_RED_FLAGS) null else "$d ${a.verdict} ${a.flagIds}"
            }
            assertTrue(bad.isEmpty(), "${bad.size} false alarms:\n" + bad.joinToString("\n"))
        } finally {
            RulePacks.install(null)
        }
    }

    @Test
    fun `a bare link to a popular site gets no red flags verdict`() {
        val bad = domains.mapNotNull { d ->
            val a = engine.analyze("https://$d/")
            if (a.verdict == Verdict.NO_RED_FLAGS) null else "$d ${a.verdict} ${a.flagIds}"
        }
        assertTrue(bad.isEmpty(), "${bad.size} false alarms:\n" + bad.joinToString("\n"))
    }
}
