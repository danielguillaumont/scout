package io.github.danielguillaumont.scout

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import io.github.danielguillaumont.scout.data.CheckSource
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.family.PackNotify
import io.github.danielguillaumont.scout.scan.QrScanner
import io.github.danielguillaumont.scout.ui.CheckState
import io.github.danielguillaumont.scout.ui.ScoutViewModel
import io.github.danielguillaumont.scout.ui.screens.CheckInputScreen
import io.github.danielguillaumont.scout.ui.screens.DesignSystemScreen
import io.github.danielguillaumont.scout.ui.screens.EmergencyScreen
import io.github.danielguillaumont.scout.ui.screens.FieldGuideScreen
import io.github.danielguillaumont.scout.ui.screens.HomeScreen
import io.github.danielguillaumont.scout.ui.screens.OnboardingScreen
import io.github.danielguillaumont.scout.ui.screens.PackScreen
import io.github.danielguillaumont.scout.ui.screens.PrivacyScreen
import io.github.danielguillaumont.scout.ui.screens.SAMPLE_SCAM
import io.github.danielguillaumont.scout.ui.screens.SettingsScreen
import io.github.danielguillaumont.scout.ui.screens.VerdictScreen
import io.github.danielguillaumont.scout.ui.screens.WalkRecapScreen
import io.github.danielguillaumont.scout.ui.screens.WalkScreen
import io.github.danielguillaumont.scout.ui.screens.WatchScreen
import io.github.danielguillaumont.scout.ui.screens.WhatNowScreen
import io.github.danielguillaumont.scout.ui.theme.ScoutTheme
import io.github.danielguillaumont.scout.util.Clipboard
import io.github.danielguillaumont.scout.watch.WatchAlerts
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val CHECK = "check"
    const val VERDICT = "verdict"
    const val SETTINGS = "settings"
    const val DESIGN = "design"
    const val WHAT_NOW = "whatnow/{verdict}"
    const val EMERGENCY = "emergency"
    const val WALK = "walk"
    const val WALK_RECAP = "walk/recap/{earned}"
    const val GUIDE = "guide"
    const val WATCH = "watch"
    const val PRIVACY = "privacy"
    const val PACK = "pack"

    fun walkRecap(earned: Int) = "walk/recap/$earned"

    fun whatNow(verdict: Verdict) = "whatnow/${verdict.name}"
}

/** Something another app handed to Scout through the share sheet. */
sealed interface Incoming {
    data class Text(val text: String) : Incoming

    data class Image(val uri: Uri) : Incoming

    /** The user tapped an On Watch alert. */
    data class Watch(val text: String) : Incoming

    /** The Quick Settings tile: check what was copied, or let the user type if nothing was. */
    data class Copied(val text: String?) : Incoming

    /** A Pack notification. */
    data object Pack : Incoming
}

class MainActivity : ComponentActivity() {
    private val vm: ScoutViewModel by viewModels()
    private val incoming = MutableStateFlow<Incoming?>(null)

    /** Set by the Quick Settings tile; the clipboard can only be read once Scout has focus. */
    private var readClipboardOnFocus = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val s = settings ?: return@setContent
            ScoutTheme(simpleMode = s.simpleMode) {
                Surface(Modifier.fillMaxSize()) {
                    ScoutNav(vm, s.onboarded, incoming)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && readClipboardOnFocus) {
            readClipboardOnFocus = false
            incoming.value = Incoming.Copied(Clipboard.read(this))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                if (intent.type?.startsWith("image/") == true) {
                    val uri = if (Build.VERSION.SDK_INT >= 33) {
                        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_STREAM)
                    }
                    uri?.let { incoming.value = Incoming.Image(it) }
                } else {
                    val text = listOfNotNull(
                        intent.getStringExtra(Intent.EXTRA_SUBJECT),
                        intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString(),
                    ).joinToString("\n").trim()
                    if (text.isNotEmpty()) incoming.value = Incoming.Text(text)
                }
            }
            CheckTileService.ACTION_CHECK_CLIPBOARD -> readClipboardOnFocus = true
            PackNotify.ACTION_OPEN -> incoming.value = Incoming.Pack
            WatchAlerts.ACTION_OPEN -> {
                intent.getStringExtra(WatchAlerts.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { incoming.value = Incoming.Watch(it) }
            }
            Intent.ACTION_PROCESS_TEXT -> {
                intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let {
                    incoming.value = Incoming.Text(it)
                }
            }
        }
    }
}

@Composable
fun ScoutNav(vm: ScoutViewModel, onboarded: Boolean, incoming: MutableStateFlow<Incoming?>) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val recent by vm.recent.collectAsStateWithLifecycle()
    val check by vm.check.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val walk by vm.walk.collectAsStateWithLifecycle()
    val shared by incoming.collectAsStateWithLifecycle()

    LaunchedEffect(shared) {
        when (val s = shared) {
            is Incoming.Text -> {
                vm.check(s.text, CheckSource.SHARE)
                nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                incoming.value = null
            }
            is Incoming.Image -> {
                vm.checkImage(s.uri)
                nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                incoming.value = null
            }
            is Incoming.Copied -> {
                if (s.text == null) {
                    nav.navigate(Routes.CHECK) { launchSingleTop = true }
                } else {
                    vm.check(s.text, CheckSource.PASTE)
                    nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                }
                incoming.value = null
            }
            is Incoming.Watch -> {
                vm.check(s.text, CheckSource.WATCH)
                nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                incoming.value = null
            }
            Incoming.Pack -> {
                nav.navigate(Routes.PACK) { launchSingleTop = true }
                incoming.value = null
            }
            null -> Unit
        }
    }

    val scope = rememberCoroutineScope()
    // The system photo picker: no storage permission, the user picks one picture.
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.checkImage(uri)
            nav.navigate(Routes.VERDICT) { launchSingleTop = true }
        }
    }
    val scanQr: () -> Unit = {
        scope.launch {
            when (val r = QrScanner.scan(context)) {
                is QrScanner.Result.Found -> {
                    vm.checkQr(r.value)
                    nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                }
                is QrScanner.Result.Failed -> {
                    vm.fail(R.string.qr_failed)
                    nav.navigate(Routes.VERDICT) { launchSingleTop = true }
                }
                QrScanner.Result.Cancelled -> Unit
            }
        }
    }

    // Decided once: changing the start destination later would rebuild the graph and reset navigation.
    val start = remember { if (onboarded || shared != null) Routes.HOME else Routes.ONBOARDING }
    NavHost(nav, startDestination = start) {
        composable(Routes.ONBOARDING) {
            OnboardingScreen(
                onTry = {
                    vm.setOnboarded()
                    vm.check(SAMPLE_SCAM, CheckSource.SAMPLE)
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                    nav.navigate(Routes.VERDICT)
                },
                onSkip = {
                    vm.setOnboarded()
                    nav.navigate(Routes.HOME) { popUpTo(Routes.ONBOARDING) { inclusive = true } }
                },
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                recent = recent,
                onCheck = { nav.navigate(Routes.CHECK) },
                onPasteAndCheck = {
                    val text = Clipboard.read(context)
                    if (text == null) {
                        nav.navigate(Routes.CHECK)
                    } else {
                        vm.check(text, CheckSource.PASTE)
                        nav.navigate(Routes.VERDICT)
                    }
                },
                onOpenCheck = { id ->
                    vm.openFromHistory(id)
                    nav.navigate(Routes.VERDICT)
                },
                onSettings = { nav.navigate(Routes.SETTINGS) },
                onScreenshot = { pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onQr = scanQr,
                onEmergency = { nav.navigate(Routes.EMERGENCY) },
                person = settings?.person,
                walk = walk,
                today = vm.today(),
                onWalk = { nav.navigate(Routes.WALK) },
                onGuide = { nav.navigate(Routes.GUIDE) },
                onPack = { nav.navigate(Routes.PACK) },
            )
        }
        composable(Routes.CHECK) {
            CheckInputScreen(onBack = { nav.popBackStack() }, onCheck = { text ->
                vm.check(text, CheckSource.TYPED)
                nav.navigate(Routes.VERDICT) { popUpTo(Routes.HOME) }
            })
        }
        composable(Routes.VERDICT) {
            VerdictScreen(
                state = check,
                onBack = { nav.backHome(vm) },
                onPrimary = { verdict ->
                    if (verdict == Verdict.NO_RED_FLAGS) nav.backHome(vm) else nav.navigate(Routes.whatNow(verdict))
                },
                onStillOff = { nav.navigate(Routes.whatNow(Verdict.BE_CAREFUL)) },
                person = settings?.person,
            )
        }
        composable(Routes.WHAT_NOW) { entry ->
            val s = settings ?: return@composable
            val verdict = entry.arguments?.getString("verdict")?.let { v -> Verdict.entries.firstOrNull { it.name == v } } ?: Verdict.BE_CAREFUL
            val message = (check as? CheckState.Done)?.takeIf { it.hasText && it.image == null }?.analysis?.input
            WhatNowScreen(
                verdict = verdict,
                region = s.regionOrDefault,
                done = s.stepsDone,
                person = s.person,
                message = message,
                onBack = { nav.popBackStack() },
                onRegion = { vm.setRegion(it) },
                onToggle = { key, on -> vm.setStepDone(key, on) },
                onEmergency = { nav.navigate(Routes.EMERGENCY) },
                onAddPerson = { nav.navigate(Routes.SETTINGS) },
                onDone = { nav.backHome(vm) },
            )
        }
        composable(Routes.WALK) {
            val today = remember { vm.todaysWalk() }
            WalkScreen(
                walk = today,
                onBack = { nav.popBackStack() },
                onFinish = { earned, spotted ->
                    vm.finishWalk(earned, spotted)
                    nav.navigate(Routes.walkRecap(earned)) { popUpTo(Routes.HOME) }
                },
            )
        }
        composable(Routes.WALK_RECAP) { entry ->
            val fresh by vm.freshSightings.collectAsStateWithLifecycle()
            WalkRecapScreen(
                earned = entry.arguments?.getString("earned")?.toIntOrNull() ?: 0,
                totalBiscuits = walk.biscuits,
                streakDays = walk.streak.shown(vm.today()),
                fresh = fresh,
                spottedCount = walk.spotted.size,
                onGuide = { nav.navigate(Routes.GUIDE) { popUpTo(Routes.HOME) } },
                onHome = { nav.backHome(vm) },
            )
        }
        composable(Routes.GUIDE) {
            val wild by vm.wildCounts.collectAsStateWithLifecycle()
            FieldGuideScreen(
                spottedCounts = walk.spottedCounts,
                wildCounts = wild,
                scenarios = vm.walkContent.scenarios,
                onBack = { nav.popBackStack() },
            )
        }
        composable(Routes.PRIVACY) {
            val s = settings ?: return@composable
            PrivacyScreen(
                settings = s,
                linkServer = BuildConfig.KENNEL_URL.isNotBlank(),
                ruleUpdates = (context.applicationContext as ScoutApp).rules.enabled,
                onBack = { nav.popBackStack() },
                onOfflineLinks = { vm.setOfflineLinks(it) },
            )
        }
        composable(Routes.WATCH) {
            val s = settings ?: return@composable
            WatchScreen(
                prefs = s.watch,
                onBack = { nav.popBackStack() },
                onApp = { pkg, on -> vm.setWatchApp(pkg, on) },
                onCareful = { vm.setWatchCareful(it) },
                onQuiet = { vm.setWatchQuiet(it) },
            )
        }
        composable(Routes.EMERGENCY) {
            val s = settings ?: return@composable
            EmergencyScreen(
                region = s.regionOrDefault,
                happened = s.happened,
                done = s.stepsDone,
                person = s.person,
                onBack = { nav.popBackStack() },
                onRegion = { vm.setRegion(it) },
                onHappened = { vm.setHappened(it) },
                onToggle = { key, on -> vm.setStepDone(key, on) },
                onStartOver = { vm.resetHelp() },
                onAddPerson = { nav.navigate(Routes.SETTINGS) },
            )
        }
        composable(Routes.SETTINGS) {
            val s = settings ?: return@composable
            SettingsScreen(
                settings = s,
                onBack = { nav.popBackStack() },
                onSimple = { vm.setSimpleMode(it) },
                onKeepText = { vm.setKeepText(it) },
                onOfflineLinks = { vm.setOfflineLinks(it) },
                onWatch = { nav.navigate(Routes.WATCH) },
                onPrivacy = { nav.navigate(Routes.PRIVACY) },
                linkServer = BuildConfig.KENNEL_URL.isNotBlank(),
                onPerson = { vm.setPerson(it) },
                onDeleteAll = { vm.deleteAll() },
                onDesignSystem = { nav.navigate(Routes.DESIGN) },
            )
        }
        composable(Routes.PACK) {
            PackScreen(pack = (context.applicationContext as ScoutApp).pack, onBack = { nav.popBackStack() })
        }
        composable(Routes.DESIGN) {
            Box(Modifier.systemBarsPadding()) { DesignSystemScreen() }
        }
    }
}

private fun NavHostController.backHome(vm: ScoutViewModel) {
    if (!popBackStack(Routes.HOME, inclusive = false)) navigate(Routes.HOME)
    vm.reset()
}
