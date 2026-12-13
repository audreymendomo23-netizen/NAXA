package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class NativeFollowUpTest {
    private val patient="11111111-1111-4111-8111-111111111111"
    private val professional="22222222-2222-4222-8222-222222222222"
    private val cutoff="2026-11-25T10:00:00+01:00"
    private val before="2026-11-25T08:59:59Z"
    private val after="2026-11-25T09:00:01Z"
    private fun share()=JSONObject().put("owner_user_id",patient).put("recipient_user_id",professional)
        .put("active",true).put("revoked_at",JSONObject.NULL).put("measurement_type","poids")
        .put("granted_at",cutoff).put("realtime_from_at",cutoff)
    private fun reading(at: String)=JSONObject().put("user_id",patient).put("measurement_type","poids")
        .put("measured_at",at).put("received_at",at)

    @Test fun shareRequiresExplicitActiveUnrevokedRelationship() {
        assertTrue(share().activeShare(patient,professional))
        assertFalse(share().activeShare(professional,patient))
        assertFalse(share().put("revoked_at",before).activeShare(patient,professional))
        assertFalse(share().apply { remove("revoked_at") }.activeShare(patient,professional))
        assertFalse(share().put("active","true").activeShare(patient,professional))
    }

    @Test fun historyStopsAtGrantAndCannotGrantAlerts() {
        val right=share().put("allow_history",true)
        assertTrue(right.permitsReading(reading(before),false))
        assertTrue(right.permitsReading(reading(cutoff),false))
        assertFalse(right.permitsReading(reading(after),false))
        assertFalse(right.permitsReading(reading(before),true))
    }

    @Test fun measuredAndReceivedMustBothBeWithinLiveWindow() {
        val right=share().put("allow_realtime",true)
        assertTrue(right.permitsReading(reading(after),false))
        assertFalse(right.permitsReading(reading(before).put("received_at",after),false))
        assertFalse(right.permitsReading(reading(after).put("received_at",before),false))
        assertFalse(right.put("realtime_from_at",JSONObject.NULL).permitsReading(reading(after),false))
    }

    @Test fun alertsNeverImplyReadingsOrOtherTypesOrPatients() {
        val right=share().put("allow_alerts",true)
        assertTrue(right.permitsReading(reading(after),true))
        assertFalse(right.permitsReading(reading(after),false))
        assertFalse(right.permitsReading(reading(after).put("measurement_type","temperature"),true))
        assertFalse(right.permitsReading(reading(after).put("user_id",professional),true))
    }

    @Test fun credentialsStayInOwnerFolder() {
        assertTrue(credentialOwned(professional,"$professional/preuve.pdf"))
        assertFalse(credentialOwned(professional,"$patient/preuve.pdf"))
        assertFalse(credentialOwned(professional,"$professional/../preuve.pdf"))
        assertFalse(credentialOwned(professional,"$professional/%2e%2e%2fpreuve.pdf"))
    }

    @Test fun expiredAtExactBoundary() {
        val agreement=JSONObject().put("expires_at",cutoff)
        assertFalse(agreement.followExpired("expires_at",Instant.parse(before)))
        assertTrue(agreement.followExpired("expires_at",Instant.parse("2026-11-25T09:00:00Z")))
    }
}
