package io.github.danielguillaumont.scout

import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.ui.theme.Palette
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.max
import kotlin.math.pow
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests that enforce BRAND.md: contrast, reading level and "never say safe".
 * They run on the plain JVM, so they are fast and run on every build.
 */
class BrandRulesTest {
    // ---- Contrast (WCAG 2.1) ----

    private fun lum(argb: Long): Double {
        fun ch(v: Long): Double {
            val c = v / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b)
    }

    private fun contrast(a: Long, b: Long): Double {
        val l1 = lum(a)
        val l2 = lum(b)
        return (max(l1, l2) + 0.05) / (minOf(l1, l2) + 0.05)
    }

    private val textPairs = listOf(
        "Ink on Biscuit Cream" to (Palette.Ink to Palette.BiscuitCream),
        "Ink on Paper" to (Palette.Ink to Palette.Paper),
        "Slate on Biscuit Cream" to (Palette.Slate to Palette.BiscuitCream),
        "Slate on Paper" to (Palette.Slate to Palette.Paper),
        "Slate on Oat" to (Palette.Slate to Palette.Oat),
        "White on Collar Blue" to (Palette.Paper to Palette.CollarBlue),
        "Collar Blue on Paper" to (Palette.CollarBlue to Palette.Paper),
        "Collar Blue on Biscuit Cream" to (Palette.CollarBlue to Palette.BiscuitCream),
        "Deep Collar on Tag Tint" to (Palette.DeepCollar to Palette.TagTint),
        "Ink on Tennis Ball" to (Palette.Ink to Palette.TennisBall),
        "Scam text on scam tint" to (Palette.ScamText to Palette.ScamTint),
        "Careful text on careful tint" to (Palette.CarefulText to Palette.CarefulTint),
        "Clear text on clear tint" to (Palette.ClearText to Palette.ClearTint),
        "Moon Cream on Night Walk" to (Palette.MoonCream to Palette.NightWalk),
        "Moon Cream on Night Surface" to (Palette.MoonCream to Palette.NightSurface),
        "Night Slate on Night Surface" to (Palette.NightSlate to Palette.NightSurface),
        "Night on-primary on light Collar Blue" to (Palette.NightOnPrimary to Palette.CollarBlueLight),
        "Light Collar Blue on Night Walk" to (Palette.CollarBlueLight to Palette.NightWalk),
        "Tag text on night tag tint" to (Palette.NightTagText to Palette.NightTagTint),
        "Scam text on dark scam tint" to (Palette.ScamTextDark to Palette.ScamTintDark),
        "Careful text on dark careful tint" to (Palette.CarefulTextDark to Palette.CarefulTintDark),
        "Clear text on dark clear tint" to (Palette.ClearTextDark to Palette.ClearTintDark),
    )

    @Test
    fun `every text colour pair meets WCAG AA`() {
        val failures = textPairs.mapNotNull { (name, pair) ->
            val ratio = contrast(pair.first, pair.second)
            if (ratio < 4.5) "$name: ${"%.2f".format(ratio)}" else null
        }
        assertTrue("Contrast below 4.5:1 -> $failures", failures.isEmpty())
    }

    // ---- Copy rules ----

    private fun strings(): Map<String, String> {
        val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml").map(::File).first { it.exists() }
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val out = linkedMapOf<String, String>()
        val nodes = doc.getElementsByTagName("string")
        for (i in 0 until nodes.length) {
            val n = nodes.item(i)
            out[n.attributes.getNamedItem("name").nodeValue] = n.textContent.replace("\\'", "'")
        }
        val plurals = doc.getElementsByTagName("item")
        for (i in 0 until plurals.length) out["plural_$i"] = plurals.item(i).textContent
        return out
    }

    @Test
    fun `verdict copy never says safe`() {
        val verdictish = strings().filterKeys { it.startsWith("verdict") || it.startsWith("plural") || it.startsWith("action") }
        val bad = verdictish.filterValues { Regex("""\bsafe(ly)?\b""", RegexOption.IGNORE_CASE).containsMatchIn(it) && !it.contains("check safely", true) }
        assertTrue("These verdict strings say 'safe': $bad", bad.isEmpty())
    }

    private fun syllables(word: String): Int {
        val w = word.lowercase().replace(Regex("[^a-z]"), "")
        if (w.isEmpty()) return 0
        if (w.length <= 3) return 1
        val trimmed = w.replace(Regex("(?:[^laeiouy]es|ed|[^laeiouy]e)$"), "").replace(Regex("^y"), "")
        return max(1, Regex("[aeiouy]{1,2}").findAll(trimmed).count())
    }

    private fun grade(texts: Collection<String>): Double {
        val all = texts.joinToString(" ") { t -> t.trim().let { if (it.endsWith(".") || it.endsWith("?") || it.endsWith("!")) it else "$it." } }
        val sentences = max(1, Regex("[.!?]+").findAll(all).count())
        val words = Regex("[A-Za-z']+").findAll(all).map { it.value }.toList()
        val syl = words.sumOf { syllables(it) }
        return 0.39 * (words.size.toDouble() / sentences) + 11.8 * (syl.toDouble() / words.size) - 15.59
    }

    @Test
    fun `app copy reads at grade 6 or below`() {
        val texts = strings().filterKeys { !it.startsWith("design") }.values.map { it.replace(Regex("%\\d?\\$?[sd]"), "3") }
        val g = grade(texts)
        assertTrue("App copy reads at grade ${"%.1f".format(g)}", g <= 6.0)
    }

    @Test
    fun `red flag explanations read at grade 6 or below`() {
        val g = grade(RedFlags.all.map { it.why })
        assertTrue("Red flag copy reads at grade ${"%.1f".format(g)}", g <= 6.0)
    }

    @Test
    fun `no single long string is hard to read`() {
        val long = (strings().values + RedFlags.all.map { it.why }).filter { it.split(" ").size >= 8 }
        val hard = long.filter { grade(listOf(it)) > 9.0 }
        assertFalse("Hard to read: $hard", hard.isNotEmpty())
    }
}
