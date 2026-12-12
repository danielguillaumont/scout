package io.github.danielguillaumont.scout.engine

import io.github.danielguillaumont.scout.engine.links.Brand
import io.github.danielguillaumont.scout.engine.links.Brands
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A rule pack (F12): new scam types ("rare sightings") and brands that arrive between app
 * releases. It is data only. Sightings match plain phrases, never regular expressions, so a pack
 * can't make the engine slow, and every field is checked by [RulePacks.parse] before use.
 */
@Serializable
data class RulePack(
    val format: Int,
    /** Goes up with every published pack. The app never accepts a lower one (no rollback). */
    val version: Long,
    val published: String = "",
    val sightings: List<Sighting> = emptyList(),
    val brands: List<PackBrand> = emptyList(),
)

/** What else a sighting needs before it fires. */
@Serializable
enum class Need { LINK, PHONE, CONTACT, MONEY }

@Serializable
data class Sighting(
    /** `RS` and 2 or 3 digits. */
    val id: String,
    val group: Group,
    val title: String,
    val why: String,
    val weight: Double,
    val strength: Strength,
    /** Fires when any of these phrases is in the message (after normalising, as whole words). */
    val phrases: List<String>,
    /** If not empty, one of these must be in the message too. */
    val alsoAny: List<String> = emptyList(),
    val needs: Need? = null,
)

@Serializable
data class PackBrand(val name: String, val keywords: List<String>, val domains: List<String>)

/** A checked pack, ready to run. */
class ActivePack private constructor(
    val pack: RulePack?,
    internal val rules: List<Pair<RedFlag, Rule>>,
) {
    val version: Long get() = pack?.version ?: 0
    val flags: Map<String, RedFlag> = rules.associate { it.first.id to it.first }

    companion object {
        val NONE = ActivePack(null, emptyList())

        internal fun of(pack: RulePack): ActivePack = ActivePack(pack, pack.sightings.map { it.toFlag() to it.toRule() })

        private fun Sighting.toFlag() = RedFlag(id, group, title, why, weight, strength, setOf(Detector.TEXT))

        private fun Sighting.toRule(): Rule {
            val main = phrases.map(::phraseRegex)
            val also = alsoAny.map(::phraseRegex)
            val need = needs
            return Rule { ctx ->
                val spans = main.flatMap { ctx.find(it) }
                when {
                    spans.isEmpty() -> null
                    also.isNotEmpty() && also.none { ctx.has(it) } -> null
                    need != null && !need.met(ctx) -> null
                    else -> spans + also.flatMap { ctx.find(it) }
                }
            }
        }

        private fun Need.met(ctx: RuleContext) = when (this) {
            // A link to the real website of the company the message names doesn't send you anywhere risky.
            Need.LINK -> ctx.hasLink && !OfficialLinks.only(ctx)
            Need.PHONE -> ctx.hasPhone
            Need.CONTACT -> ctx.hasContactRoute
            Need.MONEY -> ctx.hasMoney
        }

        /** A whole-word, literal match on normalised text. Escaped, so it can't backtrack. */
        private fun phraseRegex(phrase: String) = Regex("(?<![a-z0-9])" + Regex.escape(RulePacks.normalizePhrase(phrase)) + "(?![a-z0-9])")
    }
}

/**
 * The pack the engine is using. There is one for the whole process because flag lookups
 * ([RedFlags.get]) and brand checks are global. With no pack, Scout uses its built-in rules only.
 */
object RulePacks {
    const val FORMAT = 1
    private val idPattern = Regex("RS[0-9]{2,3}")
    private val keywordPattern = Regex("[a-z0-9][a-z0-9-]{2,30}")
    private val domainPattern = Regex("([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}")
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    var active: ActivePack = ActivePack.NONE
        private set

    /** Starts using [pack] (or stops using any pack with null). */
    fun install(pack: RulePack?) {
        val next = if (pack == null) ActivePack.NONE else ActivePack.of(check(pack))
        Brands.setExtra(pack?.brands.orEmpty().map { Brand(it.name, it.keywords, it.domains.toSet()) })
        active = next
    }

    /** Reads and checks a pack. Throws [IllegalArgumentException] if anything is off. */
    fun parse(bytes: ByteArray): RulePack {
        val pack = runCatching { json.decodeFromString(RulePack.serializer(), bytes.decodeToString()) }
            .getOrElse { throw IllegalArgumentException("Not a rule pack: ${it.message}") }
        return check(pack)
    }

    internal fun normalizePhrase(phrase: String): String = Normalizer.normalize(phrase).text.trim()

    private fun check(pack: RulePack): RulePack {
        require(pack.format == FORMAT) { "Unknown rule pack format ${pack.format}" }
        require(pack.version >= 1) { "Version must be 1 or more" }
        require(pack.sightings.size <= 50) { "Too many sightings" }
        require(pack.brands.size <= 50) { "Too many brands" }
        require(pack.sightings.map { it.id }.toSet().size == pack.sightings.size) { "Sighting ids repeat" }
        for (s in pack.sightings) {
            require(idPattern.matches(s.id)) { "Bad sighting id ${s.id}" }
            require(s.title.isNotBlank() && s.title.length <= 60) { "${s.id}: title must be 1 to 60 characters" }
            require(s.why.isNotBlank() && s.why.length <= 200) { "${s.id}: why must be 1 to 200 characters" }
            require(s.weight.isFinite() && s.weight in 0.0..3.0) { "${s.id}: weight must be 0 to 3" }
            require(s.phrases.size in 1..40 && s.alsoAny.size <= 40) { "${s.id}: 1 to 40 phrases, at most 40 more" }
            for (p in s.phrases + s.alsoAny) {
                require(normalizePhrase(p).length in 3..80) { "${s.id}: phrase \"$p\" must be 3 to 80 characters" }
            }
        }
        val builtInNames = Brands.builtIn.map { it.name.lowercase() }.toSet()
        require(pack.brands.map { it.name.lowercase() }.toSet().size == pack.brands.size) { "Brand names repeat" }
        for (b in pack.brands) {
            require(b.name.isNotBlank() && b.name.length <= 40) { "Brand name must be 1 to 40 characters" }
            require(b.name.lowercase() !in builtInNames) { "${b.name} is already built in" }
            require(b.keywords.size in 1..10 && b.keywords.all { keywordPattern.matches(it) }) { "${b.name}: bad keywords" }
            require(b.domains.size in 1..10 && b.domains.all { it.length <= 100 && domainPattern.matches(it) }) { "${b.name}: bad domains" }
        }
        return pack
    }
}
