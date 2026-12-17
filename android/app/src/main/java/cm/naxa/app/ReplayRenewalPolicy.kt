package cm.naxa.app

internal object ReplayRenewalPolicy {
    private const val replayUrl = "https://pwfftcsjyeibxxqhwysw.supabase.co"
    private const val replayPath = "/functions/v1/naxa-replay-session-refresh"
    private val terminalReplayCodes = setOf("SESSION_REVOKED", "SESSION_REAUTH_REQUIRED")

    fun brokerUrl(baseUrl: String, debug: Boolean, optIn: Boolean): String? =
        if (debug && optIn && baseUrl.trimEnd('/') == replayUrl) replayUrl + replayPath else null

    // A function gateway can return 401 before the handler for unrelated reasons.
    // Do not wipe credentials unless the actual broker says the session is gone, or
    // the already-stored access token has definitely expired in this Replay pilot.
    fun clearReplayCredentials(status: Int, code: String, expiry: Long?, now: Long): Boolean =
        status == 401 && (code in terminalReplayCodes || (expiry != null && expiry <= now))
}
