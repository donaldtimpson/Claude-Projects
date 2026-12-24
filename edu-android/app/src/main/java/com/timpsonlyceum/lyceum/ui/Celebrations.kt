package com.timpsonlyceum.lyceum.ui

import com.timpsonlyceum.lyceum.model.Badge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Freshly unlocked badges waiting to be shown — the state half of iOS
 * `Celebrations` (Sources/Views/Celebrations.swift). Every write that answers
 * with newly unlocked badges calls [celebrate]: the write queue's online submit
 * (lecture watched, quiz attempt, drill session, review grade), review finish,
 * and course review cleared. The toast composable observes [current] and draws
 * it; nothing in here is UI.
 *
 * A new celebration replaces the one on screen and restarts the 6 s auto-dismiss,
 * as on iOS.
 */
object Celebrations {
    private const val AUTO_DISMISS_MS = 6_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var dismissJob: Job? = null

    private val _current = MutableStateFlow<List<Badge>>(emptyList())
    val current: StateFlow<List<Badge>> = _current.asStateFlow()

    /** Safe to call from any thread (writes land on IO). */
    @Synchronized
    fun celebrate(badges: List<Badge>) {
        if (badges.isEmpty()) return
        _current.value = badges
        dismissJob?.cancel()
        dismissJob = scope.launch {
            // Capture mode (debug, --ez still true) keeps it up longer, so both apps' toasts can be caught together.
            delay(if (com.timpsonlyceum.lyceum.net.DebugOverrides.still) 120_000L else AUTO_DISMISS_MS)
            dismiss()
        }
    }

    fun dismiss() {
        _current.value = emptyList()
    }
}
