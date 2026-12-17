package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class ReplayRenewalPolicyTest {
    @Test fun onlyTheExplicitDebugReplayTargetCanUseTheBroker() {
        val replay = "https://pwfftcsjyeibxxqhwysw.supabase.co"
        val expected = replay + "/functions/v1/naxa-replay-session-refresh"
        assertEquals(expected, ReplayRenewalPolicy.brokerUrl(replay + "/", true, true))
        assertNull(ReplayRenewalPolicy.brokerUrl(replay, false, true))
        assertNull(ReplayRenewalPolicy.brokerUrl(replay, true, false))
        assertNull(ReplayRenewalPolicy.brokerUrl("http://pwfftcsjyeibxxqhwysw.supabase.co", true, true))
        assertNull(ReplayRenewalPolicy.brokerUrl(replay + "/unexpected", true, true))
        assertNull(ReplayRenewalPolicy.brokerUrl(replay + ".example.invalid", true, true))
    }

    @Test fun onlyAnAuthoritativeRefusalOrKnownExpiryClearsTheReplaySession() {
        assertTrue(ReplayRenewalPolicy.clearReplayCredentials(401,"SESSION_REVOKED",400,100))
        assertTrue(ReplayRenewalPolicy.clearReplayCredentials(401,"SESSION_REAUTH_REQUIRED",400,100))
        assertTrue(ReplayRenewalPolicy.clearReplayCredentials(401,"",100,100))
        assertFalse(ReplayRenewalPolicy.clearReplayCredentials(401,"AUTH_REQUIRED",101,100))
        assertFalse(ReplayRenewalPolicy.clearReplayCredentials(401,"",null,100))
        assertFalse(ReplayRenewalPolicy.clearReplayCredentials(429,"SESSION_REVOKED",100,100))
        assertFalse(ReplayRenewalPolicy.clearReplayCredentials(503,"AUTH_UNAVAILABLE",100,100))
    }
}
