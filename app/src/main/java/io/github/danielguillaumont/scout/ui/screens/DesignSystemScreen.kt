package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.ui.components.VerdictCard
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.MonoStyle
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme

/** Debug screen that shows every pose, verdict and type style. Used for screenshots and review. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DesignSystemScreen(modifier: Modifier = Modifier) {
    val d = ScoutTheme.dimens
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(d.screenPadding),
        verticalArrangement = Arrangement.spacedBy(d.itemGap),
    ) {
        Text(stringResource(R.string.design_title), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScoutPose.entries.forEach { pose ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .size(96.dp)
                            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Scout(pose, Modifier.size(88.dp)) }
                    Text(pose.name.lowercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        VerdictCard(Verdict.LIKELY_SCAM, flagCount = 3)
        VerdictCard(Verdict.BE_CAREFUL, flagCount = 1)
        VerdictCard(Verdict.NO_RED_FLAGS, flagCount = 0)
        Spacer(Modifier.height(4.dp))
        Text("Headline in Nunito", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onBackground)
        Text("Body text in Atkinson Hyperlegible Next. Il1 O0 rn m.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground)
        Text("cra-refund-ca.top/claim  Il1 O0", style = MonoStyle, color = MaterialTheme.colorScheme.onBackground)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val c = ScoutTheme.colors
            listOf(
                MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primary, c.furTan, c.patchBrown,
                c.celebrate, c.ink, c.scamFill, c.carefulFill, c.clearFill,
            ).forEach { Swatch(it) }
        }
        Spacer(Modifier.fillMaxWidth().height(40.dp))
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        Modifier
            .width(32.dp)
            .height(32.dp)
            .background(color, RoundedCornerShape(8.dp)),
    )
}
