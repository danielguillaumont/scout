package io.github.danielguillaumont.scout.ui.screens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.BuildConfig
import io.github.danielguillaumont.scout.CheckTileService
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.data.Settings
import io.github.danielguillaumont.scout.engine.RulePacks
import io.github.danielguillaumont.scout.engine.ScoutEngine
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.SectionTitle
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme

@Composable
fun SettingsScreen(
    settings: Settings,
    onBack: () -> Unit,
    onSimple: (Boolean) -> Unit,
    onKeepText: (Boolean) -> Unit,
    onOfflineLinks: (Boolean) -> Unit = {},
    onWatch: () -> Unit = {},
    onPrivacy: () -> Unit = {},
    linkServer: Boolean = false,
    onPerson: (MyPerson?) -> Unit,
    onDeleteAll: () -> Unit,
    onDesignSystem: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    ScoutScreen(title = stringResource(R.string.home_settings), onBack = onBack) {
        ToggleRow(stringResource(R.string.settings_simple), stringResource(R.string.settings_simple_body), settings.simpleMode, onSimple)
        ToggleRow(stringResource(R.string.settings_keep_text), stringResource(R.string.settings_keep_text_body), settings.keepText, onKeepText)
        if (linkServer) {
            ToggleRow(stringResource(R.string.settings_offline_links), stringResource(R.string.settings_offline_links_body), settings.offlineLinks, onOfflineLinks)
        }

        // On Watch lives here, not on Home: it's opt-in and needs a careful explanation first.
        PaperCard(onClick = onWatch) {
            Text(stringResource(R.string.watch_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (settings.watch.apps.isEmpty()) R.string.watch_settings_off else R.string.watch_settings_on),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        QuickTileCard()

        SectionTitle(stringResource(R.string.settings_person))
        PersonEditor(settings.person, onPerson)

        SectionTitle(stringResource(R.string.settings_privacy))
        Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        LinkButton(stringResource(R.string.privacy_title), onPrivacy)
        SecondaryButton(stringResource(R.string.action_delete_all), { confirmDelete = true }, icon = Icons.Rounded.DeleteForever)

        SectionTitle(stringResource(R.string.settings_about))
        Text(
            RulePacks.active.version.let { rules ->
                if (rules > 0) {
                    stringResource(R.string.settings_version_rules, BuildConfig.VERSION_NAME, ScoutEngine.VERSION, rules)
                } else {
                    stringResource(R.string.settings_version, BuildConfig.VERSION_NAME, ScoutEngine.VERSION)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (BuildConfig.DEBUG) LinkButton(stringResource(R.string.design_title), onDesignSystem)
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.settings_delete_title)) },
            text = { Text(stringResource(R.string.settings_delete_body)) },
            confirmButton = {
                TextButton({
                    confirmDelete = false
                    onDeleteAll()
                }) { Text(stringResource(R.string.action_delete_all)) }
            },
            dismissButton = { TextButton({ confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
fun ToggleRow(title: String, body: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    PaperCard {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = ScoutTheme.dimens.minTouch)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
fun PersonEditor(person: MyPerson?, onSave: (MyPerson?) -> Unit) {
    var name by rememberSaveable(person) { mutableStateOf(person?.name ?: "") }
    var phone by rememberSaveable(person) { mutableStateOf(person?.phone ?: "") }
    PaperCard {
        Text(stringResource(R.string.settings_person_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.settings_person_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            phone,
            { phone = it },
            label = { Text(stringResource(R.string.settings_person_phone)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        val changed = name.trim() != (person?.name ?: "") || phone.trim() != (person?.phone ?: "")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (changed && name.isNotBlank() && phone.count { it.isDigit() } >= 3) {
                LinkButton(stringResource(R.string.action_save), { onSave(MyPerson(name.trim(), phone.trim())) })
            }
            if (person != null) LinkButton(stringResource(R.string.action_remove), { onSave(null) })
        }
    }
}

/** Explains the Quick Settings tile; on Android 13+ the system can add it with one tap. */
@Composable
private fun QuickTileCard() {
    val context = LocalContext.current
    val tileLabel = stringResource(R.string.tile_label)
    PaperCard {
        Text(stringResource(R.string.settings_tile), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.settings_tile_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (Build.VERSION.SDK_INT >= 33) {
            LinkButton(stringResource(R.string.settings_tile_add), {
                val sbm = context.getSystemService(StatusBarManager::class.java)
                sbm?.requestAddTileService(
                    ComponentName(context, CheckTileService::class.java),
                    tileLabel,
                    Icon.createWithResource(context, R.drawable.ic_stat_paw),
                    context.mainExecutor,
                ) { }
            })
        }
    }
}
