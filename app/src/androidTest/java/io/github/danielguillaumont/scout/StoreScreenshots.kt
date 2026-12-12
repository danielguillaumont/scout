package io.github.danielguillaumont.scout

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.ui.scout.Scout
import io.github.danielguillaumont.scout.ui.scout.ScoutPose
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Where the store images go on the emulator; the Store screenshots workflow pulls this folder. */
private const val DIR = "/sdcard/Pictures/scout-store"

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()

/** Only when asked: `-Pandroid.testInstrumentationRunnerArguments.storeScreenshots=true`. */
private fun onlyWhenAsked() {
    assumeTrue(InstrumentationRegistry.getArguments().getString("storeScreenshots") == "true")
    shell("mkdir -p $DIR")
}

private fun shell(cmd: String) {
    ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(cmd)).use { it.readBytes() }
}

/**
 * Google Play screenshots, taken on a 1080×1920 emulator (Play rejects anything longer than twice
 * its width). Run by .github/workflows/store-screenshots.yml; captions are in docs/store/LISTING.md.
 */
@RunWith(AndroidJUnit4::class)
class StoreScreenshots {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val ctx get() = instrumentation.targetContext
    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun setUp() = onlyWhenAsked()

    @After
    fun close() {
        scenario?.close()
    }

    @Test
    fun storeScreens() {
        val app = ctx.applicationContext as ScoutApp
        runBlocking {
            app.settings.setOnboarded(true)
            app.settings.setPerson(MyPerson("Priya", "5551234567"))
            // The test build has no link server; without this the link panel would say so.
            app.settings.setOfflineLinks(true)
        }
        // No "copied" popup over the app, and a clean status bar (9:41, full battery and signal).
        shell("device_config put systemui clipboard_overlay_enabled false")
        cleanStatusBar()
        instrumentation.runOnMainSync {
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("sms", SCAM))
        }
        // Android shows a "copied" preview for a few seconds; let it go away before the first shot.
        Thread.sleep(8_000)
        scenario = ActivityScenario.launch(MainActivity::class.java)

        waitFor(R.string.action_paste_and_check)
        shot("1-home")

        tap(R.string.action_paste_and_check)
        waitFor(R.string.verdict_red_flags)
        Thread.sleep(1_500) // let Scout finish growling
        shot("2-verdict")

        scrollTo(ctx.getString(R.string.action_call_name, "Priya"))
        shot("4-call-your-person")

        // "How Scout knows": the real website, the look-alike and the score.
        // The link panel ("Really goes to") with the highlighted message just below it.
        scrollTo("Claim your deposit")
        shot("3-the-link")

        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        tap(R.string.walk_title)
        Thread.sleep(1_000)
        shot("5-daily-walk")

        scenario?.close()
        // The privacy page as most people see it: link following on (the default).
        runBlocking { app.settings.setOfflineLinks(false) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        val settings = ctx.getString(R.string.home_settings)
        compose.waitUntil(TIMEOUT) { compose.onAllNodesWithContentDescription(settings).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodesWithContentDescription(settings).onFirst().performClick()
        tap(R.string.privacy_title)
        waitFor(R.string.privacy_intro)
        shot("6-private-by-design")
    }

    private fun cleanStatusBar() {
        shell("settings put global sysui_demo_allowed 1")
        val demo = "am broadcast -a com.android.systemui.demo -e command"
        shell("$demo enter")
        shell("$demo clock -e hhmm 0941")
        shell("$demo battery -e level 100 -e plugged false")
        shell("$demo network -e wifi show -e level 4 -e fully true -e mobile show -e level 4 -e datatype none")
        shell("$demo notifications -e visible false")
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        Thread.sleep(400)
        shell("screencap -p $DIR/$name.png")
    }

    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun waitFor(@StringRes id: Int) {
        val text = ctx.getString(id)
        compose.waitUntil(TIMEOUT) { count(text) > 0 }
    }

    private fun scrollTo(text: String) {
        compose.waitUntil(TIMEOUT) { count(text) > 0 }
        compose.onAllNodesWithText(text, substring = true).onFirst().performScrollTo()
    }

    private fun tap(@StringRes id: Int) {
        waitFor(id)
        val node = compose.onAllNodesWithText(ctx.getString(id)).onFirst()
        runCatching { node.performScrollTo() }
        node.performClick()
        compose.waitForIdle()
    }

    private companion object {
        const val TIMEOUT = 15_000L
        const val SCAM =
            "CRA FINAL NOTICE: You are eligible to receive a tax refund of \$384.20. Claim your deposit before it expires: https://cra-refund-claim.com"
    }
}

/** The 1024×500 Play feature graphic: Scout growling at a fake CRA text. */
@RunWith(AndroidJUnit4::class)
class FeatureGraphicShot {
    @get:Rule
    val compose = createComposeRule()

    @Before
    fun setUp() = onlyWhenAsked()

    @Test
    fun featureGraphic() {
        compose.setContent {
            val d = LocalDensity.current
            ScoutTheme(darkTheme = false) {
                val c = ScoutTheme.colors
                Row(
                    Modifier
                        .testTag("feature")
                        .size(with(d) { 1024.toDp() }, with(d) { 500.toDp() })
                        .background(MaterialTheme.colorScheme.background)
                        .padding(with(d) { 40.toDp() }),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(with(d) { 32.toDp() }),
                ) {
                    Scout(ScoutPose.GROWL, Modifier.size(with(d) { 360.toDp() }), animate = false)
                    Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                        Text(
                            "Check before you tap.",
                            style = TextStyle(
                                fontSize = with(d) { 48.toSp() },
                                lineHeight = with(d) { 56.toSp() },
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                        Box(Modifier.padding(top = with(d) { 20.toDp() })) {
                            Column(
                                Modifier
                                    .width(with(d) { 520.toDp() })
                                    .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(with(d) { 28.toDp() }))
                                    .padding(with(d) { 24.toDp() }),
                                verticalArrangement = Arrangement.spacedBy(with(d) { 14.toDp() }),
                            ) {
                                Text(
                                    "CRA FINAL NOTICE: claim your \$384.20 refund before it expires: cra-refund-claim.com",
                                    style = TextStyle(
                                        fontSize = with(d) { 26.toSp() },
                                        lineHeight = with(d) { 36.toSp() },
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                )
                                Box(
                                    Modifier
                                        .background(c.scamTint, RoundedCornerShape(with(d) { 14.toDp() }))
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        "Likely scam",
                                        style = TextStyle(
                                            fontSize = with(d) { 28.toSp() },
                                            lineHeight = with(d) { 36.toSp() },
                                            fontWeight = FontWeight.Bold,
                                            color = c.scamText,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        val bitmap = compose.onNodeWithTag("feature").captureToImage().asAndroidBitmap()
        val scaled = if (bitmap.width == 1024 && bitmap.height == 500) bitmap else Bitmap.createScaledBitmap(bitmap, 1024, 500, true)
        val ctx = instrumentation.targetContext
        val file = File(ctx.getExternalFilesDir(null), "feature-graphic.png")
        file.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) }
        shell("cp ${file.absolutePath} $DIR/feature-graphic.png")
    }
}
