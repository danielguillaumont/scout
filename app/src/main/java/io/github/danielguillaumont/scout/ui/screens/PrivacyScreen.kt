package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.data.Settings
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PaperCard
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.util.Intents

/** F11: "What leaves your phone", in plain words, showing the user's current settings. */
@Composable
fun PrivacyScreen(
    settings: Settings,
    linkServer: Boolean,
    onBack: () -> Unit,
    onOfflineLinks: (Boolean) -> Unit,
    ruleUpdates: Boolean = false,
) {
    val context = LocalContext.current
    ScoutScreen(title = stringResource(R.string.privacy_title), onBack = onBack) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Scout(ScoutPose.SIT, Modifier.size(84.dp), animate = false)
            Text(stringResource(R.string.privacy_intro), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        }

        Item(Icons.Rounded.Chat, R.string.privacy_messages, R.string.privacy_never, Tone.GOOD, R.string.privacy_messages_body)

        val linksOn = linkServer && !settings.offlineLinks
        Item(
            Icons.Rounded.Link,
            R.string.privacy_links,
            if (linksOn) R.string.privacy_only_link else R.string.privacy_never,
            if (linksOn) Tone.SOME else Tone.GOOD,
            if (!linkServer) R.string.privacy_links_none else if (linksOn) R.string.privacy_links_on else R.string.privacy_links_off,
        )
        if (linkServer) {
            ToggleRow(stringResource(R.string.settings_offline_links), stringResource(R.string.settings_offline_links_body), settings.offlineLinks, onOfflineLinks)
        }

        Item(Icons.Rounded.Image, R.string.privacy_pictures, R.string.privacy_never, Tone.GOOD, R.string.privacy_pictures_body)
        Item(
            Icons.Rounded.History,
            R.string.privacy_history,
            R.string.privacy_stays,
            Tone.GOOD,
            if (settings.keepText) R.string.privacy_history_text else R.string.privacy_history_body,
        )
        Item(Icons.Rounded.VolumeUp, R.string.privacy_voice, R.string.privacy_your_phone, Tone.GOOD, R.string.privacy_voice_body)
        Item(Icons.Rounded.Groups, R.string.privacy_pack, R.string.privacy_pack_status, Tone.SOME, R.string.privacy_pack_body)
        if (ruleUpdates) {
            Item(Icons.Rounded.Update, R.string.privacy_rules, R.string.privacy_rules_status, Tone.GOOD, R.string.privacy_rules_body)
        }

        Text(stringResource(R.string.privacy_no_tracking), style = MaterialTheme.typography.titleMedium)
        LinkButton(stringResource(R.string.privacy_policy), { Intents.web(context, POLICY_URL) })
    }
}

const val POLICY_URL = "https://github.com/danielguillaumont/scout/blob/main/PRIVACY.md"

private enum class Tone { GOOD, SOME, NEUTRAL }

@Composable
private fun Item(icon: ImageVector, title: Int, status: Int, tone: Tone, body: Int) {
    val c = ScoutTheme.colors
    val (bg, fg) = when (tone) {
        Tone.GOOD -> c.clearTint to c.clearText
        Tone.SOME -> c.carefulTint to c.carefulText
        Tone.NEUTRAL -> c.chipBackground to c.chipText
    }
    PaperCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = c.chipText)
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                stringResource(status),
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                modifier = Modifier
                    .background(bg, RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        Column(Modifier.padding(start = 36.dp)) {
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
