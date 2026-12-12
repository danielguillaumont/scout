package io.github.danielguillaumont.scout.engine

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ExtractorsTest {
    private fun phones(text: String) = Extractors.phones(text).map { text.substring(it.start, it.end) }

    @Test
    fun `North American and plus-prefixed numbers`() {
        assertEquals(listOf("1-800-769-2511"), phones("Call us at 1-800-769-2511."))
        assertEquals(listOf("(647) 555-0134"), phones("Text (647) 555-0134 now"))
        assertEquals(listOf("+44 7700 900123"), phones("Call +44 7700 900123"))
    }

    @Test
    fun `UK numbers with a leading 0`() {
        assertEquals(listOf("07700 900123"), phones("Ring me on 07700 900123 tonight"))
        assertEquals(listOf("0800 123 4567"), phones("Freephone 0800 123 4567"))
        assertEquals(listOf("09050000327"), phones("To claim, call09050000327 now"))
    }

    @Test
    fun `not phone numbers`() {
        assertEquals(emptyList<String>(), phones("Text WIN to 80086. Order 12345, total 0.99"))
        assertEquals(emptyList<String>(), phones("Ref 012345678901234"))
    }
}
