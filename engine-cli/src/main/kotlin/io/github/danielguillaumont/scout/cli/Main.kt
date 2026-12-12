package io.github.danielguillaumont.scout.cli

import io.github.danielguillaumont.scout.engine.LearnedScorer
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.RulePacks
import io.github.danielguillaumont.scout.engine.RuleSigning
import io.github.danielguillaumont.scout.engine.ScoutEngine
import java.io.File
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
 * - `--rules rules.json` before either form installs a rule pack (unsigned, from disk), as the
 *   app does once it has downloaded and checked one.
 * - `rules-check rules.json`, `rules-sign rules.json out.json` (key in `RULES_SIGNING_KEY`) and
 *   `rules-keygen`: rule packs (F12), see rules/README.md.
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
    /** True when every link went to the real company, so "Likely scam" was shown as "Be careful". */
    val capped: Boolean = false,
)

fun main(argv: Array<String>) {
    if (argv.firstOrNull()?.startsWith("rules-") == true) return rules(argv.toList())
    var args = argv.toList()
    if (args.firstOrNull() == "--rules") {
        RulePacks.install(RulePacks.parse(File(args.getOrNull(1) ?: usage()).readBytes()))
        args = args.drop(2)
    }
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
                println(json.encodeToString(FeatureRow.serializer(), FeatureRow(row.id, flags, a.verdict.name, a.score, a.links.size, a.overrideReason != null, a.capReason != null)))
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
    System.err.println("usage: scout-engine [--rules rules.json] [--model model.json] \"message text\"  |  scout-engine [--rules rules.json] [--model model.json] --jsonl < input.jsonl  |  scout-engine rules-check|rules-sign|rules-keygen ...")
    kotlin.system.exitProcess(2)
}

private fun rules(args: List<String>) {
    when (args[0]) {
        "rules-check" -> {
            val pack = RulePacks.parse(File(args.getOrNull(1) ?: usage()).readBytes())
            println("OK: version ${pack.version}, ${pack.sightings.size} sighting(s), ${pack.brands.size} brand(s)")
        }
        "rules-sign" -> {
            val input = File(args.getOrNull(1) ?: usage())
            val output = File(args.getOrNull(2) ?: usage())
            val key = System.getenv("RULES_SIGNING_KEY")?.takeIf { it.isNotBlank() }
                ?: error("Set RULES_SIGNING_KEY to the private key")
            output.parentFile?.mkdirs()
            output.writeText(RuleSigning.sign(input.readBytes(), key))
            println("Signed version ${RulePacks.parse(input.readBytes()).version} into $output")
        }
        "rules-keygen" -> {
            val keys = RuleSigning.newKeyPair()
            println("Public key (RULES_PUBLIC_KEY variable): ${keys.publicKey}")
            println("Private key (RULES_SIGNING_KEY secret, keep it nowhere else): ${keys.privateKey}")
        }
        else -> usage()
    }
}
