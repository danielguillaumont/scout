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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface CheckState {
    data object Idle : CheckState
    data class Sniffing(val source: CheckSource) : CheckState
    data class Done(
        val analysis: Analysis,
        val source: CheckSource,
        /** False when opened from history and the text wasn't kept. */
        val hasText: Boolean = true,
        /** The picture the text came from, for screenshots and gallery QR codes. */
        val image: ImageScan? = null,
        /** The raw value of a scanned QR code. */
        val qr: String? = null,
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

    /** The Walk's 60 scenarios, read once from assets. */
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
            val analysis = withContext(Dispatchers.Default) { scout.engine.analyze(text) }
            val keep = scout.settings.settings.first().keepText
            if (source != CheckSource.SAMPLE) scout.checks.save(analysis, source, keep)
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < Motion.SNIFF_MIN_MS) delay(Motion.SNIFF_MIN_MS - elapsed)
            _check.value = CheckState.Done(analysis, source)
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
            val analysis = withContext(Dispatchers.Default) { scout.engine.analyze(scan.text) }
            val keep = scout.settings.settings.first().keepText
            val actualSource = if (scan.qrValues.isNotEmpty() && scan.lines.isEmpty()) CheckSource.QR else source
            scout.checks.save(analysis, actualSource, keep)
            val elapsed = System.currentTimeMillis() - started
            if (elapsed < Motion.SNIFF_MIN_MS) delay(Motion.SNIFF_MIN_MS - elapsed)
            _check.value = CheckState.Done(analysis, actualSource, image = scan, qr = scan.qrValues.firstOrNull())
        }
    }

    /** A QR code from the camera scanner. Checked like a message; never opened automatically. */
    fun checkQr(value: String) {
        _check.value = CheckState.Sniffing(CheckSource.QR)
        viewModelScope.launch {
            val analysis = withContext(Dispatchers.Default) { scout.engine.analyze(value) }
            val keep = scout.settings.settings.first().keepText
            scout.checks.save(analysis, CheckSource.QR, keep)
            delay(Motion.SNIFF_MIN_MS)
            _check.value = CheckState.Done(analysis, CheckSource.QR, qr = value)
        }
    }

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
