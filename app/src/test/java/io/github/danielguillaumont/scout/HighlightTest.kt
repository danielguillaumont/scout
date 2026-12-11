package io.github.danielguillaumont.scout

import androidx.compose.ui.graphics.Color
import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.ui.components.highlight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightTest {
    private val engine = ScoutEngine()

    @Test
    fun `highlights keep the original text and mark red-flag phrases`() {
        val text = "USPS: Your package is on hold. Pay within 24h: https://usps-redelivery.top/pay"
        val a = engine.analyze(text)
        val out = highlight(a, Color.Red, Color.White)
        assertEquals(text, out.text)
        val marked = out.spanStyles.map { out.text.substring(it.start, it.end) }
        assertTrue("link should be highlighted: $marked", marked.any { "usps-redelivery.top" in it })
        assertTrue("deadline should be highlighted: $marked", marked.any { "24h" in it })
    }

    @Test
    fun `highlights never overlap`() {
        val a = engine.analyze("URGENT!! Your account is suspended. Verify now at http://paypa1-secure.xyz/login or it will be closed today")
        val ranges = highlight(a, Color.Red, Color.White).spanStyles.map { it.start until it.end }.sortedBy { it.first }
        ranges.zipWithNext().forEach { (x, y) -> assertTrue("$x overlaps $y", x.last < y.first) }
    }

    @Test
    fun `a clean message has no highlights`() {
        val a = engine.analyze("See you at the park at 3. Bring the ball!")
        assertTrue(highlight(a, Color.Red, Color.White).spanStyles.isEmpty())
    }
}
