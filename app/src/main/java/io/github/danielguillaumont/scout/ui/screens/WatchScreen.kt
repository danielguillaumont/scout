package io.github.danielguillaumont.scout.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ScoutApp
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.watch.Alert
import io.github.danielguillaumont.scout.watch.WatchAlerts
import io.github.danielguillaumont.scout.watch.WatchApps
import io.github.danielguillaumont.scout.watch.WatchPrefs
import io.github.danielguillaumont.scout.watch.WatchService

/**
 * On Watch setup (BRAND §10): Scout in the Alert pose, a plain explanation (Play's "prominent
 * disclosure"), the system switch, the alert permission, then the per-app checklist.
 */
@Composable
fun WatchScreen(
    prefs: WatchPrefs,
    onBack: () -> Unit,
    onApp: (String, Boolean) -> Unit,
    onCareful: (Boolean) -> Unit,
    onQuiet: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(WatchService.hasAccess(context)) }
    var canAlert by remember { mutableStateOf(WatchAlerts.canPost(context)) }
    LifecycleResumeEffect(Unit) {
        // Coming back from system settings: see what the user switched on.
        access = WatchService.hasAccess(context)
        canAlert = WatchAlerts.canPost(context)
        onPauseOrDispose { }
    }
    val askAlerts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canAlert = it }
    val installed = remember { WatchApps.known.filter { isInstalled(context, it.pkg) } }
    val on = access && canAlert && prefs.apps.isNotEmpty()

    ScoutScreen(title = stringResource(R.string.watch_title), onBack = onBack) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(ScoutPose.ALERT, Modifier.size(96.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.watch_tagline), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                Text(
                    stringResource(if (on) R.string.watch_status_on else R.string.watch_status_off),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (on) ScoutTheme.colors.clearText else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // The disclosure: what Scout reads, where it goes, what it keeps.
        PaperCard {
            Text(stringResource(R.string.watch_what_title), style = MaterialTheme.typography.titleMedium)
            Bulleted(stringResource(R.string.watch_what_1))
            Bulleted(stringResource(R.string.watch_what_2))
            Bulleted(stringResource(R.string.watch_what_3))
            Bulleted(stringResource(R.string.watch_what_4))
        }

        SectionTitle(stringResource(R.string.watch_step_access))
        if (access) {
            Done(stringResource(R.string.watch_access_on))
        } else {
            PrimaryButton(stringResource(R.string.watch_access_button), { openAccessSettings(context) }, icon = Icons.Rounded.Visibility)
            Text(stringResource(R.string.watch_restricted_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (Build.VERSION.SDK_INT >= 33) {
            SectionTitle(stringResource(R.string.watch_step_alerts))
            if (canAlert) {
                Done(stringResource(R.string.watch_alerts_on))
            } else {
                SecondaryButton(stringResource(R.string.watch_alerts_button), { askAlerts.launch(Manifest.permission.POST_NOTIFICATIONS) }, icon = Icons.Rounded.NotificationsActive)
            }
        }

        SectionTitle(stringResource(R.string.watch_step_apps))
        if (installed.isEmpty()) {
            Text(stringResource(R.string.watch_no_apps), style = MaterialTheme.typography.bodyMedium)
        }
        PaperCard {
            installed.forEach { app ->
                val checked = app.pkg in prefs.apps
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = ScoutTheme.dimens.minTouch)
                        .toggleable(value = checked, role = Role.Checkbox) { onApp(app.pkg, it) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = checked, onCheckedChange = null)
                    Text(app.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                }
            }
        }

        ToggleRow(stringResource(R.string.watch_careful), stringResource(R.string.watch_careful_body), prefs.careful, onCareful)
        ToggleRow(stringResource(R.string.watch_quiet), stringResource(R.string.watch_quiet_body), prefs.quietNight, onQuiet)

        if (canAlert) {
            LinkButton(stringResource(R.string.watch_test), { WatchAlerts.post(context, sampleAlert(context)) })
        }
        if (access) {
            LinkButton(stringResource(R.string.watch_turn_off), { openAccessSettings(context) })
        }
    }
}

@Composable
private fun Bulleted(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = MaterialTheme.typography.bodyMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun Done(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ScoutTheme.colors.clearFill)
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun isInstalled(context: Context, pkg: String): Boolean = try {
    context.packageManager.getApplicationInfo(pkg, 0)
    true
} catch (e: PackageManager.NameNotFoundException) {
    false
}

private fun openAccessSettings(context: Context) {
    val detail = if (Build.VERSION.SDK_INT >= 30) {
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
            .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, WatchService.component(context).flattenToString())
    } else {
        null
    }
    val list = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    runCatching { context.startActivity(detail ?: list) }.onFailure { runCatching { context.startActivity(list) } }
}

/** "This is what an alert looks like." A made-up message, checked by the real engine; nothing real is read. */
private fun sampleAlert(context: Context): Alert {
    val text = "CRA: You owe \$1,240 in back taxes. Pay today with Apple gift cards or police will be sent to your home."
    val a = (context.applicationContext as ScoutApp).engine.analyze(text)
    return Alert(
        pkg = context.packageName,
        appLabel = "Messages",
        sender = "+1 555 0100",
        verdict = a.verdict,
        flagTitles = a.hits.take(2).map { it.flag.title },
        silent = false,
        text = text,
    )
}
