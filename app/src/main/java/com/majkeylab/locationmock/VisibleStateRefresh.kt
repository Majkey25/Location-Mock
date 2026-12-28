package com.majkeylab.locationmock

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

internal suspend fun Lifecycle.refreshWhileVisible(refresh: () -> Unit) {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        while (isActive) {
            refresh()
            delay(500)
        }
    }
}
