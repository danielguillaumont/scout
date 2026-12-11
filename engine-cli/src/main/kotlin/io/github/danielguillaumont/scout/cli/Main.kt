package io.github.danielguillaumont.scout.cli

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
)

fun main(args: Array<String>) {
    val engine = ScoutEngine()
    when {
        args.firstOrNull() == "--jsonl" -> {
            generateSequence(::readLine).filter { it.isNotBlank() }.forEach { line ->
                val row = json.decodeFromString(InputRow.serializer(), line)
                val a = engine.analyze(row.text)
                val flags = RedFlags.all.associate { f -> f.id to if (a.hasFlag(f.id)) 1 else 0 }
                println(json.encodeToString(FeatureRow.serializer(), FeatureRow(row.id, flags, a.verdict.name, a.score, a.links.size)))
            }
        }
        args.isNotEmpty() -> {
            val a = engine.analyze(args.joinToString(" "))
            println(Json { prettyPrint = true }.encodeToString(io.github.danielguillaumont.scout.engine.Analysis.serializer(), a))
        }
        else -> {
            System.err.println("usage: scout-engine \"message text\"  |  scout-engine --jsonl < input.jsonl")
            kotlin.system.exitProcess(2)
        }
    }
}
