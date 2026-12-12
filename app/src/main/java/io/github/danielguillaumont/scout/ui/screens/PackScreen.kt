package io.github.danielguillaumont.scout.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.family.FeedItem
import io.github.danielguillaumont.scout.family.PackManager
import io.github.danielguillaumont.scout.family.PackProblem
import io.github.danielguillaumont.scout.family.QrCode
import io.github.danielguillaumont.scout.pack.Invite
import io.github.danielguillaumont.scout.pack.Member
import io.github.danielguillaumont.scout.scan.QrScanner
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/**
 * Your Pack (F8 phase B): people who look out for each other. Pairing is by QR code in person,
 * both sides agree, either side can leave, and alerts never contain a message.
 */
@Composable
fun PackScreen(pack: PackManager, onBack: () -> Unit) {
    val ui by pack.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<Int?>(null) }
    var showing by remember { mutableStateOf<Invite?>(null) }
    var scanned by remember { mutableStateOf<Invite?>(null) }
    var leaving by remember { mutableStateOf<Member?>(null) }

    LaunchedEffect(Unit) { pack.load() }

    // Guardians need notifications to hear about alerts (Android 13+ asks).
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun run(block: suspend () -> Int?) {
        if (busy) return
        busy = true
        problem = null
        scope.launch {
            problem = runCatching { block() }.getOrElse { R.string.pack_problem_network }
            busy = false
        }
    }

    ScoutScreen(title = stringResource(R.string.pack_title), onBack = onBack) {
        Text(stringResource(R.string.pack_intro), style = MaterialTheme.typography.bodyLarge)

        if (!pack.available) {
            PaperCard { Text(stringResource(R.string.pack_unavailable), style = MaterialTheme.typography.bodyMedium) }
            return@ScoutScreen
        }
        if (!ui.loaded) return@ScoutScreen

        if (ui.myName.isBlank()) {
            NameEditor(onSave = { name -> scope.launch { pack.setMyName(name) } })
            return@ScoutScreen
        }

        problem?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }

        SectionTitle(stringResource(R.string.pack_guardians))
        Text(stringResource(R.string.pack_guardians_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ui.guardians.forEach { m -> MemberCard(m, onLeave = { leaving = m }) }
        SecondaryButton(
            stringResource(R.string.pack_scan),
            {
                scope.launch {
                    when (val r = QrScanner.scan(context)) {
                        is QrScanner.Result.Found -> {
                            val invite = pack.readInvite(r.value)
                            if (invite == null) problem = R.string.pack_problem_code else scanned = invite
                        }
                        is QrScanner.Result.Failed -> problem = R.string.qr_failed
                        QrScanner.Result.Cancelled -> Unit
                    }
                }
            },
            icon = Icons.Rounded.QrCodeScanner,
        )

        SectionTitle(stringResource(R.string.pack_watching))
        Text(stringResource(R.string.pack_watching_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ui.protected.forEach { m ->
            MemberCard(
                m,
                onLeave = { leaving = m },
                onAgree = { run { pack.approve(m.id)?.let { R.string.pack_problem_network } } },
            )
        }
        SecondaryButton(
            stringResource(R.string.pack_show_code),
            {
                if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                run {
                    val invite = pack.createInvite()
                    showing = invite
                    if (invite == null) R.string.pack_problem_network else null
                }
            },
            icon = Icons.Rounded.QrCode2,
        )

        if (ui.feed.isNotEmpty()) {
            SectionTitle(stringResource(R.string.pack_feed))
            ui.feed.forEach { FeedCard(it) }
        }
        LinkButton(stringResource(R.string.pack_my_name, ui.myName), { scope.launch { pack.setMyName("") } })
    }

    showing?.let { invite ->
        val image = remember(invite) { QrCode.render(invite.encode()) }
        AlertDialog(
            onDismissRequest = { showing = null },
            title = { Text(stringResource(R.string.pack_code_title)) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Image(
                        image,
                        contentDescription = stringResource(R.string.pack_code_title),
                        modifier = Modifier
                            .size(240.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .testTag("pack_qr"),
                    )
                    Text(stringResource(R.string.pack_code_body), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = { TextButton({ showing = null }) { Text(stringResource(R.string.action_done)) } },
        )
    }

    scanned?.let { invite ->
        AlertDialog(
            onDismissRequest = { scanned = null },
            title = { Text(stringResource(R.string.pack_consent_title, invite.name)) },
            text = { Text(stringResource(R.string.pack_consent_body, invite.name)) },
            confirmButton = {
                TextButton({
                    scanned = null
                    run {
                        when (pack.accept(invite)) {
                            null -> null
                            PackProblem.ALREADY_IN_PACK -> R.string.pack_problem_already
                            PackProblem.PACK_FULL -> R.string.pack_problem_full
                            PackProblem.NOT_SCOUT_CODE -> R.string.pack_problem_code
                            PackProblem.NO_NETWORK -> R.string.pack_problem_network
                        }
                    }
                }) { Text(stringResource(R.string.pack_consent_yes, invite.name)) }
            },
            dismissButton = { TextButton({ scanned = null }) { Text(stringResource(R.string.action_not_now)) } },
        )
    }

    leaving?.let { m ->
        AlertDialog(
            onDismissRequest = { leaving = null },
            title = { Text(stringResource(if (m.status == Member.Status.ASKING) R.string.pack_decline_title else R.string.pack_leave_title, m.name)) },
            text = { Text(stringResource(R.string.pack_leave_body, m.name)) },
            confirmButton = {
                TextButton({
                    leaving = null
                    run {
                        pack.leave(m.id)
                        null
                    }
                }) { Text(stringResource(if (m.status == Member.Status.ASKING) R.string.pack_decline else R.string.pack_leave)) }
            },
            dismissButton = { TextButton({ leaving = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun NameEditor(onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    PaperCard {
        Text(stringResource(R.string.pack_name_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.pack_name_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(40) },
            label = { Text(stringResource(R.string.pack_name_label)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pack_name"),
        )
        PrimaryButton(stringResource(R.string.action_save), { if (name.isNotBlank()) onSave(name) }, icon = Icons.Rounded.GroupAdd)
    }
}

@Composable
private fun MemberCard(m: Member, onLeave: () -> Unit, onAgree: (() -> Unit)? = null) {
    PaperCard(Modifier.semantics { contentDescription = "member ${m.name}" }) {
        Text(m.name, style = MaterialTheme.typography.titleMedium)
        val status = when {
            m.status == Member.Status.WAITING -> stringResource(R.string.pack_status_waiting, m.name)
            m.status == Member.Status.ASKING -> stringResource(R.string.pack_status_asking, m.name)
            m.kind == Member.Kind.GUARDIAN -> stringResource(R.string.pack_status_guardian)
            else -> stringResource(R.string.pack_status_protected)
        }
        Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (m.status == Member.Status.ASKING && onAgree != null) {
                TextButton(onAgree) { Text(stringResource(R.string.pack_agree)) }
                TextButton(onLeave) { Text(stringResource(R.string.pack_decline)) }
            } else {
                TextButton(onLeave) { Text(stringResource(R.string.pack_leave)) }
            }
        }
    }
}

@Composable
private fun FeedCard(item: FeedItem) {
    val why = item.flags.take(3).mapNotNull { id -> runCatching { RedFlags[id].title }.getOrNull() }.joinToString(", ")
    val time = remember(item.at) { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.at)) }
    PaperCard {
        Text(
            stringResource(if (item.sent) R.string.pack_feed_sent else R.string.pack_feed_got, item.name),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(stringResource(R.string.pack_feed_line, why.ifEmpty { "-" }, item.source), style = MaterialTheme.typography.bodyMedium)
        Text(time, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
    }
}
