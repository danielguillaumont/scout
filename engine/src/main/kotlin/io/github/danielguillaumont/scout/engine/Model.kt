package io.github.danielguillaumont.scout.engine

import kotlinx.serialization.Serializable

/** The 4 P's of scams. Every red flag belongs to exactly one group. */
@Serializable
enum class Group(val title: String) {
    PRESSURE("Pressure"),
    PRETENDING("Pretending"),
    PAYMENT("Payment"),
    PHONY_LINKS("Phony links"),
}

/**
 * How much a single red flag matters on its own.
 * A [STRONG] flag is enough to show "Be careful" even with nothing else.
 */
@Serializable
enum class Strength { WEAK, MEDIUM, STRONG }

/** How a red flag is detected. Mirrors the detector key in PLAN.md section 5. */
@Serializable
enum class Detector { TEXT, LINK, MODEL, SERVER, IMAGE }

@Serializable
data class RedFlag(
    val id: String,
    val group: Group,
    val title: String,
    val why: String,
    val weight: Double,
    val strength: Strength,
    val detectors: Set<Detector>,
)

/** A half-open character range `[start, end)` in the ORIGINAL input text. */
@Serializable
data class Span(val start: Int, val end: Int) {
    init {
        require(start in 0..end) { "Bad span $start..$end" }
    }

    val length: Int get() = end - start
}

@Serializable
data class FlagHit(
    val flag: RedFlag,
    val spans: List<Span> = emptyList(),
    /** Optional short evidence shown in "How Scout knows", e.g. the real domain. */
    val evidence: String? = null,
    /** Contribution to the score, filled in by the scorer for explanations. */
    val contribution: Double = flag.weight,
)

@Serializable
enum class Verdict { LIKELY_SCAM, BE_CAREFUL, NO_RED_FLAGS }

@Serializable
data class Analysis(
    val input: String,
    val verdict: Verdict,
    /** Probability-like score in [0, 1]. */
    val score: Double,
    /** Red flags, most important first. */
    val hits: List<FlagHit>,
    val links: List<LinkReport>,
    /** Why the verdict was forced, if a hard override fired. */
    val overrideReason: String? = null,
    /** Why a "Likely scam" score is shown as "Be careful": every link goes to the real company. */
    val capReason: String? = null,
    val engineVersion: String,
) {
    val flagIds: List<String> get() = hits.map { it.flag.id }

    fun hasFlag(id: String): Boolean = hits.any { it.flag.id == id }
}
