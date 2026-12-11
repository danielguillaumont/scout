package io.github.danielguillaumont.scout.ui.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ui.components.LinkButton
import io.github.danielguillaumont.scout.ui.components.PrimaryButton
import io.github.danielguillaumont.scout.ui.components.ScoutScreen
import io.github.danielguillaumont.scout.util.Clipboard

@Composable
fun CheckInputScreen(onBack: () -> Unit, onCheck: (String) -> Unit) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    ScoutScreen(
        title = stringResource(R.string.check_title),
        onBack = onBack,
        bottomBar = {
            PrimaryButton(stringResource(R.string.action_check_it), icon = Icons.Rounded.Search, onClick = {
                if (text.isBlank()) error = true else onCheck(text)
            })
        },
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                error = false
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp)
                .focusRequester(focus),
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text(stringResource(R.string.check_hint), style = MaterialTheme.typography.bodyLarge) },
            isError = error,
            supportingText = if (error) {
                { Text(stringResource(R.string.check_empty_error)) }
            } else {
                null
            },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            ),
        )
        LinkButton(stringResource(R.string.action_paste), icon = Icons.Rounded.ContentPaste, onClick = {
            Clipboard.read(context)?.let {
                text = it
                error = false
            }
        })
    }
}
