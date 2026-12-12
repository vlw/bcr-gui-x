package com.github.vlw.bcrgui.player

/**
 * Pure state machine for universal proximity sensor handling across hardware IR sensors
 * and virtual / ultrasonic proximity sensors (Xiaomi/Poco/Redmi Elliptic Labs, Samsung,
 * Realme, Motorola, etc.).
 *
 * Key protections against virtual proximity sensor quirks:
 * 1. Threshold caps at min(maxRange, 3.0f) so sensors reporting maxRange=8/10 with FAR=5
 *    do not falsely register as permanently NEAR.
 * 2. Requires a FAR calibration reading (or silent-HAL timeout) before arming NEAR,
 *    preventing startup ghost-NEAR (0.0) readings or stuck sensors from silencing speaker output.
 * 3. Debounces NEAR readings by [NEAR_DEBOUNCE_MS] so accidental hand waves over the screen
 *    do not hijack speaker playback into the earpiece.
 */
internal class ProximityPolicy(
    private val maxRange: Float,
) {
    private val nearThreshold: Float = when {
        maxRange <= 0f -> 0.001f
        else -> minOf(maxRange, 3.0f)
    }

    var sawAnyEvent: Boolean = false
        private set
    var isArmed: Boolean = false
        private set
    var isNearConfirmed: Boolean = false
        private set

    fun isRawNear(distance: Float): Boolean {
        if (distance.isNaN() || distance < 0f) return false
        return if (maxRange <= 0f) {
            distance == 0f
        } else {
            distance < nearThreshold && distance < maxRange
        }
    }

    /**
     * Processes a sensor reading. Returns the action the service should take.
     */
    fun onReading(distance: Float): Action {
        sawAnyEvent = true
        val rawNear = isRawNear(distance)

        if (!rawNear) {
            isArmed = true
            return if (isNearConfirmed) {
                isNearConfirmed = false
                Action.SwitchToSpeaker
            } else {
                Action.CancelPendingNear
            }
        }

        // Ignore startup ghost-NEAR readings until sensor calibrates with a FAR reading
        if (!isArmed) {
            return Action.Ignore
        }

        return if (isNearConfirmed) {
            Action.Ignore
        } else {
            Action.ScheduleNearConfirmation(NEAR_DEBOUNCE_MS)
        }
    }

    /**
     * Called if a non-compliant Sensor HAL emitted zero events after registration timeout.
     */
    fun onSilentStartupTimeout() {
        if (!sawAnyEvent) {
            isArmed = true
        }
    }

    /**
     * Called when the debounce timer fires while still NEAR.
     */
    fun confirmNear(): Boolean {
        if (!isArmed || isNearConfirmed) return false
        isNearConfirmed = true
        return true
    }

    fun reset() {
        sawAnyEvent = false
        isArmed = false
        isNearConfirmed = false
    }

    sealed interface Action {
        data object Ignore : Action
        data object CancelPendingNear : Action
        data class ScheduleNearConfirmation(val delayMs: Long) : Action
        data object SwitchToSpeaker : Action
    }

    companion object {
        const val SILENT_STARTUP_ARM_MS = 600L
        const val NEAR_DEBOUNCE_MS = 250L
    }
}
