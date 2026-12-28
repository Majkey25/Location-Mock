package com.majkeylab.locationmock

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive

internal suspend fun Lifecycle.refreshWhileVisible(
    startupPending: () -> Boolean = { false },
    refresh: () -> Unit,
) {
    repeatOnLifecycle(Lifecycle.State.CREATED) {
        while (isActive) {
            // A start may finish and then be stopped from the notification before the screen returns.
            if (!currentState.isAtLeast(Lifecycle.State.STARTED) && !startupPending()) {
                currentStateFlow.first { it.isAtLeast(Lifecycle.State.STARTED) }
            }
            refresh()
            delay(500)
        }
    }
}
