package io.github.danielguillaumont.scout.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Verdict
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The verdict card: road-sign shape, big plain word, flavour line. Identical for every input
 * type (text, screenshot, QR, link), as BRAND.md requires.
 */
@Composable
fun VerdictCard(verdict: Verdict, flagCount: Int, modifier: Modifier = Modifier) {
    val style = verdictStyle(verdict)
    val flavour = when (verdict) {
        Verdict.LIKELY_SCAM -> pluralStringResource(R.plurals.verdict_scam_flavour, flagCount, flagCount)
        else -> stringResource(style.flavourRes)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(2.dp, style.fill, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = style.tint,
        shadowElevation = 2.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            VerdictShapeIcon(style.shape, style.fill, size = 44.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(style.wordRes),
                    style = MaterialTheme.typography.displayLarge,
                    color = style.text,
                    modifier = Modifier.semantics { heading() },
                )
                Text(text = flavour, style = MaterialTheme.typography.bodyLarge, color = style.text)
            }
        }
    }
}

/** Octagon (stop), triangle (warning) or circle (clear), each with a symbol inside. */
@Composable
fun VerdictShapeIcon(shape: VerdictShape, color: Color, size: Dp, modifier: Modifier = Modifier) {
    val ink = io.github.danielguillaumont.scout.ui.theme.ScoutTheme.colors.ink
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        when (shape) {
            VerdictShape.OCTAGON -> {
                drawPath(polygon(8, s / 2f, Offset(s / 2f, s / 2f), PI / 8), color)
                drawLine(Color.White, Offset(s * 0.3f, s * 0.5f), Offset(s * 0.7f, s * 0.5f), strokeWidth = s * 0.12f, cap = StrokeCap.Round)
            }
            VerdictShape.TRIANGLE -> {
                val p = Path().apply {
                    moveTo(s / 2f, s * 0.06f)
                    lineTo(s * 0.97f, s * 0.92f)
                    lineTo(s * 0.03f, s * 0.92f)
                    close()
                }
                drawPath(p, color)
                drawLine(ink, Offset(s / 2f, s * 0.38f), Offset(s / 2f, s * 0.62f), strokeWidth = s * 0.1f, cap = StrokeCap.Round)
                drawCircle(ink, radius = s * 0.055f, center = Offset(s / 2f, s * 0.78f))
            }
            VerdictShape.CIRCLE -> {
                drawCircle(color, radius = s / 2f)
                check(s)
            }
        }
    }
}

private fun DrawScope.check(s: Float) {
    val p = Path().apply {
        moveTo(s * 0.28f, s * 0.52f)
        lineTo(s * 0.44f, s * 0.67f)
        lineTo(s * 0.73f, s * 0.36f)
    }
    drawPath(p, Color.White, style = Stroke(width = s * 0.11f, cap = StrokeCap.Round))
}

private fun polygon(sides: Int, radius: Float, center: Offset, rotation: Double) = Path().apply {
    for (i in 0 until sides) {
        val a = rotation + 2 * PI * i / sides
        val x = center.x + radius * cos(a).toFloat()
        val y = center.y + radius * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
