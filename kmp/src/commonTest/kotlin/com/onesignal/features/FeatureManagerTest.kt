package com.onesignal.features

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeatureFlagTest {
    @Test
    fun remoteKeysAreLowercaseWithUnderscores() {
        val keyPattern = Regex("^[a-z0-9_]+$")
        for (feature in FeatureFlag.entries) {
            assertTrue(keyPattern.matches(feature.key), feature.key)
        }
    }

    @Test
    fun identityVerificationIsImmediate() {
        assertEquals("sdk_identity_verification", FeatureFlag.SDK_IDENTITY_VERIFICATION.key)
        assertEquals(
            FeatureActivationMode.IMMEDIATE,
            FeatureFlag.SDK_IDENTITY_VERIFICATION.activationMode,
        )
    }

    @Test
    fun customLoggingIsAppStartup() {
        assertEquals("sdk_custom_logging", FeatureFlag.SDK_CUSTOM_LOGGING.key)
        assertEquals(
            FeatureActivationMode.APP_STARTUP,
            FeatureFlag.SDK_CUSTOM_LOGGING.activationMode,
        )
    }

    @Test
    fun deviceGestureEventIsImmediate() {
        assertEquals("sdk_event_device_gesture", FeatureFlag.SDK_EVENT_DEVICE_GESTURE.key)
        assertEquals(
            FeatureActivationMode.IMMEDIATE,
            FeatureFlag.SDK_EVENT_DEVICE_GESTURE.activationMode,
        )
    }

    @Test
    fun deviceGestureKillSwitchIsImmediate() {
        assertEquals("sdk_device_gesture_disabled", FeatureFlag.SDK_DEVICE_GESTURE_DISABLED.key)
        assertEquals(
            FeatureActivationMode.IMMEDIATE,
            FeatureFlag.SDK_DEVICE_GESTURE_DISABLED.activationMode,
        )
    }

    @Test
    fun dispatcherBootstrapIsAppStartupAndOffWhenAbsent() {
        assertEquals("sdk_dispatcher_bootstrap", FeatureFlag.SDK_DISPATCHER_BOOTSTRAP.key)
        assertEquals(
            FeatureActivationMode.APP_STARTUP,
            FeatureFlag.SDK_DISPATCHER_BOOTSTRAP.activationMode,
        )
        val manager = FeatureManager()
        manager.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(manager.isEnabled(FeatureFlag.SDK_DISPATCHER_BOOTSTRAP))
    }

    @Test
    fun neverCrashRolloutIsAppStartupAndOffWhenAbsent() {
        assertEquals("sdk_never_crash_enabled", FeatureFlag.SDK_NEVER_CRASH_ENABLED.key)
        assertEquals(
            FeatureActivationMode.APP_STARTUP,
            FeatureFlag.SDK_NEVER_CRASH_ENABLED.activationMode,
        )
        val absent = FeatureManager()
        absent.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(absent.isEnabled(FeatureFlag.SDK_NEVER_CRASH_ENABLED))

        val present = FeatureManager()
        present.refresh(listOf("SDK_Never_Crash_Enabled"), applyAppStartupFlags = true)
        assertTrue(present.isEnabled(FeatureFlag.SDK_NEVER_CRASH_ENABLED))
        assertEquals(setOf(FeatureFlag.SDK_NEVER_CRASH_ENABLED.key), appStartupKeysIn(listOf("SDK_Never_Crash_Enabled")))
    }

    @Test
    fun sessionsV2ApiCutoverIsImmediate() {
        assertEquals("sdk_sessions_v2_api_cutover", FeatureFlag.SDK_SESSIONS_V2_API_CUTOVER.key)
        assertEquals(
            FeatureActivationMode.IMMEDIATE,
            FeatureFlag.SDK_SESSIONS_V2_API_CUTOVER.activationMode,
        )
    }

    @Test
    fun oprepoBackgroundHoldIsAppStartupAndOffWhenAbsent() {
        assertEquals("sdk_oprepo_background_hold", FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD.key)
        assertEquals(
            FeatureActivationMode.APP_STARTUP,
            FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD.activationMode,
        )
        val absent = FeatureManager()
        absent.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(absent.isEnabled(FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD))

        val present = FeatureManager()
        present.refresh(listOf("sdk_oprepo_background_hold"), applyAppStartupFlags = true)
        assertTrue(present.isEnabled(FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD))

        // Latched for the process: a later fetch only takes effect on the next run.
        present.refresh(emptyList(), applyAppStartupFlags = false)
        assertTrue(present.isEnabled(FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD))
        absent.refresh(listOf("sdk_oprepo_background_hold"), applyAppStartupFlags = false)
        assertFalse(absent.isEnabled(FeatureFlag.SDK_OPREPO_BACKGROUND_HOLD))
    }
}

class FeatureManagerTest {
    @Test
    fun isEnabledIsFalseWhenKeyIsAbsent() {
        val manager = FeatureManager()
        manager.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
        assertEquals(emptyList(), manager.enabledFeatureKeys())
    }

    @Test
    fun processStartEnablesPresentKeys() {
        val manager = FeatureManager()
        manager.refresh(
            listOf(FeatureFlag.SDK_IDENTITY_VERIFICATION.key),
            applyAppStartupFlags = true,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
        assertEquals(
            listOf(FeatureFlag.SDK_IDENTITY_VERIFICATION.key),
            manager.enabledFeatureKeys(),
        )
    }

    @Test
    fun processStartCanonicalizesRemoteKeyCasing() {
        val manager = FeatureManager()
        manager.refresh(listOf("SDK_Identity_Verification"), applyAppStartupFlags = true)
        assertTrue(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
    }

    @Test
    fun immediateFlagFlipsMidSession() {
        val manager = FeatureManager()
        manager.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))

        manager.refresh(
            listOf(FeatureFlag.SDK_IDENTITY_VERIFICATION.key),
            applyAppStartupFlags = false,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
    }

    @Test
    fun appStartupFlagDoesNotFlipMidSession() {
        val manager = FeatureManager()
        manager.refresh(
            listOf(FeatureFlag.SDK_CUSTOM_LOGGING.key),
            applyAppStartupFlags = true,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))

        val deferred = manager.refresh(emptyList(), applyAppStartupFlags = false)
        assertTrue(manager.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))
        assertEquals(1, deferred.size)
        assertEquals(FeatureFlag.SDK_CUSTOM_LOGGING.key, deferred[0].key)
        assertFalse(deferred[0].desiredEnabled)
        assertTrue(deferred[0].latchedEnabled)
    }

    @Test
    fun laterTrueDoesNotOverwriteAppStartupLatch() {
        val manager = FeatureManager()
        manager.refresh(
            listOf(FeatureFlag.SDK_CUSTOM_LOGGING.key),
            applyAppStartupFlags = true,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))

        val deferred = manager.refresh(emptyList(), applyAppStartupFlags = true)
        assertTrue(manager.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))
        assertEquals(1, deferred.size)
        assertEquals(FeatureFlag.SDK_CUSTOM_LOGGING.key, deferred[0].key)
        assertFalse(deferred[0].desiredEnabled)
        assertTrue(deferred[0].latchedEnabled)
    }

    @Test
    fun processStartRefreshDoesNotReportDeferred() {
        val manager = FeatureManager()
        val deferred =
            manager.refresh(
                listOf(FeatureFlag.SDK_CUSTOM_LOGGING.key),
                applyAppStartupFlags = true,
            )
        assertEquals(emptyList(), deferred)
    }

    @Test
    fun immediateFlagFlipIsNotDeferred() {
        val manager = FeatureManager()
        manager.refresh(emptyList(), applyAppStartupFlags = true)
        val deferred =
            manager.refresh(
                listOf(FeatureFlag.SDK_IDENTITY_VERIFICATION.key),
                applyAppStartupFlags = false,
            )
        assertEquals(emptyList(), deferred)
        assertTrue(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
    }

    @Test
    fun appStartupFlagAppliesOnNextProcessStart() {
        val first = FeatureManager()
        first.refresh(
            listOf(FeatureFlag.SDK_CUSTOM_LOGGING.key),
            applyAppStartupFlags = true,
        )
        first.refresh(emptyList(), applyAppStartupFlags = false)
        assertTrue(first.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))

        val nextProcess = FeatureManager()
        nextProcess.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(nextProcess.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))
    }

    @Test
    fun unlatchedAppStartupFlagAppliesOnFirstRefreshEvenMidSession() {
        val manager = FeatureManager()
        manager.refresh(
            listOf(FeatureFlag.SDK_CUSTOM_LOGGING.key),
            applyAppStartupFlags = false,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_CUSTOM_LOGGING))
    }

    @Test
    fun eventFlagTurnsOnAndOffWithoutAColdStart() {
        // Turning an event on is the rollout and turning it off is the kill switch; neither may wait
        // for a cold start, which is why event flags are IMMEDIATE.
        val manager = FeatureManager()
        manager.refresh(emptyList(), applyAppStartupFlags = true)
        assertFalse(manager.isEnabled(FeatureFlag.SDK_EVENT_DEVICE_GESTURE))

        manager.refresh(
            listOf(FeatureFlag.SDK_EVENT_DEVICE_GESTURE.key),
            applyAppStartupFlags = false,
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_EVENT_DEVICE_GESTURE))

        manager.refresh(emptyList(), applyAppStartupFlags = false)
        assertFalse(manager.isEnabled(FeatureFlag.SDK_EVENT_DEVICE_GESTURE))
    }

    @Test
    fun localOverridesCountAsEnabled() {
        val manager = FeatureManager()
        manager.refresh(
            emptyList(),
            applyAppStartupFlags = true,
            localOverrides = listOf(FeatureFlag.SDK_IDENTITY_VERIFICATION.key),
        )
        assertTrue(manager.isEnabled(FeatureFlag.SDK_IDENTITY_VERIFICATION))
    }
}
