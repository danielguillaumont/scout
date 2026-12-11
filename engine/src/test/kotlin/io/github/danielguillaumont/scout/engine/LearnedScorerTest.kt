package io.github.danielguillaumont.scout.engine

import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test

class LearnedScorerTest {
    private val modelJson = """
        {"name":"test-model","bias":-3.0,"format":1,"trainedOn":"unit test",
         "weights":{"PY01":2.5,"PT02":1.5,"PR01":0.5,"x:pretend+pay":1.0,"x:pretend+pressure":0.75}}
    """.trimIndent()

    @Test
    fun scoresAreBiasPlusTheWeightsOfFlagsAndCombinations() {
        val engine = ScoutEngine(LearnedScorer.fromJson(modelJson))
        val a = engine.analyze("CRA: pay the balance you owe today with gift cards.")
        assertTrue(a.hasFlag("PT02") && a.hasFlag("PY01"), "flags: ${a.hits.map { it.flag.id }}")
        val weights = mapOf("PY01" to 2.5, "PT02" to 1.5, "PR01" to 0.5, ModelFeatures.PRETEND_PAY to 1.0, ModelFeatures.PRETEND_PRESSURE to 0.75)
        val features = ModelFeatures.of(a.hits.map { it.flag.id }.toSet(), hasLink = false)
        assertTrue(ModelFeatures.PRETEND_PAY in features)
        val z = -3.0 + features.sumOf { weights[it] ?: 0.0 }
        if (a.overrideReason == null) assertEquals(Verdicts.sigmoid(z), a.score, 1e-12) else assertTrue(a.score >= Verdicts.sigmoid(z) - 1e-12)
        assertTrue(a.engineVersion.endsWith("+test-model"))
    }

    @Test
    fun aCleanMessageGetsOnlyTheBias() {
        val a = ScoutEngine(LearnedScorer.fromJson(modelJson)).analyze("See you at 7 for dinner!")
        assertEquals(Verdicts.sigmoid(-3.0), a.score, 1e-12)
        assertEquals(Verdict.NO_RED_FLAGS, a.verdict)
    }

    @Test
    fun combinationsMatchTheHeuristicRules() {
        assertEquals(listOf("PT01", "PY02", ModelFeatures.PRETEND_PAY), ModelFeatures.of(setOf("PY02", "PT01"), hasLink = false))
        assertEquals(
            listOf("PR01", ModelFeatures.PRESSURE_PAY_OR_LINK),
            ModelFeatures.of(setOf("PR01"), hasLink = true),
        )
        assertEquals(
            listOf("PL01", "PR01", "PT03", ModelFeatures.PRESSURE_PAY_OR_LINK, ModelFeatures.PRETEND_LINK, ModelFeatures.PRETEND_PRESSURE, ModelFeatures.THREE_GROUPS),
            ModelFeatures.of(setOf("PT03", "PR01", "PL01"), hasLink = true),
        )
    }

    @Test
    fun negativeWeightsAreRefused() {
        assertFailsWith<IllegalArgumentException> {
            LearnedScorer.fromJson("""{"name":"bad","bias":0,"weights":{"PR01":-1.0}}""")
        }
    }
}
