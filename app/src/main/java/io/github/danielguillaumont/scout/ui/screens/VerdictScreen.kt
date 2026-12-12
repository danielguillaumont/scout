package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.engine.Analysis
import io.github.danielguillaumont.scout.engine.FlagHit
import io.github.danielguillaumont.scout.engine.LinkReport
import io.github.danielguillaumont.scout.engine.ServerFlags
import io.github.danielguillaumont.scout.engine.ServerReport
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.engine.links.PublicSuffixes
import io.github.danielguillaumont.scout.ui.CheckState
import io.github.danielguillaumont.scout.ui.ServerCheck
import io.github.danielguillaumont.scout.ui.components.HighlightedMessage
import io.github.danielguillaumont.scout.ui.components.HoldButton
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.ScreenshotView
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.components.VerdictCard
import io.github.danielguillaumont.scout.ui.components.icon
import io.github.danielguillaumont.scout.ui.components.label
import io.github.danielguillaumont.scout.ui.components.verdictStyle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.Haptics
import io.github.danielguillaumont.scout.ui.theme.MonoStyle
import io.github.danielguillaumont.scout.ui.theme.Motion
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.util.Intents
import io.github.danielguillaumont.scout.util.Speaker
import kotlin.math.roundToInt

@Composable
fun VerdictScreen(
    state: CheckState,
    onBack: () -> Unit,
    onPrimary: (Verdict) -> Unit,
    onStillOff: () -> Unit,
    person: MyPerson? = null,
    footer: @Composable () -> Unit = {},
) {
    when (state) {
        is CheckState.Sniffing -> SniffingView(onBack, following = state.following)
        CheckState.Idle -> SniffingView(onBack)
        is CheckState.Done -> VerdictView(state, onBack, onPrimary, onStillOff, person, footer)
        is CheckState.Failed -> FailedView(state, onBack)
    }
}

@Composable
private fun FailedView(state: CheckState.Failed, onBack: () -> Unit) {
    ScoutScreen(
        title = null,
        onBack = onBack,
        bottomBar = { PrimaryButton(stringResource(R.string.action_back), onBack) },
    ) {
        Column(Modifier.fillMaxWidth().padding(top = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Scout(ScoutPose.TILT, Modifier.size(180.dp))
            Spacer(Modifier.height(12.dp))
            Text(
                stringResource(state.messageRes),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.image_try_paste),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SniffingView(onBack: () -> Unit, following: Boolean = false) {
    ScoutScreen(title = null, onBack = onBack) {
        Box(Modifier.fillMaxWidth().padding(top = 80.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Scout(ScoutPose.SNIFF, Modifier.size(200.dp))
                Spacer(Modifier.height(12.dp))
                Text(
                    stringResource(R.string.sniffing),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (following) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        stringResource(R.string.following_link),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun VerdictView(
    state: CheckState.Done,
    onBack: () -> Unit,
    onPrimary: (Verdict) -> Unit,
    onStillOff: () -> Unit,
    person: MyPerson?,
    footer: @Composable () -> Unit,
) {
    val a = state.analysis
    val context = LocalContext.current
    val style = verdictStyle(a.verdict)
    val reduce = remember { Motion.reduceMotion(context) }
    var shown by remember { mutableStateOf(reduce) }
    LaunchedEffect(a) {
        Haptics.play(context, style.haptic)
        shown = true
    }
    val speaker = remember { Speaker(context) }
    var speaking by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    val spoken = spokenSummary(a)

    ScoutScreen(
        title = null,
        onBack = onBack,
        bottomBar = {
            PrimaryButton(stringResource(style.primaryActionRes), onClick = { onPrimary(a.verdict) })
            if (a.verdict == Verdict.NO_RED_FLAGS) {
                LinkButton(stringResource(R.string.action_still_off), onStillOff, Modifier.align(Alignment.CenterHorizontally))
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(style.pose, Modifier.size(if (ScoutTheme.simple) 110.dp else 130.dp))
            Column(Modifier.weight(1f)) {
                LinkButton(
                    if (speaking) stringResource(R.string.action_stop_reading) else stringResource(R.string.action_read_aloud),
                    icon = if (speaking) Icons.Rounded.StopCircle else Icons.AutoMirrored.Rounded.VolumeUp,
                    onClick = {
                        if (speaking) speaker.stop() else speaker.speak(spoken)
                        speaking = !speaking
                    },
                )
            }
        }
        AnimatedVisibility(
            visible = shown,
            enter = if (reduce) fadeIn(tween(Motion.REDUCED_MS)) else slideInVertically(tween(Motion.VERDICT_SLIDE_MS)) { it / 3 } + fadeIn(tween(Motion.VERDICT_SLIDE_MS)),
        ) {
            VerdictCard(a.verdict, a.hits.size, Modifier.semantics { liveRegion = LiveRegionMode.Assertive })
        }

        (a.overrideReason ?: a.capReason)?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onBackground)
        }

        if (a.hits.isNotEmpty()) {
            SectionTitle(stringResource(R.string.verdict_red_flags))
            a.hits.forEachIndexed { i, hit -> FlagCard(hit, i, shown, reduce) }
        } else {
            Text(stringResource(R.string.verdict_no_flags_detail), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        }

        // BRAND §9: the main action, then "Call my person", for anything that isn't clear.
        if (person != null && a.verdict != Verdict.NO_RED_FLAGS) PersonButtons(person)

        state.image?.let { scan ->
            SectionTitle(stringResource(R.string.verdict_the_screenshot))
            val spans = a.hits.flatMap { h -> h.spans.map { it.start to it.end } }
            ScreenshotView(scan, spans, style.fill)
        }

        if (a.links.isNotEmpty()) {
            SectionTitle(
                if (state.qr != null) stringResource(R.string.qr_goes_to) else pluralStringResource(R.plurals.verdict_the_link, a.links.size),
            )
            val shown = a.hits.mapNotNull { it.evidence }.toSet()
            val reports = (state.server as? ServerCheck.Done)?.reports.orEmpty()
            a.links.take(3).forEach { link ->
                LinkPanel(link, shown, reports.firstOrNull { it.url == link.url }, unavailable = state.server == ServerCheck.Unavailable)
            }
        } else if (state.qr != null) {
            SectionTitle(stringResource(R.string.qr_says))
            PaperCard { Text(state.qr, style = MonoStyle) }
        }

        // A QR link is never opened for you. If you really want it, hold the button.
        val qrLink = state.qr?.let { q -> a.links.firstOrNull { q.contains(it.host) } }
        if (qrLink != null) {
            val context = LocalContext.current
            HoldButton(stringResource(R.string.qr_open_anyway), onConfirmed = { Intents.web(context, qrLink.url) })
            Text(stringResource(R.string.qr_hold_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (state.hasText && a.input.isNotBlank() && state.image == null && state.qr == null) {
            SectionTitle(stringResource(R.string.verdict_the_message))
            PaperCard {
                HighlightedMessage(a, background = style.tint, textColor = style.text)
            }
        }

        footer()

        if (!ScoutTheme.simple && state.hasText) HowScoutKnows(a)

        Text(
            stringResource(R.string.verdict_never_safe_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun FlagCard(hit: FlagHit, index: Int, shown: Boolean, reduce: Boolean) {
    val c = ScoutTheme.colors
    AnimatedVisibility(
        visible = shown,
        enter = if (reduce) {
            fadeIn(tween(Motion.REDUCED_MS))
        } else {
            fadeIn(tween(Motion.VERDICT_SLIDE_MS, delayMillis = Motion.VERDICT_SLIDE_MS + index * Motion.FLAG_STAGGER_MS)) +
                slideInVertically(tween(Motion.VERDICT_SLIDE_MS, delayMillis = Motion.VERDICT_SLIDE_MS + index * Motion.FLAG_STAGGER_MS)) { it / 4 }
        },
    ) {
        PaperCard {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier
                        .size(40.dp)
                        .background(c.chipBackground, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(hit.flag.group.icon(), contentDescription = null, tint = c.chipText, modifier = Modifier.size(22.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(hit.flag.group.label(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(hit.flag.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(hit.flag.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    hit.evidence?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HowScoutKnows(a: Analysis) {
    var open by rememberSaveable { mutableStateOf(false) }
    PaperCard(onClick = { open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Flag, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.action_how_scout_knows), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
        }
        if (open) {
            KnowsRow(stringResource(R.string.knows_score), "${(a.score * 100).roundToInt()} / 100")
            Text(stringResource(R.string.knows_links), style = MaterialTheme.typography.labelLarge)
            if (a.links.isEmpty()) {
                Text(stringResource(R.string.knows_no_links), style = MaterialTheme.typography.bodyMedium)
            } else {
                a.links.forEach { LinkRow(it) }
            }
            Text(
                stringResource(R.string.knows_version, a.engineVersion) + " · " + a.flagIds.joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun KnowsRow(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LinkRow(link: LinkReport) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(link.url, style = MonoStyle, maxLines = 3)
        Text(stringResource(R.string.knows_real_site), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(link.registrableDomain.ifBlank { link.host }, style = MonoStyle.copy(fontWeight = FontWeight.SemiBold))
        link.notes.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun spokenSummary(a: Analysis): String {
    val style = verdictStyle(a.verdict)
    val word = stringResource(style.wordRes)
    val flavour = if (a.verdict == Verdict.LIKELY_SCAM) {
        pluralStringResource(R.plurals.verdict_scam_flavour, a.hits.size, a.hits.size)
    } else {
        stringResource(style.flavourRes)
    }
    val flags = a.hits.take(4).joinToString(" ") { "${it.flag.title}. ${it.flag.why}" }
    return "$word. $flavour $flags"
}

/**
 * Where a link really goes. The registrable domain is the part someone actually bought, so it is
 * shown big; everything before it can be made up. Links are never clickable here.
 */
@Composable
fun LinkPanel(link: LinkReport, alreadyShown: Set<String> = emptySet(), report: ServerReport? = null, unavailable: Boolean = false) {
    val serverFlagged = report != null && ServerFlags.of(report).isNotEmpty()
    val flagged = link.flagIds.isNotEmpty() || serverFlagged
    val c = ScoutTheme.colors
    val border = if (flagged) c.scamFill else MaterialTheme.colorScheme.outline
    Column(
        Modifier
            .fillMaxWidth()
            .border(if (flagged) 2.dp else 1.dp, border, RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(20.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(stringResource(R.string.link_goes_to), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            link.registrableDomain.ifBlank { link.host },
            style = MonoStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = MaterialTheme.typography.titleLarge.fontSize),
            color = if (flagged) c.scamText else MaterialTheme.colorScheme.onSurface,
        )
        Text(link.url, style = MonoStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3)
        link.notes.filter { it !in alreadyShown }.forEach { note ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("•", style = MaterialTheme.typography.bodyMedium)
                Text(note, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (report != null) {
            ServerFindings(link, report, serverFlagged)
        } else if (unavailable) {
            Text(stringResource(R.string.link_server_unavailable), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (flagged) {
            Text(stringResource(R.string.link_dont_open), style = MaterialTheme.typography.labelLarge, color = c.scamText)
        }
    }
}

/** What kennel saw when it followed the link: where it really goes, the path, the site's age, the page. */
@Composable
private fun ServerFindings(link: LinkReport, report: ServerReport, flagged: Boolean) {
    val c = ScoutTheme.colors
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Spacer(Modifier.height(4.dp))
    Text(stringResource(R.string.link_followed), style = MaterialTheme.typography.labelMedium, color = muted)
    when {
        report.blocked != null -> Text(report.blocked!!, style = MaterialTheme.typography.bodyMedium)
        report.error != null -> Text(report.error!!, style = MaterialTheme.typography.bodyMedium)
        else -> {
            val finalHost = report.finalUrl?.let { hostOf(it) }
            val finalSite = finalHost?.let { PublicSuffixes.registrableDomain(it) }
            if (finalSite != null && finalSite != link.registrableDomain) {
                Text(stringResource(R.string.link_really_goes), style = MaterialTheme.typography.labelMedium, color = muted)
                Text(
                    finalSite,
                    style = MonoStyle.copy(fontWeight = FontWeight.SemiBold, fontSize = MaterialTheme.typography.titleLarge.fontSize),
                    color = if (flagged) c.scamText else MaterialTheme.colorScheme.onSurface,
                )
            }
            val path = report.hops.mapNotNull { hostOf(it.url) }.distinct()
            if (path.size > 1) {
                Text(
                    stringResource(R.string.link_path, path.joinToString(" → ")),
                    style = MonoStyle.copy(fontSize = MaterialTheme.typography.bodySmall.fontSize),
                    color = muted,
                )
            }
            report.domainAgeDays?.let { days ->
                val text = if (days < 365) {
                    pluralStringResource(R.plurals.link_age_days, days, days)
                } else {
                    pluralStringResource(R.plurals.link_age_years, days / 365, days / 365)
                }
                Bullet(text)
            }
            report.page?.title?.let { Bullet(stringResource(R.string.link_page_title, it)) }
            if (report.page?.asksPassword == true) Bullet(stringResource(R.string.link_asks_password))
            if (report.page?.asksCard == true) Bullet(stringResource(R.string.link_asks_card))
        }
    }
}

@Composable
private fun Bullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun hostOf(url: String): String? = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull()
