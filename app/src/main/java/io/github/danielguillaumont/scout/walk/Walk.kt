package io.github.danielguillaumont.scout.walk

import java.time.LocalDate
import java.time.temporal.IsoFields
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Where a Walk message came from. Decides how the card looks. */
@Serializable
enum class Channel { SMS, WHATSAPP, EMAIL, QR, MARKETPLACE }

/** The three answers in the Walk. "Not sure" is never punished: being careful is a good habit. */
@Serializable
enum class Answer { SCAM, NOT_SURE, REAL }

@Serializable
data class Tell(val flag: String, val phrase: String)

@Serializable
data class Scenario(
    val id: String,
    val channel: Channel,
    val from: String,
    val text: String,
    val answer: Answer,
    val tells: List<Tell> = emptyList(),
    val lesson: String = "",
) {
    /** Where each tell sits in [text]. A phrase is found once, at its first match. */
    val tellRanges: List<Pair<Tell, IntRange>> by lazy {
        tells.mapNotNull { t ->
            val i = text.indexOf(t.phrase)
            if (i < 0) null else t to (i until i + t.phrase.length)
        }
    }

    fun tellAt(offset: Int): Tell? = tellRanges.firstOrNull { offset in it.second }?.first
}

@Serializable
data class WalkContent(val version: Int, val scenarios: List<Scenario>) {
    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(text: String): WalkContent = json.decodeFromString(serializer(), text)
    }
}

/** Biscuits, the Walk's points. */
object Biscuits {
    const val RIGHT = 10
    const val CAREFUL = 5
    const val PER_TELL = 2

    /** "Not sure" on a scam earns half: it's the safe instinct. Wrong answers earn nothing, never lose anything. */
    fun forAnswer(given: Answer, correct: Answer): Int = when {
        given == correct -> RIGHT
        given == Answer.NOT_SURE && correct != Answer.REAL -> CAREFUL
        else -> 0
    }

    /** "Not sure" on a careful message is right; "Scam" on it is close enough to count. */
    fun isRight(given: Answer, correct: Answer): Boolean =
        given == correct || (correct == Answer.NOT_SURE && given == Answer.SCAM)
}

object DailyWalk {
    const val SIZE = 5

    /**
     * Today's 5 messages. The same on every phone for a given day, different each day, with one
     * from each channel where possible and at least one real message, so the answer isn't always "scam".
     */
    fun pick(all: List<Scenario>, epochDay: Long): List<Scenario> {
        if (all.size <= SIZE) return all
        val rnd = java.util.Random(epochDay * 1_000_003L + 17)
        val shuffled = all.shuffled(rnd)
        val picked = mutableListOf<Scenario>()
        for (ch in Channel.entries.shuffled(rnd)) {
            shuffled.firstOrNull { it.channel == ch && it !in picked }?.let { picked += it }
        }
        if (picked.none { it.answer == Answer.REAL }) {
            val real = shuffled.first { it.answer == Answer.REAL }
            val replaceAt = picked.indexOfFirst { it.channel == real.channel }.takeIf { it >= 0 } ?: picked.lastIndex
            picked[replaceAt] = real
        }
        for (s in shuffled) {
            if (picked.size >= SIZE) break
            if (s !in picked) picked += s
        }
        return picked.take(SIZE).shuffled(rnd)
    }
}

/** The walk streak. One rest day a week (a missed day) doesn't break it. */
data class Streak(val days: Int = 0, val lastDay: Long = Long.MIN_VALUE, val restWeek: Int = -1) {
    fun walkedToday(today: Long) = lastDay == today

    /** Is the streak still alive today, before walking? */
    fun alive(today: Long): Boolean = when {
        days == 0 -> false
        today - lastDay <= 1 -> true
        today - lastDay == 2L -> restWeek != weekOf(today - 1)
        else -> false
    }

    fun afterWalk(today: Long): Streak = when {
        lastDay == today -> this
        today - lastDay == 1L -> copy(days = days + 1, lastDay = today)
        today - lastDay == 2L && restWeek != weekOf(today - 1) && days > 0 ->
            copy(days = days + 1, lastDay = today, restWeek = weekOf(today - 1))
        else -> Streak(days = 1, lastDay = today, restWeek = restWeek)
    }

    /** What to show today: the streak if it's alive, else 0. */
    fun shown(today: Long) = if (alive(today) || walkedToday(today)) days else 0

    companion object {
        fun weekOf(epochDay: Long): Int {
            val d = LocalDate.ofEpochDay(epochDay)
            return d.get(IsoFields.WEEK_BASED_YEAR) * 100 + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
        }
    }
}
