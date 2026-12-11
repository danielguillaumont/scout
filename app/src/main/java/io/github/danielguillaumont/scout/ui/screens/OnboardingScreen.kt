package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.ui.components.SecondaryButton
import io.github.danielguillaumont.scout.ui.components.VerdictShapeIcon
import io.github.danielguillaumont.scout.ui.components.verdictStyle
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose

/** A sample scam for "Try it now". Clearly fake: the link uses the reserved .example TLD. */
const val SAMPLE_SCAM =
    "CRA: You have a tax refund of \$612.40 waiting. Claim it within 24 hours or it will be cancelled: " +
        "https://cra-refund-canada.example/claim"

@Composable
fun OnboardingScreen(onTry: () -> Unit, onSkip: () -> Unit) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val last = 2
    ScoutScreen(
        title = null,
        onBack = if (page > 0) ({ page-- }) else null,
        actions = { if (page < last) LinkButton(stringResource(R.string.action_skip), onSkip) },
        bottomBar = {
            if (page < last) {
                PrimaryButton(stringResource(R.string.action_next), { page++ })
            } else {
                PrimaryButton(stringResource(R.string.onboard_try), onTry)
                SecondaryButton(stringResource(R.string.onboard_later), onSkip)
            }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Spacer(Modifier.height(16.dp))
            when (page) {
                0 -> {
                    Scout(ScoutPose.WAG, Modifier.size(200.dp))
                    Title(stringResource(R.string.onboard_1_title))
                    Body(stringResource(R.string.onboard_1_body))
                }
                1 -> {
                    Scout(ScoutPose.SNIFF, Modifier.size(200.dp))
                    Title(stringResource(R.string.onboard_2_title))
                    Body(stringResource(R.string.onboard_2_body))
                }
                else -> {
                    Scout(ScoutPose.POINT, Modifier.size(160.dp))
                    Title(stringResource(R.string.onboard_3_title))
                    Verdict.entries.forEach { v ->
                        val s = verdictStyle(v)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            VerdictShapeIcon(s.shape, s.fill, 40.dp)
                            Column {
                                Text(stringResource(s.wordRes), style = MaterialTheme.typography.titleLarge, color = s.text)
                                Text(stringResource(s.flavourRes), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    Body(stringResource(R.string.onboard_3_body))
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) = Text(
    text,
    style = MaterialTheme.typography.headlineLarge,
    color = MaterialTheme.colorScheme.onBackground,
    textAlign = TextAlign.Center,
    modifier = Modifier.semantics { heading() },
)

@Composable
private fun Body(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodyLarge,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center,
)
