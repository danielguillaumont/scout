package io.github.danielguillaumont.scout.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.Haptic
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme

enum class VerdictShape { OCTAGON, TRIANGLE, CIRCLE }

/** Everything that expresses one verdict: the five channels from BRAND.md section 4. */
data class VerdictStyle(
    val verdict: Verdict,
    val wordRes: Int,
    val flavourRes: Int,
    val primaryActionRes: Int,
    val shape: VerdictShape,
    val pose: ScoutPose,
    val haptic: Haptic,
    val fill: Color,
    val tint: Color,
    val text: Color,
)

@Composable
fun verdictStyle(verdict: Verdict): VerdictStyle {
    val c = ScoutTheme.colors
    return when (verdict) {
        Verdict.LIKELY_SCAM -> VerdictStyle(
            verdict, R.string.verdict_scam, R.string.verdict_scam_flavour, R.string.action_what_now,
            VerdictShape.OCTAGON, ScoutPose.GROWL, Haptic.SCAM, c.scamFill, c.scamTint, c.scamText,
        )
        Verdict.BE_CAREFUL -> VerdictStyle(
            verdict, R.string.verdict_careful, R.string.verdict_careful_flavour, R.string.action_check_safely,
            VerdictShape.TRIANGLE, ScoutPose.TILT, Haptic.CAREFUL, c.carefulFill, c.carefulTint, c.carefulText,
        )
        Verdict.NO_RED_FLAGS -> VerdictStyle(
            verdict, R.string.verdict_clear, R.string.verdict_clear_flavour, R.string.action_done,
            VerdictShape.CIRCLE, ScoutPose.WAG, Haptic.CLEAR, c.clearFill, c.clearTint, c.clearText,
        )
    }
}
