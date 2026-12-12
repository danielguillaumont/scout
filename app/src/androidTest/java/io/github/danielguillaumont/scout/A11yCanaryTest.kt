package io.github.danielguillaumont.scout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Proves the accessibility checks in AppFlowsTest really run: a tiny, unlabelled button must fail. */
@RunWith(AndroidJUnit4::class)
class A11yCanaryTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aTinyUnlabelledButtonFails() {
        compose.setContent { Box(Modifier.size(12.dp).testTag("tiny").clickable { }) }
        compose.enableAccessibilityChecks(A11y.validator())
        val failure = runCatching { compose.onNodeWithTag("tiny").performClick() }.exceptionOrNull()
        assertTrue("the checks let a 12 dp unlabelled button through", failure != null && "ccessib" in failure.javaClass.name + failure.message)
    }
}
