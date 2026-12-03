package com.onesignal.features

/**
 * Controls when a remote change for a [FeatureFlag] is applied to the current process.
 */
enum class FeatureActivationMode {
    /** Apply the remote value immediately during this app run. */
    IMMEDIATE,

    /**
     * Latch at process start (or the first time the flag is seen). Later remote
     * updates wait until the next process.
     */
    APP_STARTUP,
}

/**
 * Backend-driven feature switches shared by Android and iOS hosts.
 *
 * [key] values are lowercase Turbine `features` array entries. Unknown remote keys
 * are ignored; missing catalog entries stay disabled.
 */
enum class FeatureFlag(
    val key: String,
    val activationMode: FeatureActivationMode,
) {
    /** JWT signing of SDK requests. IMMEDIATE so a kill-switch does not need a cold start. */
    SDK_IDENTITY_VERIFICATION(
        "sdk_identity_verification",
        FeatureActivationMode.IMMEDIATE,
    ),

    /**
     * Routes observability through the shared `logger` module instead of legacy OTel.
     * APP_STARTUP because switching pipelines mid-session is unsafe.
     */
    SDK_CUSTOM_LOGGING(
        "sdk_custom_logging",
        FeatureActivationMode.APP_STARTUP,
    ),

    /**
     * Ships the `sdk.device_gesture` event ([com.onesignal.logger.ObservabilityEvent.DEVICE_GESTURE]).
     * IMMEDIATE so turning the event on reaches installs on their next flags fetch, and turning it
     * off stops them the same way, without a cold start in either direction.
     */
    SDK_EVENT_DEVICE_GESTURE(
        "sdk_event_device_gesture",
        FeatureActivationMode.IMMEDIATE,
    ),

    /**
     * Kill switch for the device gesture that copies the push subscription ID to the clipboard:
     * present means off, so the gesture works before the first flags fetch and a customer can
     * be opted out per app. IMMEDIATE so opting out lands on the next fetch, not the next cold
     * start.
     */
    SDK_DEVICE_GESTURE_DISABLED(
        "sdk_device_gesture_disabled",
        FeatureActivationMode.IMMEDIATE,
    ),

    /**
     * Builds SDK dispatchers on a bootstrap thread instead of the first caller.
     * APP_STARTUP because the pools live for the process. Absent means off.
     */
    SDK_DISPATCHER_BOOTSTRAP(
        "sdk_dispatcher_bootstrap",
        FeatureActivationMode.APP_STARTUP,
    ),

    /**
     * Present means the never-crash init path. APP_STARTUP because the implementation is chosen once per process.
     * Absent means the legacy path, so the rollout stays off until Turbine sends the flag.
     */
    SDK_NEVER_CRASH_ENABLED(
        "sdk_never_crash_enabled",
        FeatureActivationMode.APP_STARTUP,
    ),

    /**
     * Routes session reporting through the sessions API instead of the legacy session paths.
     * IMMEDIATE because hosts capture the value once at session start, so a session never mixes
     * paths and a kill switch reaches the next session without a cold start. Session logic must
     * read the value captured on the session record, not [FeatureManager.isEnabled], which can
     * change mid-session.
     */
    SDK_SESSIONS_V2_API_CUTOVER(
        "sdk_sessions_v2_api_cutover",
        FeatureActivationMode.IMMEDIATE,
    ),

    /**
     * Hold OpRepo HTTP under SyncJob when the app is backgrounded. Absent means off.
     * APP_STARTUP because OpRepo scheduling and execution live for the process.
     */
    SDK_OPREPO_BACKGROUND_HOLD(
        "sdk_oprepo_background_hold",
        FeatureActivationMode.APP_STARTUP,
    ),
    ;

    fun isEnabledIn(enabledKeys: Set<String>): Boolean = enabledKeys.contains(key)
}

/** Lowercase so remote keys match the catalog regardless of wire casing. */
internal fun canonicalizeFeatureFlagId(raw: String): String =
    buildString(raw.length) {
        for (c in raw) {
            append(c.lowercaseChar())
        }
    }
