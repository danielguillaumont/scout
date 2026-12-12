package io.github.danielguillaumont.scout

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Taps through the real app the way the phone checklist in docs/TESTING.md does. Each test starts
 * from a fresh install: the test orchestrator clears the app's data between tests.
 *
 * Every tap also runs Android's Accessibility Test Framework over the whole screen (tap target
 * size, labels for screen readers, text contrast), so an accessibility problem fails the test.
 */
@RunWith(AndroidJUnit4::class)
class AppFlowsTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private val ctx: Context get() = instrumentation.targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun accessibilityChecks() {
        compose.enableAccessibilityChecks(A11y.validator())
    }

    @After
    fun close() {
        scenario?.close()
    }

    // ---------- First run ----------

    @Test
    fun firstRunShowsWelcomeThenHome() {
        launch()
        waitFor(R.string.onboard_1_title)
        tap(R.string.action_skip)
        waitFor(R.string.action_paste_and_check)
        waitFor(R.string.home_empty_recent)
    }

    @Test
    fun firstRunTryItChecksTheSample() {
        launch()
        tap(R.string.action_next)
        tap(R.string.action_next)
        tap(R.string.onboard_try)
        waitFor(R.string.verdict_red_flags)
    }

    // ---------- Checking ----------

    @Test
    fun typedScamIsLikelyScam() {
        typeAndCheck(SCAM)
        waitFor(R.string.verdict_scam)
        waitFor(R.string.verdict_red_flags)
    }

    @Test
    fun typedPrizeTextIsBeCareful() {
        typeAndCheck(CAREFUL)
        waitFor(R.string.verdict_careful)
    }

    @Test
    fun typedFamilyTextHasNoRedFlags() {
        typeAndCheck(CLEAN)
        waitFor(R.string.verdict_clear)
    }

    @Test
    fun aCheckShowsUpInRecentChecks() {
        typeAndCheck(CLEAN)
        waitFor(R.string.verdict_clear)
        tap(R.string.action_done)
        waitFor(R.string.home_recent)
        waitGone(R.string.home_empty_recent)
    }

    @Test
    fun emptyCheckAsksForText() {
        launchHome()
        tap(R.string.action_check_something)
        tap(R.string.action_check_it)
        waitFor(R.string.check_empty_error)
    }

    // ---------- Getting messages in ----------

    @Test
    fun sharedTextOpensTheAnswer() {
        launch(
            Intent(ctx, MainActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, SCAM),
        )
        waitFor(R.string.verdict_scam)
    }

    @Test
    fun selectedTextOpensTheAnswer() {
        launch(
            Intent(ctx, MainActivity::class.java)
                .setAction(Intent.ACTION_PROCESS_TEXT)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_PROCESS_TEXT, CAREFUL),
        )
        waitFor(R.string.verdict_careful)
    }

    @Test
    fun pasteAndCheckReadsTheClipboard() {
        launchHome()
        copy(CAREFUL)
        tap(R.string.action_paste_and_check)
        waitFor(R.string.verdict_careful)
    }

    @Test
    fun quickSettingsTileChecksTheClipboard() {
        launchHome()
        scenario?.close()
        copy(SCAM)
        launch(Intent(ctx, MainActivity::class.java).setAction(CheckTileService.ACTION_CHECK_CLIPBOARD))
        waitFor(R.string.verdict_scam)
    }

    // ---------- The rest ----------

    @Test
    fun settingsOpensThePrivacyPage() {
        launchHome()
        openSettings()
        tap(R.string.privacy_title)
        waitFor(R.string.privacy_messages)
        waitFor(R.string.privacy_history)
    }

    @Test
    fun settingsOpensOnWatch() {
        launchHome()
        openSettings()
        tap(R.string.watch_title)
        waitFor(R.string.watch_step_access)
    }

    @Test
    fun simpleModeShowsOneBigButton() {
        launchHome()
        openSettings()
        tap(R.string.settings_simple)
        Espresso.pressBack()
        waitFor(R.string.greeting_simple)
        waitGone(R.string.action_qr)
    }

    @Test
    fun dailyWalkStarts() {
        launchHome()
        tap(R.string.walk_title)
        waitFor(R.string.walk_question)
    }

    @Test
    fun beenScammedOpensTheHelpSteps() {
        launchHome()
        tap(R.string.action_been_scammed)
        waitFor(R.string.emergency_calm)
    }

    // ---------- Your Pack ----------

    @Test
    fun packOpensFromHomeAndExplainsDebugBuilds() {
        launchHome()
        tap(R.string.pack_title)
        waitFor(R.string.pack_intro)
        // Debug builds have no Firebase, so the screen says so instead of offering pairing.
        waitFor(R.string.pack_unavailable)
    }

    // ---------- Helpers ----------

    private fun launch(intent: Intent? = null) {
        scenario = if (intent == null) ActivityScenario.launch(MainActivity::class.java) else ActivityScenario.launch(intent)
    }

    private fun launchHome() {
        launch()
        tap(R.string.action_skip)
        waitFor(R.string.action_paste_and_check)
    }

    private fun typeAndCheck(text: String) {
        launchHome()
        tap(R.string.action_check_something)
        compose.waitUntil(TIMEOUT) { compose.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput(text)
        tap(R.string.action_check_it)
    }

    private fun openSettings() {
        val label = ctx.getString(R.string.home_settings)
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(label).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription(label).onFirst().performClick()
        waitFor(R.string.settings_simple)
    }

    private fun copy(text: String) {
        instrumentation.runOnMainSync {
            val clipboard = ctx.getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("test", text))
        }
    }

    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun waitFor(@StringRes id: Int) {
        val text = ctx.getString(id)
        runCatching { compose.waitUntil(TIMEOUT) { count(text) > 0 } }
            .onFailure { throw AssertionError("Never saw \"$text\" on screen", it) }
    }

    private fun waitGone(@StringRes id: Int) {
        val text = ctx.getString(id)
        runCatching { compose.waitUntil(TIMEOUT) { count(text) == 0 } }
        assertTrue("Still see \"$text\" on screen", count(text) == 0)
    }

    private fun tap(@StringRes id: Int) {
        waitFor(id)
        val node = compose.onAllNodesWithText(ctx.getString(id)).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 10_000L
        const val SCAM =
            "CRA: You are eligible to receive a tax refund of \$384.20. Claim your deposit here before it expires: https://cra-refund-claim.com"
        const val CAREFUL = "You have won \$5,000 cash! To claim, call 1-877-555-0123."
        const val CLEAN = "Mom: dinner at 6 on Sunday, can you bring the salad? Love you"
    }
}
