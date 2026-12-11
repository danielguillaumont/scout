package io.github.danielguillaumont.scout.engine

import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class NormalizerTest {
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(
        "GIFT CARDS, gift cards",
        "g1ft c@rds, gift cards",
        "G I F T  C A R D S, giftcards",
        "b.i.t.c.o.i.n, bitcoin",
        "ｇｉｆｔ ｃａｒｄ, gift card",
        "pаypal, paypal",
        "'Pay \$1,842 now', 'pay \$1,842 now'",
        "within 24hrs, within 24hrs",
        "Hi  Mum, hi mum",
        "it’s me, it's me",
    )
    fun `normalises scammer tricks`(input: String, expected: String) {
        assertEquals(expected, Normalizer.normalize(input).text)
    }

    @Test
    fun `counts and removes zero-width characters`() {
        val n = Normalizer.normalize("gi​ft ca‌rd")
        assertEquals("gift card", n.text)
        assertEquals(2, n.hiddenChars)
    }

    @Test
    fun `counts mixed-script letters inside Latin words`() {
        val n = Normalizer.normalize("Your pаypal account")
        assertEquals(1, n.mixedScriptChars)
    }

    @Test
    fun `does not count fully Cyrillic words as mixed`() {
        val n = Normalizer.normalize("привет как дела")
        assertEquals(0, n.mixedScriptChars)
    }

    @Test
    fun `maps spans back to the original text`() {
        val input = "Pay with G I F T  C A R D S now"
        val n = Normalizer.normalize(input)
        val idx = n.text.indexOf("giftcards")
        val span = n.toOriginal(idx, idx + "giftcards".length)
        assertEquals("G I F T  C A R D S", input.substring(span.start, span.end))
    }

    @Test
    fun `maps spans across removed invisible characters`() {
        val input = "buy gi​ft cards"
        val n = Normalizer.normalize(input)
        val idx = n.text.indexOf("gift")
        val span = n.toOriginal(idx, idx + 4)
        assertEquals("gi​ft", input.substring(span.start, span.end))
    }

    @Test
    fun `empty input is fine`() {
        val n = Normalizer.normalize("")
        assertEquals("", n.text)
        assertTrue(n.toOriginal(0, 0).length == 0)
    }
}
