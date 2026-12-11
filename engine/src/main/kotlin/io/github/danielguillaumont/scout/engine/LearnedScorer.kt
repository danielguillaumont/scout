package io.github.danielguillaumont.scout.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * The trained model from `training/` (M6): a logistic regression over the same red flags the
 * Field Guide shows, plus the combinations [HeuristicScorer] rewards. Every weight is zero or
 * more, so finding another red flag can never make a message look safer, and every score can be
 * explained by the flags on screen.
 */
@Serializable
data class ModelFile(
    val name: String,
    val bias: Double,
    val weights: Map<String, Double>,
    /** Free text for EVAL.md and "How Scout knows": what the model was trained on. */
    val trainedOn: String = "",
    val format: Int = 1,
)

class LearnedScorer(val model: ModelFile) : Scorer {
    override val name = model.name

    override fun logit(hits: List<FlagHit>, ctx: RuleContext): Double =
        model.bias + ModelFeatures.of(hits.map { it.flag.id }.toSet(), ctx.hasLink).sumOf { model.weights[it] ?: 0.0 }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(text: String): LearnedScorer {
            val model = json.decodeFromString(ModelFile.serializer(), text)
            require(model.format == 1) { "Unknown model format ${model.format}" }
            require(model.weights.values.all { it >= 0.0 && it.isFinite() }) { "Model weights must be finite and not negative" }
            return LearnedScorer(model)
        }
    }
}

/**
 * Features the model sees. `training/pipeline.py` computes exactly the same list from the CLI's
 * output; the pipeline checks both sides give the same score before it writes a model.
 */
object ModelFeatures {
    const val PRETEND_PAY = "x:pretend+pay"
    const val PRESSURE_PAY_OR_LINK = "x:pressure+pay|link"
    const val PRETEND_LINK = "x:pretend+link"
    const val PRETEND_PRESSURE = "x:pretend+pressure"
    const val THREE_GROUPS = "x:3groups"

    fun of(ids: Set<String>, hasLink: Boolean): List<String> {
        val pressure = ids.any { it.startsWith("PR") }
        val pretend = ids.any { it.startsWith("PT") }
        val pay = ids.any { it.startsWith("PY") }
        val phony = ids.any { it.startsWith("PL") }
        val groups = listOf(pressure, pretend, pay, phony).count { it }
        return ids.sorted() + listOfNotNull(
            PRETEND_PAY.takeIf { pretend && pay },
            PRESSURE_PAY_OR_LINK.takeIf { pressure && (pay || hasLink) },
            PRETEND_LINK.takeIf { pretend && (hasLink || phony) },
            PRETEND_PRESSURE.takeIf { pretend && pressure },
            THREE_GROUPS.takeIf { groups >= 3 },
        )
    }
}
