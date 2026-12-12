package com.github.vlw.bcrgui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProximityPolicyTest {

    @Test
    fun standardSensorTransitionsFarToNearWithDebounceAndBackToSpeaker() {
        val policy = ProximityPolicy(maxRange = 5.0f)

        // Initial FAR arms the policy
        assertEquals(ProximityPolicy.Action.CancelPendingNear, policy.onReading(5.0f))
        assertTrue(policy.isArmed)
        assertFalse(policy.isNearConfirmed)

        // Raising phone to ear schedules debounce confirmation
        assertEquals(
            ProximityPolicy.Action.ScheduleNearConfirmation(ProximityPolicy.NEAR_DEBOUNCE_MS),
            policy.onReading(0.0f),
        )
        assertTrue(policy.confirmNear())
        assertTrue(policy.isNearConfirmed)

        // Lowering phone immediately switches back to speaker
        assertEquals(ProximityPolicy.Action.SwitchToSpeaker, policy.onReading(5.0f))
        assertFalse(policy.isNearConfirmed)
    }

    @Test
    fun virtualSensorStartupGhostNearIsIgnoredUntilCalibrated() {
        val policy = ProximityPolicy(maxRange = 5.0f)

        // Virtual ultrasonic sensor fires spurious 0.0 immediately upon register
        assertEquals(ProximityPolicy.Action.Ignore, policy.onReading(0.0f))
        assertFalse(policy.isArmed)
        assertFalse(policy.confirmNear())

        // Timeout must NOT arm a sensor that already reported a stuck NEAR
        policy.onSilentStartupTimeout()
        assertFalse(policy.isArmed)

        // Once virtual sensor calibrates to FAR, normal detection works
        assertEquals(ProximityPolicy.Action.CancelPendingNear, policy.onReading(5.0f))
        assertTrue(policy.isArmed)
        assertEquals(
            ProximityPolicy.Action.ScheduleNearConfirmation(ProximityPolicy.NEAR_DEBOUNCE_MS),
            policy.onReading(0.0f),
        )
        assertTrue(policy.confirmNear())
    }

    @Test
    fun highMaxRangeSensorDoesNotTreatFar5AsNear() {
        val policy = ProximityPolicy(maxRange = 8.0f)

        assertFalse(policy.isRawNear(5.0f))
        assertFalse(policy.isRawNear(8.0f))
        assertTrue(policy.isRawNear(0.0f))
        assertTrue(policy.isRawNear(2.5f))
    }

    @Test
    fun binaryRangeOneSensorWorksCorrectly() {
        val policy = ProximityPolicy(maxRange = 1.0f)

        assertFalse(policy.isRawNear(1.0f))
        assertTrue(policy.isRawNear(0.0f))
    }

    @Test
    fun silentHalTimeoutArmsProximityDetection() {
        val policy = ProximityPolicy(maxRange = 5.0f)

        // No initial reading arrived from HAL
        policy.onSilentStartupTimeout()
        assertTrue(policy.isArmed)

        assertEquals(
            ProximityPolicy.Action.ScheduleNearConfirmation(ProximityPolicy.NEAR_DEBOUNCE_MS),
            policy.onReading(0.0f),
        )
        assertTrue(policy.confirmNear())
    }

    @Test
    fun briefHandWaveCancelsPendingNearBeforeConfirm() {
        val policy = ProximityPolicy(maxRange = 5.0f)
        policy.onReading(5.0f)

        assertEquals(
            ProximityPolicy.Action.ScheduleNearConfirmation(ProximityPolicy.NEAR_DEBOUNCE_MS),
            policy.onReading(0.0f),
        )
        // Hand moves away before debounce finishes
        assertEquals(ProximityPolicy.Action.CancelPendingNear, policy.onReading(5.0f))
        assertFalse(policy.isNearConfirmed)
    }
}
