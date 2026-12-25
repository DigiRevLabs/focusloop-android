package com.digirevlabs.focusloop

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.ceil
import kotlin.math.max

enum class TimerPhase(val label: String, val displayTitle: String) {
    FOCUS("FOCUS", "Focus"),
    SHORT_BREAK("BREAK", "Short Break"),
    LONG_BREAK("REST", "Long Break")
}

data class TimerPreset(
    val id: String,
    val name: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int
) {
    fun durationMillis(phase: TimerPhase): Long = when (phase) {
        TimerPhase.FOCUS -> focusMinutes * 60_000L
        TimerPhase.SHORT_BREAK -> shortBreakMinutes * 60_000L
        TimerPhase.LONG_BREAK -> longBreakMinutes * 60_000L
    }

    val summary: String get() = "$focusMinutes/$shortBreakMinutes"

    companion object {
        val CLASSIC = TimerPreset("classic", "Classic", 25, 5, 15)
        val DEEP = TimerPreset("deep", "Deep", 50, 10, 20)
        val SPRINT = TimerPreset("sprint", "Sprint", 15, 3, 10)
        val ALL = listOf(CLASSIC, DEEP, SPRINT)
    }
}

data class FocusUiState(
    val phase: TimerPhase = TimerPhase.FOCUS,
    val preset: TimerPreset = TimerPreset.CLASSIC,
    val remainingMillis: Long = TimerPreset.CLASSIC.durationMillis(TimerPhase.FOCUS),
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val completedInCycle: Int = 0,
    val todayLoops: Int = 0
) {
    val totalMillis: Long get() = preset.durationMillis(phase)
    val progress: Float get() = ((totalMillis - remainingMillis).toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
    val formattedTime: String
        get() {
            val totalSec = max(0, ceil(remainingMillis / 1000.0).toInt())
            val mins = totalSec / 60
            val secs = totalSec % 60
            return "%02d:%02d".format(mins, secs)
        }
}

class FocusTimerViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val prefs = appContext.getSharedPreferences("focusloop_prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(FocusUiState(todayLoops = loadTodayLoops()))
    val state: StateFlow<FocusUiState> = _state.asStateFlow()

    private var endElapsedRealtime: Long = 0L
    private var tickerJob: Job? = null
    private var lastNotifiedSecond: String = ""

    init {
        TimerForegroundService.onTogglePauseRequested = { toggleStartPause() }
        TimerForegroundService.onResetRequested = { reset() }
    }

    fun toggleStartPause() {
        if (_state.value.isRunning) pause() else start()
    }

    fun start() {
        val current = _state.value
        val remaining = if (current.remainingMillis <= 0L) current.totalMillis else current.remainingMillis
        endElapsedRealtime = SystemClock.elapsedRealtime() + remaining
        _state.update { it.copy(isRunning = true, isPaused = false, remainingMillis = remaining) }
        pushNotification(force = true)
        startTicker()
    }

    fun pause() {
        tickerJob?.cancel()
        val remaining = max(0L, endElapsedRealtime - SystemClock.elapsedRealtime())
        _state.update { it.copy(isRunning = false, isPaused = true, remainingMillis = remaining) }
        pushNotification(force = true)
    }

    fun reset() {
        tickerJob?.cancel()
        _state.update { it.copy(isRunning = false, isPaused = false, remainingMillis = it.totalMillis) }
        lastNotifiedSecond = ""
        runCatching { TimerForegroundService.stop(appContext) }
    }

    fun skip() {
        tickerJob?.cancel()
        advancePhase(completedNaturally = false)
    }

    fun selectPreset(preset: TimerPreset) {
        tickerJob?.cancel()
        _state.update {
            it.copy(
                preset = preset,
                phase = TimerPhase.FOCUS,
                isRunning = false,
                isPaused = false,
                remainingMillis = preset.durationMillis(TimerPhase.FOCUS)
            )
        }
        lastNotifiedSecond = ""
        runCatching { TimerForegroundService.stop(appContext) }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                delay(250L)
                val remaining = endElapsedRealtime - SystemClock.elapsedRealtime()
                if (remaining <= 0L) {
                    advancePhase(completedNaturally = true)
                    break
                } else {
                    _state.update { it.copy(remainingMillis = remaining) }
                    pushNotification(force = false)
                }
            }
        }
    }

    private fun pushNotification(force: Boolean) {
        val s = _state.value
        val formatted = s.formattedTime
        if (!force && formatted == lastNotifiedSecond) return
        lastNotifiedSecond = formatted
        runCatching {
            TimerForegroundService.update(
                context = appContext,
                phaseLabel = s.phase.displayTitle,
                formattedTime = formatted,
                progressPercent = (s.progress * 100f).toInt(),
                isRunning = s.isRunning
            )
        }
    }

    private fun advancePhase(completedNaturally: Boolean) {
        _state.update { current ->
            var loops = current.todayLoops
            var cycle = current.completedInCycle
            val nextPhase = when (current.phase) {
                TimerPhase.FOCUS -> {
                    if (completedNaturally) {
                        loops += 1
                        cycle += 1
                        saveTodayLoops(loops)
                    }
                    if (cycle >= 4) TimerPhase.LONG_BREAK else TimerPhase.SHORT_BREAK
                }
                TimerPhase.SHORT_BREAK -> TimerPhase.FOCUS
                TimerPhase.LONG_BREAK -> {
                    cycle = 0
                    TimerPhase.FOCUS
                }
            }
            current.copy(
                phase = nextPhase,
                isRunning = false,
                isPaused = false,
                completedInCycle = cycle,
                todayLoops = loops,
                remainingMillis = current.preset.durationMillis(nextPhase)
            )
        }
        lastNotifiedSecond = ""
        runCatching { TimerForegroundService.stop(appContext) }
    }

    private fun loadTodayLoops(): Int {
        val today = LocalDate.now().toString()
        val savedDate = prefs.getString("date", null)
        return if (savedDate == today) prefs.getInt("loops", 0) else 0
    }

    private fun saveTodayLoops(loops: Int) {
        prefs.edit()
            .putString("date", LocalDate.now().toString())
            .putInt("loops", loops)
            .apply()
    }

    override fun onCleared() {
        TimerForegroundService.onTogglePauseRequested = null
        TimerForegroundService.onResetRequested = null
        super.onCleared()
    }
}
