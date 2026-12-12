package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.data.CheckEntity
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.data.WalkProgress
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.components.VerdictShapeIcon
import io.github.danielguillaumont.scout.ui.components.verdictStyle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

@Composable
fun HomeScreen(
    recent: List<CheckEntity>,
    onCheck: () -> Unit,
    onPasteAndCheck: () -> Unit,
    onOpenCheck: (Long) -> Unit,
    onSettings: () -> Unit,
    onScreenshot: () -> Unit,
    onQr: () -> Unit,
    onEmergency: () -> Unit,
    person: MyPerson? = null,
    walk: WalkProgress = WalkProgress(),
    today: Long = 0,
    onWalk: () -> Unit = {},
    onGuide: () -> Unit = {},
    onPack: () -> Unit = {},
    extraActions: @Composable () -> Unit = {},
) {
    val simple = ScoutTheme.simple
    ScoutScreen(
        title = null,
        onBack = null,
        actions = {
            IconButton(onClick = onSettings, modifier = Modifier.size(ScoutTheme.dimens.minTouch)) {
                Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.home_settings))
            }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Scout(if (recent.isEmpty()) ScoutPose.SIT else ScoutPose.SIT, Modifier.size(if (simple) 150.dp else 180.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                greeting(simple),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(4.dp))
        if (simple) {
            // BRAND §8 Simple mode: one huge Check button and one Call button. Paste is built in.
            PrimaryButton(stringResource(R.string.action_check_something), onPasteAndCheck, icon = Icons.Rounded.ContentPaste)
            if (person != null) PersonButtons(person)
        } else {
            PrimaryButton(stringResource(R.string.action_paste_and_check), onPasteAndCheck, icon = Icons.Rounded.ContentPaste)
            SecondaryButton(stringResource(R.string.action_check_something), onCheck, icon = Icons.Rounded.Edit)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(stringResource(R.string.action_screenshot), onScreenshot, Modifier.weight(1f), icon = Icons.Rounded.Image)
                SecondaryButton(stringResource(R.string.action_qr), onQr, Modifier.weight(1f), icon = Icons.Rounded.QrCodeScanner)
            }
        }
        extraActions()
        if (!simple) {
            // BRAND §9: the Daily Walk card with the paw-print streak, then the Field Guide strip.
            val walked = walk.streak.walkedToday(today)
            PaperCard(onClick = onWalk) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Scout(if (walked) ScoutPose.WAG else ScoutPose.POINT, Modifier.size(64.dp), animate = false)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.walk_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(
                            stringResource(if (walked) R.string.walk_done_today else R.string.walk_ready),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                StreakRow(walk.streak.shown(today))
            }
            PaperCard(onClick = onGuide) {
                Text(stringResource(R.string.guide_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                GuideProgress(walk.spotted.size, RedFlags.all.size)
            }
            SectionTitle(stringResource(R.string.home_recent))
            if (recent.isEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Scout(ScoutPose.NAP, Modifier.size(56.dp), animate = false)
                    Text(stringResource(R.string.home_empty_recent), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                recent.take(5).forEach { RecentRow(it, onClick = { onOpenCheck(it.id) }) }
            }
        }
        PaperCard(onClick = onPack) {
            Text(stringResource(R.string.pack_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(stringResource(R.string.pack_home_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LinkButton(stringResource(R.string.action_been_scammed), onEmergency, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun RecentRow(check: CheckEntity, onClick: () -> Unit) {
    val verdict = runCatching { Verdict.valueOf(check.verdict) }.getOrDefault(Verdict.BE_CAREFUL)
    val style = verdictStyle(verdict)
    val flags = check.flagIds.split(',').filter { it.isNotBlank() }
    val firstFlag = flags.firstOrNull()?.let { runCatching { RedFlags[it].title }.getOrNull() }
    val subtitle = listOfNotNull(
        check.hosts.split(',').firstOrNull { it.isNotBlank() },
        firstFlag,
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(check.createdAt)),
    ).joinToString(" · ")
    PaperCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            VerdictShapeIcon(style.shape, style.fill, 32.dp)
            Column(Modifier.weight(1f)) {
                Text(stringResource(style.wordRes), style = MaterialTheme.typography.titleMedium, color = style.text)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            if (flags.isNotEmpty()) {
                Text(
                    pluralStringResource(R.plurals.flag_count, flags.size, flags.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = style.text,
                    modifier = Modifier
                        .background(style.tint, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun greeting(simple: Boolean): String {
    if (simple) return stringResource(R.string.greeting_simple)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return stringResource(
        when (hour) {
            in 4..11 -> R.string.greeting_morning
            in 12..17 -> R.string.greeting_afternoon
            else -> R.string.greeting_evening
        },
    )
}
