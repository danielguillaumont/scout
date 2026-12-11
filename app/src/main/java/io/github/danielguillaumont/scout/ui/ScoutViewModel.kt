package io.github.danielguillaumont.scout.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.danielguillaumont.scout.ScoutApp
import io.github.danielguillaumont.scout.data.CheckEntity
import io.github.danielguillaumont.scout.data.CheckSource
import io.github.danielguillaumont.scout.data.MyPerson
import io.github.danielguillaumont.scout.data.Settings
import io.github.danielguillaumont.scout.engine.Analysis
import io.github.danielguillaumont.scout.engine.FlagHit
import io.github.danielguillaumont.scout.engine.RedFlags
import io.github.danielguillaumont.scout.engine.Verdict
import io.github.danielguillaumont.scout.ui.theme.Motion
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
    ) : CheckState
}

class ScoutViewModel(app: Application) : AndroidViewModel(app) {
    private val scout = app as ScoutApp

    val settings: StateFlow<Settings?> = scout.settings.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val recent: StateFlow<List<CheckEntity>> = scout.checks.recent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
    fun setPerson(person: MyPerson?) = viewModelScope.launch { scout.settings.setPerson(person) }

    fun deleteAll() = viewModelScope.launch { lastDeleted = scout.checks.deleteAll() }
    fun undoDelete() = viewModelScope.launch {
        if (lastDeleted.isNotEmpty()) scout.checks.restore(lastDeleted.map { it.copy(id = 0) })
        lastDeleted = emptyList()
    }
}
