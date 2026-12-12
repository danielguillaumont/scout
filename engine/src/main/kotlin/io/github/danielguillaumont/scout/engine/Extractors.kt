package io.github.danielguillaumont.scout.engine

/** A link found in a message, before any analysis. */
data class ExtractedLink(
    /** The link as written, with "hxxp" and "[.]" style tricks undone. */
    val url: String,
    /** Where it sits in the ORIGINAL input. */
    val span: Span,
    /** True when the text tried to hide the link ("hxxp", "[.]", spaces in a domain). */
    val defanged: Boolean,
)

object Extractors {
    // Explicit scheme, www., or bare domain with a known-looking TLD followed by a path or end.
    private val urlRegex = Regex(
        """(?ix)
        (?:
          (?:h(?:tt|xx)ps?|ftp)\s*:\s*/\s*/[^\s<>"'(){}]+          # scheme://...
          |
          www\s*(?:\.|\[\.\]|\(\.\)|\[dot\])\s*[^\s<>"'(){}]+      # www.example...
          |
          (?<![@\w.\-])(?:[a-z0-9](?:[a-z0-9\-]{0,61}[a-z0-9])?(?:\.|\[\.\]|\(\.\)|\[dot\]))+
            (?:[a-z]{2,24}|xn--[a-z0-9\-]{2,30})
            (?![a-z0-9\-])(?:/[^\s<>"'(){}]*)?                     # bare example.com/path
          |
          (?<![\d.])(?:\d{1,3}\.){3}\d{1,3}(?::\d{2,5})?(?:/[^\s<>"'(){}]*)?   # raw IPv4
        )
        """
    )

    /** Bare-domain matches must end in a real-looking TLD, to avoid "e.g" or "a.m". */
    private val bareTldAllow = Regex("""\.(?:[a-z]{2,24}|xn--[a-z0-9\-]+)(?:/|$)""", RegexOption.IGNORE_CASE)
    private val notTlds = setOf("m", "g", "e", "i", "am", "pm", "jpg", "jpeg", "png", "gif", "pdf", "txt", "doc", "docx", "xls", "xlsx", "apk", "exe", "msi", "dmg", "etc", "co", "ie", "eg")

    private val trailingJunk = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '\'', '"', '>')

    fun links(input: String): List<ExtractedLink> {
        val found = mutableListOf<ExtractedLink>()
        for (m in urlRegex.findAll(input)) {
            var raw = m.value
            var end = m.range.last + 1
            while (raw.isNotEmpty() && raw.last() in trailingJunk) {
                raw = raw.dropLast(1)
                end--
            }
            if (raw.isEmpty()) continue
            val defanged = Regex("""(?i)hxxp|\[\.\]|\(\.\)|\[dot\]|\s""").containsMatchIn(raw)
            var url = raw
                .replace(Regex("""(?i)hxxp"""), "http")
                .replace(Regex("""\[\.\]|\(\.\)|\[dot\]"""), ".")
                .replace(Regex("""\s+"""), "")
            val hasScheme = Regex("""(?i)^(https?|ftp)://""").containsMatchIn(url)
            if (!hasScheme) {
                val host = url.substringBefore('/').substringBefore(':')
                val isIp = Regex("""^\d{1,3}(\.\d{1,3}){3}$""").matches(host)
                if (!isIp) {
                    val tld = host.substringAfterLast('.', "").lowercase()
                    if (tld in notTlds || !bareTldAllow.containsMatchIn(host + "/")) continue
                    if (!host.contains('.')) continue
                }
                url = "http://$url"
            }
            found += ExtractedLink(url, Span(m.range.first, end), defanged)
        }
        return found.distinctBy { it.url.lowercase() }
    }

    private val phoneRegex =
        Regex(
            """(?<!\d)(?:\+?1[\s.\-]?)?(?:\(\d{3}\)|\d{3})[\s.\-]?\d{3}[\s.\-]?\d{4}(?!\d)|(?<!\d)\+\d{1,3}[\s.\-]?\d{2,4}(?:[\s.\-]?\d{2,4}){2,4}(?!\d)""" +
                // UK-style 11 digits with a leading 0: 07700 900123, 0800 123 4567, 09061701461.
                """|(?<!\d)0\d{4}[\s.\-]?\d{6}(?!\d)|(?<!\d)0\d{3}[\s.\-]?\d{3}[\s.\-]?\d{4}(?!\d)"""
        )

    fun phones(input: String): List<Span> = phoneRegex.findAll(input).map { Span(it.range.first, it.range.last + 1) }.toList()

    private val moneyRegex = Regex("""(?i)(?:[$€£¥]\s?\d[\d,]*(?:\.\d{1,2})?|\d[\d,]*(?:\.\d{1,2})?\s?(?:dollars|usd|cad|eur|gbp|bucks))""")

    fun money(input: String): List<Span> = moneyRegex.findAll(input).map { Span(it.range.first, it.range.last + 1) }.toList()

    private val emailRegex = Regex("""(?i)[a-z0-9._%+\-]+@[a-z0-9.\-]+\.[a-z]{2,}""")

    fun emails(input: String): List<Span> = emailRegex.findAll(input).map { Span(it.range.first, it.range.last + 1) }.toList()
}
