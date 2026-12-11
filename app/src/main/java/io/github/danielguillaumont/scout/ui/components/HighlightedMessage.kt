package io.github.danielguillaumont.scout.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import io.github.danielguillaumont.scout.engine.Analysis

/** The message with every red-flag phrase highlighted, so users see exactly what gave it away. */
@Composable
fun HighlightedMessage(analysis: Analysis, background: Color, textColor: Color, modifier: Modifier = Modifier) {
    val base = MaterialTheme.colorScheme.onSurface
    val annotated = remember(analysis, background, textColor) { highlight(analysis, background, textColor) }
    Text(annotated, style = MaterialTheme.typography.bodyLarge, color = base, modifier = modifier)
}

fun highlight(analysis: Analysis, background: Color, textColor: Color): AnnotatedString {
    val text = analysis.input
    val spans = analysis.hits.flatMap { it.spans }
        .filter { it.start in 0..text.length && it.end in it.start..text.length && it.length > 0 }
        .sortedBy { it.start }
    val merged = mutableListOf<IntRange>()
    for (s in spans) {
        val last = merged.lastOrNull()
        if (last != null && s.start <= last.last + 1) {
            merged[merged.size - 1] = last.first..maxOf(last.last, s.end - 1)
        } else {
            merged += s.start until s.end
        }
    }
    return buildAnnotatedString {
        append(text)
        val style = SpanStyle(background = background, color = textColor, fontWeight = FontWeight.SemiBold)
        for (r in merged) addStyle(style, r.first, r.last + 1)
    }
}
