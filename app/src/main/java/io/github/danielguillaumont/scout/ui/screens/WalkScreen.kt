package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.ui.components.FlagChip
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.Haptic
import io.github.danielguillaumont.scout.ui.theme.Haptics
import io.github.danielguillaumont.scout.ui.theme.Motion
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.walk.Answer
import io.github.danielguillaumont.scout.walk.Biscuits
import io.github.danielguillaumont.scout.walk.Channel
import io.github.danielguillaumont.scout.walk.Scenario

/**
 * The Daily Walk: 5 messages. Answer Scam / Not sure / Real, then point out the red flag words.
 * Puns are welcome here (BRAND.md §5) and nowhere near a real verdict.
 */
@Composable
fun WalkScreen(walk: List<Scenario>, onBack: () -> Unit, onFinish: (earned: Int, spotted: Set<String>) -> Unit) {
    val context = LocalContext.current
    var index by rememberSaveable { mutableIntStateOf(0) }
    var given by rememberSaveable(index) { mutableStateOf<Answer?>(null) }
    var earned by rememberSaveable { mutableIntStateOf(0) }
    val spotted = remember { mutableStateListOf<String>() }
    val found = remember(index) { mutableStateListOf<String>() }
    var revealed by rememberSaveable(index) { mutableStateOf(false) }
    var missTap by remember(index) { mutableStateOf(false) }
    val scenario = walk[index]
    val last = index == walk.lastIndex
    val reduce = remember { Motion.reduceMotion(context) }

    ScoutScreen(
        title = stringResource(R.string.walk_title),
        onBack = onBack,
        bottomBar = {
            if (given == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Answer.entries.forEach { a ->
                        SecondaryButton(
                            stringResource(a.label()),
                            {
                                given = a
                                earned += Biscuits.forAnswer(a, scenario.answer)
                                Haptics.play(context, Haptic.TICK)
                            },
                            Modifier.weight(1f),
                        )
                    }
                }
            } else {
                PrimaryButton(
                    stringResource(if (last) R.string.walk_finish else R.string.walk_next),
                    onClick = {
                        spotted += found
                        if (last) onFinish(earned, spotted.toSet()) else index++
                    },
                )
            }
        },
    ) {
        PawPath(done = index + if (given != null) 1 else 0, total = walk.size)
        val right = given?.let { Biscuits.isRight(it, scenario.answer) }
        val pose = when {
            given == null -> ScoutPose.SNIFF
            scenario.tells.isNotEmpty() && found.size < scenario.tells.size && !revealed -> ScoutPose.POINT
            right == true -> ScoutPose.WAG
            given == Answer.NOT_SURE -> ScoutPose.SIT
            else -> ScoutPose.TILT
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(pose, Modifier.size(84.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.walk_message_count, index + 1, walk.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (given == null) stringResource(R.string.walk_question) else resultLine(given!!, scenario.answer),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        AnimatedContent(
            targetState = index,
            transitionSpec = {
                if (reduce) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (slideInHorizontally(tween(300)) { it / 3 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it / 3 } + fadeOut(tween(200)))
                }
            },
            label = "walk-card",
        ) { i ->
            val s = walk[i]
            MessageCard(
                s,
                found = if (i == index) found.toSet() else emptySet(),
                revealed = i == index && revealed,
                pointing = i == index && given != null && s.tells.isNotEmpty(),
                onTap = { offset ->
                    val t = s.tellAt(offset)
                    if (t == null) {
                        missTap = true
                    } else if (t.flag !in found) {
                        found += t.flag
                        earned += Biscuits.PER_TELL
                        missTap = false
                        Haptics.play(context, Haptic.TICK)
                    }
                },
            )
        }

        if (given != null) {
            if (scenario.tells.isNotEmpty()) {
                val total = scenario.tells.map { it.flag }.toSet().size
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (missTap && found.size < total) stringResource(R.string.walk_not_that) else stringResource(R.string.walk_point),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (!revealed && found.size < total) LinkButton(stringResource(R.string.walk_show_me), { revealed = true })
                }
                Text(
                    stringResource(R.string.walk_found, found.size, total),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val shown = if (revealed) scenario.tells.map { it.flag }.distinct() else found.toList()
                shown.forEach { id ->
                    val flag = RedFlags[id]
                    FlagChip(flag.title, flag.group)
                }
            }
            Text(
                scenario.lesson,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                    .padding(14.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** The recap: Biscuits, streak and any new Field Guide sightings. */
@Composable
fun WalkRecapScreen(
    earned: Int,
    totalBiscuits: Int,
    streakDays: Int,
    fresh: Set<String>,
    spottedCount: Int,
    onGuide: () -> Unit,
    onHome: () -> Unit,
) {
    ScoutScreen(
        title = null,
        onBack = onHome,
        bottomBar = {
            PrimaryButton(stringResource(R.string.walk_back_home), onHome)
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Scout(ScoutPose.PROUD, Modifier.size(160.dp))
            Text(
                stringResource(R.string.walk_recap_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                pluralStringResource(R.plurals.walk_biscuits, earned, earned),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                stringResource(R.string.walk_total_biscuits, totalBiscuits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            StreakRow(streakDays)
        }
        if (fresh.isNotEmpty()) {
            SectionTitle(stringResource(R.string.walk_new_sightings))
            fresh.mapNotNull { runCatching { RedFlags[it] }.getOrNull() }.forEach { FlagChip(it.title, it.group) }
        }
        PaperCard(onClick = onGuide) {
            Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            GuideProgress(spottedCount, RedFlags.all.size)
        }
    }
}

@Composable
private fun MessageCard(s: Scenario, found: Set<String>, revealed: Boolean, pointing: Boolean, onTap: (Int) -> Unit) {
    val c = ScoutTheme.colors
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val text = remember(s, found, revealed) {
        buildAnnotatedString {
            append(s.text)
            s.tellRanges.forEach { (tell, range) ->
                if (tell.flag in found || revealed) {
                    addStyle(SpanStyle(background = c.scamTint, color = c.scamText, fontWeight = FontWeight.Bold), range.first, range.last + 1)
                }
            }
        }
    }
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(s.channel.label()),
                style = MaterialTheme.typography.labelMedium,
                color = c.chipText,
                modifier = Modifier
                    .background(c.chipBackground, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Text(s.from, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            onTextLayout = { layout = it },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .then(
                    if (pointing) {
                        Modifier.pointerInput(s.id) {
                            detectTapGestures { pos -> layout?.let { onTap(it.getOffsetForPosition(pos)) } }
                        }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

@Composable
private fun PawPath(done: Int, total: Int) {
    val c = ScoutTheme.colors
    val desc = stringResource(R.string.walk_message_count, done.coerceAtMost(total), total)
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { contentDescription = desc },
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        repeat(total) { i ->
            Icon(
                Icons.Rounded.Pets,
                contentDescription = null,
                tint = if (i < done) MaterialTheme.colorScheme.primary else c.chipBackground,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

/** Paw prints for the streak: up to 7 shown, with the number. */
@Composable
fun StreakRow(days: Int) {
    val c = ScoutTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(7) { i ->
            Icon(
                Icons.Rounded.Pets,
                contentDescription = null,
                tint = if (i < days.coerceAtMost(7)) MaterialTheme.colorScheme.primary else c.chipBackground,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.size(6.dp))
        Text(
            if (days > 0) pluralStringResource(R.plurals.walk_streak, days, days) else stringResource(R.string.walk_streak_none),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun GuideProgress(spotted: Int, total: Int) {
    val c = ScoutTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.guide_progress, spotted, total), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .background(c.chipBackground, RoundedCornerShape(50)),
        ) {
            if (spotted > 0) {
                Spacer(
                    Modifier
                        .fillMaxWidth(spotted.toFloat() / total)
                        .height(10.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)),
                )
            }
        }
    }
}

@Composable
private fun resultLine(given: Answer, correct: Answer): String = stringResource(
    when {
        Biscuits.isRight(given, correct) -> R.string.walk_right
        given == Answer.NOT_SURE && correct != Answer.REAL -> R.string.walk_careful
        else -> R.string.walk_wrong
    },
) + " " + stringResource(
    when (correct) {
        Answer.SCAM -> R.string.walk_was_scam
        Answer.REAL -> R.string.walk_was_real
        Answer.NOT_SURE -> R.string.walk_was_careful
    },
)

fun Answer.label(): Int = when (this) {
    Answer.SCAM -> R.string.answer_scam
    Answer.NOT_SURE -> R.string.answer_not_sure
    Answer.REAL -> R.string.answer_real
}

fun Channel.label(): Int = when (this) {
    Channel.SMS -> R.string.channel_sms
    Channel.WHATSAPP -> R.string.channel_whatsapp
    Channel.EMAIL -> R.string.channel_email
    Channel.QR -> R.string.channel_qr
    Channel.MARKETPLACE -> R.string.channel_marketplace
}
