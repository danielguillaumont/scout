package io.github.danielguillaumont.scout.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.danielguillaumont.scout.R
import io.github.danielguillaumont.scout.ScoutApp
import io.github.danielguillaumont.scout.data.CheckEntity
import io.github.danielguillaumont.scout.data.CheckSource
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.data.Settings
import io.github.danielguillaumont.scout.data.WalkProgress
import io.github.danielguillaumont.scout.engine.Analysis
import io.github.danielguillaumont.scout.engine.FlagHit
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.ServerReport
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.help.Happened
import io.github.danielguillaumont.scout.help.Region
import io.github.danielguillaumont.scout.scan.ImageScan
import io.github.danielguillaumont.scout.scan.ImageScanner
import io.github.danielguillaumont.scout.ui.theme.Motion
import io.github.danielguillaumont.scout.walk.DailyWalk
import io.github.danielguillaumont.scout.walk.Scenario
import io.github.danielguillaumont.scout.walk.WalkContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Whether `kennel` followed the links for this check (F7). */
sealed interface ServerCheck {
    /** No links, the user chose "Check without opening links", or there is no server in this build. */
    data object Off : ServerCheck

    data class Done(val reports: List<ServerReport>) : ServerCheck

    /** The server didn't answer in time; the verdict is from the phone alone. */
    data object Unavailable : ServerCheck
}

sealed interface CheckState {
    data object Idle : CheckState
    data class Sniffing(val source: CheckSource, val following: Boolean = false) : CheckState
    data class Done(
        val analysis: Analysis,
        val source: CheckSource,
        /** False when opened from history and the text wasn't kept. */
        val hasText: Boolean = true,
        /** The picture the text came from, for screenshots and gallery QR codes. */
        val image: ImageScan? = null,
        /** The raw value of a scanned QR code. */
        val qr: String? = null,
        val server: ServerCheck = ServerCheck.Off,
    ) : CheckState

    /** Scout couldn't read the input. [messageRes] says why in plain words. */
    data class Failed(val messageRes: Int) : CheckState
}

class ScoutViewModel(app: Application) : AndroidViewModel(app) {
    private val scout = app as ScoutApp

    val settings: StateFlow<Settings?> = scout.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val recent: StateFlow<List<CheckEntity>> = scout.checks.recent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val walk: StateFlow<WalkProgress> = scout.settings.walk
        .stateIn(viewModelScope, SharingStarted.Eagerly, WalkProgress())

    val wildCounts: StateFlow<Map<String, Int>> = scout.checks.wildCounts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** The Walk's scenarios (70), read once from assets. */
    val walkContent: WalkContent by lazy {
        getApplication<Application>().assets.open("walk/scenarios.json").bufferedReader().use { WalkContent.parse(it.readText()) }
    }

    fun today(): Long = java.time.LocalDate.now().toEpochDay()

    fun todaysWalk(): List<Scenario> = DailyWalk.pick(walkContent.scenarios, today())

    private val _freshSightings = MutableStateFlow<Set<String>>(emptySet())

    /** Flags spotted for the first time in the walk that just ended, for the recap. */
    val freshSightings: StateFlow<Set<String>> = _freshSightings

    fun finishWalk(earned: Int, spotted: Collection<String>) = viewModelScope.launch {
        _freshSightings.value = scout.settings.finishWalk(today(), earned, spotted)
    }

    private val _check = MutableStateFlow<CheckState>(CheckState.Idle)
    val check: StateFlow<CheckState> = _check.asStateFlow()

    private var lastDeleted: List<CheckEntity> = emptyList()

    /** Runs the engine, keeps Scout sniffing for at least [Motion.SNIFF_MIN_MS], saves to history. */
    fun check(text: String, source: CheckSource) {
        if (text.isBlank()) return
        _check.value = CheckState.Sniffing(source)
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val offline = withContext(Dispatchers.Default) { scout.engine.analyze(text) }
            // Samples have made-up links: never send them to the server.
            val (analysis, server) = if (source == CheckSource.SAMPLE) offline to ServerCheck.Off else followLinks(text, offline, source)
            val keep = scout.settings.settings.first().keepText
            if (source != CheckSource.SAMPLE) {
                scout.checks.save(analysis, source, keep)
                tellPack(analysis)
            }
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < Motion.SNIFF_MIN_MS) delay(Motion.SNIFF_MIN_MS - elapsed)
            _check.value = CheckState.Done(analysis, source, server = server)
        }
    }

    /** A screenshot or photo: read it on the phone, then check what it says. */
    fun checkImage(uri: Uri, source: CheckSource = CheckSource.SCREENSHOT) {
        _check.value = CheckState.Sniffing(source)
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val scan = runCatching { ImageScanner.scan(getApplication(), uri) }.getOrNull()
            if (scan == null || scan.isEmpty) {
                _check.value = CheckState.Failed(if (scan == null) R.string.image_failed else R.string.image_no_text)
                return@launch
            }
            val actualSource = if (scan.qrValues.isNotEmpty() && scan.lines.isEmpty()) CheckSource.QR else source
            val offline = withContext(Dispatchers.Default) { scout.engine.analyze(scan.text) }
            val (analysis, server) = followLinks(scan.text, offline, actualSource)
            val keep = scout.settings.settings.first().keepText
            scout.checks.save(analysis, actualSource, keep)
            tellPack(analysis)
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < Motion.SNIFF_MIN_MS) delay(Motion.SNIFF_MIN_MS - elapsed)
            _check.value = CheckState.Done(analysis, actualSource, image = scan, qr = scan.qrValues.firstOrNull(), server = server)
        }
    }

    /** A QR code from the camera scanner. Checked like a message; never opened automatically. */
    fun checkQr(value: String) {
        _check.value = CheckState.Sniffing(CheckSource.QR)
        viewModelScope.launch {
            val started = System.currentTimeMillis()
            val offline = withContext(Dispatchers.Default) { scout.engine.analyze(value) }
            val (analysis, server) = followLinks(value, offline, CheckSource.QR)
            val keep = scout.settings.settings.first().keepText
            scout.checks.save(analysis, CheckSource.QR, keep)
            tellPack(analysis)
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < Motion.SNIFF_MIN_MS) delay(Motion.SNIFF_MIN_MS - elapsed)
            _check.value = CheckState.Done(analysis, CheckSource.QR, qr = value, server = server)
        }
    }

    /**
     * Asks kennel to follow up to 3 links, waiting at most [SERVER_BUDGET_MS]. Requests run outside
     * the timed block, so a slow server can't hold the verdict past the budget; links that answered
     * in time still count. Only links are sent, never the message.
     */
    private suspend fun followLinks(text: String, offline: Analysis, source: CheckSource): Pair<Analysis, ServerCheck> {
        if (offline.links.isEmpty() || !scout.kennel.enabled) return offline to ServerCheck.Off
        if (scout.settings.settings.first().offlineLinks) return offline to ServerCheck.Off
        _check.value = CheckState.Sniffing(source, following = true)
        val calls = offline.links.distinctBy { it.url }.take(3).map { link -> viewModelScope.async { scout.kennel.inspect(link.url) } }
        withTimeoutOrNull(SERVER_BUDGET_MS) { calls.awaitAll() }
        val reports = calls.filter { it.isCompleted && !it.isCancelled }.mapNotNull { it.await() }
        if (reports.isEmpty()) return offline to ServerCheck.Unavailable
        val analysis = withContext(Dispatchers.Default) { scout.engine.analyze(text, reports) }
        return analysis to ServerCheck.Done(reports)
    }

    /** Your Pack: a likely scam is shared with the people looking out for this person (red flags only). */
    private fun tellPack(analysis: Analysis) {
        if (analysis.verdict != Verdict.LIKELY_SCAM) return
        scout.applicationScope.launch { scout.pack.onVerdict(analysis.verdict, analysis.hits.map { it.flag.id }, "Scout") }
    }

    fun setOfflineLinks(on: Boolean) = viewModelScope.launch { scout.settings.setOfflineLinks(on) }
    fun setWatchApp(pkg: String, on: Boolean) = viewModelScope.launch { scout.settings.setWatchApp(pkg, on) }
    fun setWatchCareful(on: Boolean) = viewModelScope.launch { scout.settings.setWatchCareful(on) }
    fun setWatchQuiet(on: Boolean) = viewModelScope.launch { scout.settings.setWatchQuiet(on) }

    fun fail(messageRes: Int) {
        _check.value = CheckState.Failed(messageRes)
    }

    fun openFromHistory(id: Long) {
        viewModelScope.launch {
            val e = scout.checks.byId(id) ?: return@launch
            val source = runCatching { CheckSource.valueOf(e.source) }.getOrDefault(CheckSource.PASTE)
            if (e.text != null) {
                val a = withContext(Dispatchers.Default) { scout.engine.analyze(e.text) }
                _check.value = CheckState.Done(a, source)
            } else {
                val hits = e.flagIds.split(',').filter { it.isNotBlank() }.mapNotNull { id ->
                    runCatching { FlagHit(RedFlags[id]) }.getOrNull()
                }
                val a = Analysis(
                    input = "",
                    verdict = Verdict.valueOf(e.verdict),
                    score = e.score,
                    hits = hits,
                    links = emptyList(),
                    engineVersion = "",
                )
                _check.value = CheckState.Done(a, source, hasText = false)
            }
        }
    }

    fun reset() {
        _check.value = CheckState.Idle
    }

    fun setOnboarded() = viewModelScope.launch { scout.settings.setOnboarded(true) }
    fun setSimpleMode(on: Boolean) = viewModelScope.launch { scout.settings.setSimpleMode(on) }
    fun setKeepText(on: Boolean) = viewModelScope.launch { scout.settings.setKeepText(on) }
    fun setBark(on: Boolean) = viewModelScope.launch { scout.settings.setBark(on) }
    fun setRegion(region: Region) = viewModelScope.launch { scout.settings.setRegion(region) }

    fun setHappened(happened: Set<Happened>) = viewModelScope.launch { scout.settings.setHappened(happened) }

    fun setStepDone(key: String, done: Boolean) = viewModelScope.launch { scout.settings.setStepDone(key, done) }

    fun resetHelp() = viewModelScope.launch { scout.settings.resetHelp() }

    fun setPerson(person: MyPerson?) = viewModelScope.launch { scout.settings.setPerson(person) }

    fun deleteAll() = viewModelScope.launch { lastDeleted = scout.checks.deleteAll() }
    fun undoDelete() = viewModelScope.launch {
        if (lastDeleted.isNotEmpty()) scout.checks.restore(lastDeleted.map { it.copy(id = 0) })
        lastDeleted = emptyList()
    }
}

/** How long a check waits for kennel before showing what the phone found on its own. */
const val SERVER_BUDGET_MS = 6_000L
