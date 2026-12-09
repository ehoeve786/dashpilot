package com.softwiredtech.dashpilot.api

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import com.softwiredtech.dashpilot.datamodel.dash.CarState
import com.softwiredtech.dashpilot.ui.homeAssistantResultText
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Fires the Home Assistant webhook bound to each new 3-5 finger tap (a change of [CarState.gestureSeq]) and shows
 * the result. [actionFor] gives the binding for a finger count; [active] false skips a state (a replaced session).
 */
suspend fun watchHomeAssistantTaps(
    context: Context,
    messages: Flow<CarState>,
    actionFor: (Int) -> String?,
    active: () -> Boolean = { true },
) = coroutineScope {
    var lastSeq: Int? = null
    var lastFiredAt = 0L
    messages.collect { state ->
        if (!active()) return@collect
        val previous = lastSeq
        lastSeq = state.gestureSeq
        // The first value after connecting is history, not a new tap.
        if (previous == null || state.gestureSeq == previous) return@collect
        val fingers = state.gestureFingers
        if (fingers !in HomeAssistantWebhooks.FINGER_COUNTS) return@collect
        val hookId = HomeAssistantWebhooks.hookIdOf(actionFor(fingers)) ?: return@collect
        // Same 1.5 s lockout the firmware uses between gestures; never queued or retried.
        val now = SystemClock.elapsedRealtime()
        if (now - lastFiredAt < 1500L) return@collect
        lastFiredAt = now
        launch {
            val text = homeAssistantResultText(context, HomeAssistantWebhooks.fire(context, hookId, fingers))
            Handler(Looper.getMainLooper()).post { Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
        }
    }
}
