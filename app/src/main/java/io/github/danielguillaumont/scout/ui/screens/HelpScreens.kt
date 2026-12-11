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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.help.Happened
import io.github.danielguillaumont.scout.help.Links
import io.github.danielguillaumont.scout.help.Plans
import io.github.danielguillaumont.scout.help.Region
import io.github.danielguillaumont.scout.help.Step
import io.github.danielguillaumont.scout.help.StepAction
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.util.Intents

/**
 * The plan after a verdict: a short checklist with one-tap actions, a way into the emergency flow,
 * and the user's person. Ticks are saved so the user can leave and come back.
 */
@Composable
fun WhatNowScreen(
    verdict: Verdict,
    region: Region,
    done: Set<String>,
    person: MyPerson?,
    message: String?,
    onBack: () -> Unit,
    onRegion: (Region) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onEmergency: () -> Unit,
    onAddPerson: () -> Unit,
    onDone: () -> Unit,
) {
    val steps = Plans.whatNow(verdict, region)
    val scam = verdict == Verdict.LIKELY_SCAM
    ScoutScreen(
        title = stringResource(if (scam) R.string.whatnow_title_scam else R.string.whatnow_title_careful),
        onBack = onBack,
        bottomBar = { PrimaryButton(stringResource(R.string.whatnow_done), onDone) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(if (scam) ScoutPose.POINT else ScoutPose.TILT, Modifier.size(96.dp))
            Text(
                stringResource(if (scam) R.string.whatnow_intro_scam else R.string.whatnow_intro_careful),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
        }
        if (scam) RegionPicker(region, onRegion)
        Progress(steps.count { stepKey(verdict, it) in done }, steps.size)
        steps.forEach { step ->
            val key = stepKey(verdict, step)
            StepCard(step, key in done, onToggle = { onToggle(key, it) }, message = message)
        }
        PersonCard(person, onAddPerson)
        AlreadyCard(onEmergency)
        Spacer(Modifier.height(8.dp))
    }
}

/** "I think I've been scammed": calm, ordered, tailored to what happened. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EmergencyScreen(
    region: Region,
    happened: Set<Happened>,
    done: Set<String>,
    person: MyPerson?,
    onBack: () -> Unit,
    onRegion: (Region) -> Unit,
    onHappened: (Set<Happened>) -> Unit,
    onToggle: (String, Boolean) -> Unit,
    onStartOver: () -> Unit,
    onAddPerson: () -> Unit,
) {
    val steps = Plans.emergency(happened, region)
    ScoutScreen(title = null, onBack = onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Scout(ScoutPose.COMFORT, Modifier.size(140.dp), animate = false)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.emergency_calm),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.emergency_fooled),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        SectionTitle(stringResource(R.string.emergency_pick))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Happened.entries.forEach { h ->
                ChoiceChip(stringResource(h.label), h in happened) { on -> onHappened(if (on) happened + h else happened - h) }
            }
        }
        if (steps.isNotEmpty()) {
            RegionPicker(region, onRegion)
            SectionTitle(stringResource(R.string.emergency_steps))
            Progress(steps.count { "em.${it.key}" in done }, steps.size)
            steps.forEach { step -> StepCard(step, "em.${step.key}" in done, onToggle = { onToggle("em.${step.key}", it) }) }
            if (Plans.lostMoney(happened)) {
                Text(
                    stringResource(R.string.emergency_recovery),
                    style = MaterialTheme.typography.bodyMedium,
                    color = ScoutTheme.colors.carefulText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScoutTheme.colors.carefulTint, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                )
            }
        }
        PersonCard(person, onAddPerson)
        if (steps.isNotEmpty()) {
            LinkButton(stringResource(R.string.emergency_start_over), onStartOver, Modifier.align(Alignment.CenterHorizontally))
        }
        Spacer(Modifier.height(16.dp))
    }
}

private fun stepKey(verdict: Verdict, step: Step) = "${verdict.name}.${step.key}"

@Composable
private fun Progress(done: Int, total: Int) {
    if (total == 0) return
    Text(
        stringResource(R.string.whatnow_progress, done, total),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StepCard(step: Step, done: Boolean, onToggle: (Boolean) -> Unit, message: String? = null) {
    val context = LocalContext.current
    val c = ScoutTheme.colors
    PaperCard {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(value = done, role = Role.Checkbox, onValueChange = onToggle),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier
                    .padding(top = 2.dp)
                    .size(30.dp)
                    .background(if (done) c.clearFill else MaterialTheme.colorScheme.surface, CircleShape)
                    .border(2.dp, if (done) c.clearFill else MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (done) Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.surface, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(step.title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(2.dp))
                Text(stringResource(step.body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (step.actions.isNotEmpty()) {
            Row(Modifier.padding(start = 44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                step.actions.forEach { action ->
                    LinkButton(
                        stringResource(action.label),
                        icon = when (action) {
                            is StepAction.Web -> Icons.Rounded.OpenInNew
                            is StepAction.Dial -> Icons.Rounded.Call
                            StepAction.Text7726 -> Icons.Rounded.Sms
                        },
                        onClick = {
                            when (action) {
                                is StepAction.Web -> Intents.web(context, action.url)
                                is StepAction.Dial -> Intents.dial(context, action.number)
                                StepAction.Text7726 -> Intents.text(context, Links.SPAM, message.orEmpty())
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RegionPicker(region: Region, onRegion: (Region) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.whatnow_region), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChoiceChip(stringResource(R.string.region_ca), region == Region.CA) { if (it) onRegion(Region.CA) }
            ChoiceChip(stringResource(R.string.region_us), region == Region.US) { if (it) onRegion(Region.US) }
        }
    }
}

@Composable
private fun ChoiceChip(text: String, selected: Boolean, onChange: (Boolean) -> Unit) {
    val c = ScoutTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .heightIn(min = ScoutTheme.dimens.minTouch)
            .background(if (selected) c.chipBackground else MaterialTheme.colorScheme.surface, shape)
            .border(1.5.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, shape)
            .toggleable(value = selected, role = Role.Checkbox, onValueChange = onChange)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = if (selected) c.chipText else MaterialTheme.colorScheme.onSurface)
    }
}

/** Call or text the user's person; or a way to add one. */
@Composable
fun PersonCard(person: MyPerson?, onAddPerson: () -> Unit) {
    PaperCard {
        Text(stringResource(R.string.whatnow_person_title), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(stringResource(R.string.whatnow_person_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        if (person == null) {
            SecondaryButton(stringResource(R.string.whatnow_person_add), onAddPerson)
        } else {
            PersonButtons(person)
        }
    }
}

@Composable
fun PersonButtons(person: MyPerson, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val body = stringResource(R.string.person_text_body, person.name)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SecondaryButton(stringResource(R.string.action_call_name, person.name), { Intents.dial(context, person.phone) }, Modifier.weight(1f), icon = Icons.Rounded.Call)
        SecondaryButton(
            stringResource(R.string.action_text_name, person.name),
            { Intents.text(context, person.phone, body) },
            Modifier.weight(1f),
            icon = Icons.AutoMirrored.Rounded.Message,
        )
    }
}

@Composable
private fun AlreadyCard(onEmergency: () -> Unit) {
    val c = ScoutTheme.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.carefulTint, RoundedCornerShape(16.dp))
            .clickable(onClick = onEmergency)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.whatnow_already), style = MaterialTheme.typography.titleMedium, color = c.carefulText)
        Text(stringResource(R.string.whatnow_already_body), style = MaterialTheme.typography.bodyMedium, color = c.carefulText)
        Spacer(Modifier.height(4.dp))
        SecondaryButton(stringResource(R.string.whatnow_already_button), onEmergency)
    }
}
