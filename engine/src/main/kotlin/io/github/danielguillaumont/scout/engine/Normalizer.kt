package io.github.danielguillaumont.scout.engine

import java.text.Normalizer as JavaNormalizer

/**
 * Text after normalisation, plus a map back to the original input so red-flag spans can be
 * highlighted in what the user actually saw.
 */
class NormalizedText internal constructor(
    val text: String,
    private val startMap: IntArray,
    private val endMap: IntArray,
    /** Zero-width and other invisible characters that were removed. */
    val hiddenChars: Int,
    /** Look-alike letters from other alphabets found inside Latin words. */
    val mixedScriptChars: Int,
) {
    /** Maps a `[start, end)` range in [text] back to the original input. */
    fun toOriginal(start: Int, end: Int): Span {
        if (text.isEmpty() || end <= start) return Span(0, 0)
        val s = startMap[start.coerceIn(0, text.length - 1)]
        val e = endMap[(end - 1).coerceIn(0, text.length - 1)]
        return Span(s, maxOf(s, e))
    }
}

/**
 * Undoes the tricks scammers use to slip past filters:
 * - removes zero-width / invisible characters (and counts them),
 * - applies Unicode NFKC (fullwidth and styled letters become plain ones),
 * - folds common Cyrillic and Greek look-alikes to Latin (and counts mixed-script use),
 * - lowercases and collapses whitespace,
 * - joins spaced-out words ("g i f t  c a r d" becomes "giftcard"),
 * - undoes leetspeak inside words ("g1ft c@rd" becomes "gift card").
 */
object Normalizer {
    private val invisible: Set<Int> = buildSet {
        addAll(0x200B..0x200F)
        addAll(0x202A..0x202E)
        addAll(0x2060..0x2064)
        addAll(0x2066..0x2069)
        add(0xFEFF)
        add(0x00AD)
        add(0x180E)
        add(0x034F)
    }

    /** Common confusables (Unicode TR39 subset) that map to a single Latin letter. */
    private val confusables: Map<Char, Char> = mapOf(
        // Cyrillic
        'а' to 'a', 'в' to 'b', 'с' to 'c', 'е' to 'e', 'ё' to 'e', 'һ' to 'h', 'і' to 'i', 'ї' to 'i',
        'ј' to 'j', 'к' to 'k', 'м' to 'm', 'н' to 'h', 'о' to 'o', 'р' to 'p', 'ѕ' to 's', 'т' to 't',
        'у' to 'y', 'х' to 'x', 'ԁ' to 'd', 'ԛ' to 'q', 'ԝ' to 'w', 'ɡ' to 'g', 'ӏ' to 'l',
        // Greek
        'α' to 'a', 'β' to 'b', 'ε' to 'e', 'η' to 'n', 'ι' to 'i', 'κ' to 'k', 'ν' to 'v', 'ο' to 'o',
        'ρ' to 'p', 'τ' to 't', 'υ' to 'u', 'χ' to 'x', 'ω' to 'w',
        // Latin look-alikes and IPA
        'ı' to 'i', 'ł' to 'l', 'ƚ' to 'l', 'ɑ' to 'a', 'ɩ' to 'i', 'ʏ' to 'y',
    )

    private val quotes: Map<Char, Char> = mapOf(
        '‘' to '\'', '’' to '\'', '‚' to '\'', '′' to '\'', '`' to '\'',
        '“' to '"', '”' to '"', '„' to '"', '″' to '"',
        '–' to '-', '—' to '-', '‐' to '-', '‑' to '-', '−' to '-',
    )

    private val leet: Map<Char, Char> = mapOf(
        '0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't', '@' to 'a', '$' to 's', '!' to 'i',
    )

    fun normalize(input: String): NormalizedText {
        val out = StringBuilder(input.length)
        val starts = ArrayList<Int>(input.length)
        val ends = ArrayList<Int>(input.length)
        var hidden = 0
        var mixed = 0

        var i = 0
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val cpLen = Character.charCount(cp)
            val origStart = i
            val origEnd = i + cpLen
            i = origEnd

            if (cp in invisible) {
                hidden++
                continue
            }

            val composed = JavaNormalizer.normalize(String(Character.toChars(cp)), JavaNormalizer.Form.NFKC)
            for (raw in composed) {
                var c = raw.lowercaseChar()
                c = quotes[c] ?: c
                val folded = confusables[c]
                if (folded != null) {
                    if (isLatinNeighbour(input, origStart - 1, backwards = true) ||
                        isLatinNeighbour(input, origEnd, backwards = false)
                    ) {
                        mixed++
                    }
                    c = folded
                }
                if (c.isWhitespace() || c == ' ') {
                    if (out.isEmpty() || out.last() == ' ') continue
                    c = ' '
                }
                out.append(c)
                starts.add(origStart)
                ends.add(origEnd)
            }
        }

        var text = out.toString()
        var startArr = starts.toIntArray()
        var endArr = ends.toIntArray()

        // Join spaced-out words: "g i f t c a r d" or "g.i.f.t" (4+ single letters).
        val spaced = Regex("""(?<![a-z0-9])(?:[a-z][ .\-_*]){3,}[a-z](?![a-z0-9])""")
        val keep = BooleanArray(text.length) { true }
        spaced.findAll(text).forEach { m ->
            for (k in m.range) if (!text[k].isLetter()) keep[k] = false
        }
        if (keep.any { !it }) {
            val sb = StringBuilder()
            val s2 = ArrayList<Int>()
            val e2 = ArrayList<Int>()
            for (k in text.indices) {
                if (keep[k]) {
                    sb.append(text[k])
                    s2.add(startArr[k])
                    e2.add(endArr[k])
                }
            }
            text = sb.toString()
            startArr = s2.toIntArray()
            endArr = e2.toIntArray()
        }

        // Undo leetspeak, only between two letters so amounts like "$1,842" or "24hrs" stay intact.
        val chars = text.toCharArray()
        for (k in 1 until chars.size - 1) {
            val sub = leet[chars[k]] ?: continue
            if (chars[k - 1].isLetter() && chars[k + 1].isLetter()) chars[k] = sub
        }
        text = String(chars)

        return NormalizedText(text, startArr, endArr, hidden, mixed)
    }

    private fun isLatinNeighbour(s: String, index: Int, backwards: Boolean): Boolean {
        if (index < 0 || index >= s.length) return false
        val c = if (backwards && Character.isLowSurrogate(s[index]) && index > 0) {
            s.codePointAt(index - 1)
        } else {
            s.codePointAt(index)
        }
        return (c in 'a'.code..'z'.code) || (c in 'A'.code..'Z'.code)
    }
}
