package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QuestionMark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Group
import io.github.danielguillaumont.scout.engine.RedFlag
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.components.icon
import io.github.danielguillaumont.scout.ui.components.label
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.walk.Scenario

/**
 * Scout's Field Guide: 52 badges in the 4 P's. A badge unlocks when the user points it out on a
 * walk, and gets a gold edge once a real check finds it ("spotted in the wild").
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FieldGuideScreen(
    spottedCounts: Map<String, Int>,
    wildCounts: Map<String, Int>,
    scenarios: List<Scenario>,
    onBack: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val spotted = spottedCounts.keys
    ScoutScreen(title = stringResource(R.string.guide_title), onBack = onBack) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(if (spotted.isEmpty()) ScoutPose.SIT else ScoutPose.PROUD, Modifier.size(84.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.guide_intro), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                GuideProgress(spotted.size, RedFlags.all.size)
            }
        }
        for (group in Group.entries) {
            val flags = RedFlags.all.filter { it.group == group }
            SectionTitle("${group.label()} · ${flags.count { it.id in spotted }}/${flags.size}")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                maxItemsInEachRow = 3,
            ) {
                flags.forEach { f ->
                    Badge(f, unlocked = f.id in spotted, wild = f.id in spotted && (wildCounts[f.id] ?: 0) > 0, modifier = Modifier.weight(1f)) { open = f.id }
                }
                // Keep the last row's badges the same size.
                repeat((3 - flags.size % 3) % 3) { Spacer(Modifier.weight(1f)) }
            }
        }
        Text(stringResource(R.string.guide_wild_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
    }

    open?.let { id ->
        val flag = RedFlags[id]
        val unlocked = id in spotted
        val example = scenarios.firstNotNullOfOrNull { s -> s.tells.firstOrNull { it.flag == id }?.let { s to it.phrase } }
        AlertDialog(
            onDismissRequest = { open = null },
            confirmButton = { TextButton(onClick = { open = null }) { Text(stringResource(R.string.action_close)) } },
            icon = { Icon(if (unlocked) flag.group.icon() else Icons.Rounded.QuestionMark, contentDescription = null) },
            title = { Text(if (unlocked) flag.title else stringResource(R.string.guide_locked_short), textAlign = TextAlign.Center) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(flag.group.label(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!unlocked) {
                        Text(stringResource(R.string.guide_locked), style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text(flag.why, style = MaterialTheme.typography.bodyLarge)
                        example?.let { (s, phrase) ->
                            Text(stringResource(R.string.guide_example), style = MaterialTheme.typography.titleSmall)
                            Text("“$phrase”", style = MaterialTheme.typography.bodyLarge, color = ScoutTheme.colors.scamText)
                            Text(s.lesson, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val walks = spottedCounts[id] ?: 0
                        Text(pluralStringResource(R.plurals.guide_walk_count, walks, walks), style = MaterialTheme.typography.labelLarge)
                        val wild = wildCounts[id] ?: 0
                        if (wild > 0) Text(pluralStringResource(R.plurals.guide_wild_count, wild, wild), style = MaterialTheme.typography.labelLarge)
                    }
                }
            },
        )
    }
}

@Composable
private fun Badge(flag: RedFlag, unlocked: Boolean, wild: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = ScoutTheme.colors
    val shape = RoundedCornerShape(16.dp)
    val desc = if (unlocked) flag.title else stringResource(R.string.guide_locked_short)
    Column(
        modifier
            .aspectRatio(0.9f)
            .background(if (unlocked) MaterialTheme.colorScheme.surface else c.chipBackground.copy(alpha = 0.5f), shape)
            .border(if (wild) 3.dp else 1.dp, if (wild) c.tagGold else MaterialTheme.colorScheme.outline, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = desc }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .background(if (unlocked) c.chipBackground else MaterialTheme.colorScheme.surface, RoundedCornerShape(50)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (unlocked) flag.group.icon() else Icons.Rounded.QuestionMark,
                contentDescription = null,
                tint = if (unlocked) c.chipText else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            if (unlocked) flag.title else "?",
            style = MaterialTheme.typography.labelMedium,
            color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 3,
        )
    }
}
