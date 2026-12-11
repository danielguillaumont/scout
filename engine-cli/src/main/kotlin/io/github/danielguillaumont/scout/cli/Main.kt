package io.github.danielguillaumont.scout.cli

import io.github.danielguillaumont.scout.engine.LearnedScorer
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.ScoutEngine
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Command-line front end for the Scout engine.
 *
 * - `scout-engine "some message"`: prints the full analysis as JSON.
 * - `scout-engine --jsonl < messages.jsonl`: reads `{"id":..,"text":..}` lines and prints one
 *   feature row per line. The training pipeline uses this so the model is trained on exactly
 *   the features the app computes.
 * - `--model model.json` before either form scores with a trained model instead of the
 *   hand-tuned weights.
 */
private val json = Json {
    prettyPrint = false
    encodeDefaults = true
}

@Serializable
private data class InputRow(val id: String, val text: String)

@Serializable
private data class FeatureRow(
    val id: String,
    val flags: Map<String, Int>,
    val verdict: String,
    val score: Double,
    val links: Int,
    /** True when an "always a scam" combination decided the verdict, not the score. */
    val override: Boolean,
)

fun main(argv: Array<String>) {
    var args = argv.toList()
    val engine = if (args.firstOrNull() == "--model") {
        val path = args.getOrNull(1) ?: usage()
        args = args.drop(2)
        ScoutEngine(LearnedScorer.fromJson(java.io.File(path).readText()))
    } else {
        ScoutEngine()
    }
    when {
        args.firstOrNull() == "--jsonl" -> {
            generateSequence(::readLine).filter { it.isNotBlank() }.forEach { line ->
                val row = json.decodeFromString(InputRow.serializer(), line)
                val a = engine.analyze(row.text)
                val flags = RedFlags.all.associate { f -> f.id to if (a.hasFlag(f.id)) 1 else 0 }
                println(json.encodeToString(FeatureRow.serializer(), FeatureRow(row.id, flags, a.verdict.name, a.score, a.links.size, a.overrideReason != null)))
            }
        }
        args.isNotEmpty() -> {
            val a = engine.analyze(args.joinToString(" "))
            println(Json { prettyPrint = true }.encodeToString(io.github.danielguillaumont.scout.engine.Analysis.serializer(), a))
        }
        else -> usage()
    }
}

private fun usage(): Nothing {
    System.err.println("usage: scout-engine [--model model.json] \"message text\"  |  scout-engine [--model model.json] --jsonl < input.jsonl")
    kotlin.system.exitProcess(2)
}
