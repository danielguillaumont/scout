package io.github.danielguillaumont.scout

import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.integrations.espresso.AccessibilityValidator

/** The accessibility checks the device tests run: the newest checks, the whole screen, warnings too. */
object A11y {
    fun validator(): AccessibilityValidator = AccessibilityValidator()
        .setCheckPreset(AccessibilityCheckPreset.LATEST)
        .setRunChecksFromRootView(true)
        .setThrowExceptionFor(AccessibilityCheckResultType.WARNING)
}
