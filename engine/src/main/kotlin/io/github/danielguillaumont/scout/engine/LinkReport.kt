package io.github.danielguillaumont.scout.engine

import kotlinx.serialization.Serializable

/** What Scout found out about one link. Shown in "How Scout knows". */
@Serializable
data class LinkReport(
    val url: String,
    val span: Span,
    val host: String,
    /** The part of the host that someone actually registered, e.g. "account-verify.ru". */
    val registrableDomain: String,
    /** Host as a human should read it (punycode decoded). */
    val displayHost: String,
    val isIpAddress: Boolean,
    val isShortener: Boolean,
    val defanged: Boolean,
    /** Brand this link seems to imitate, if any. */
    val imitatedBrand: String? = null,
    /** Red flag IDs raised by this link. */
    val flagIds: List<String> = emptyList(),
    /** Plain-language notes, e.g. "Real site is account-verify.ru". */
    val notes: List<String> = emptyList(),
    /** The note that explains each red flag ID, so every flag shows its own reason. */
    val evidence: Map<String, String> = emptyMap(),
)
