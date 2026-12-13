package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class NativeOfficeTest {
    private val id="30b0020a-03c2-4e90-baa2-988889c53fa2"
    private val now=Instant.parse("2026-12-01T12:00:00Z")

    @Test fun permissionsFollowActiveRoleAndWorkspace() {
        val owner=NaxaProfile(id,"promoteur",true)
        assertTrue(OfficeSection.RIGHTS.allows(owner))
        assertTrue(OfficeSection.PAYMENT.allows(owner))
        assertFalse(OfficeSection.PAYMENT.allows(owner.copy(role="client")))
        assertFalse(OfficeSection.RIGHTS.allows(owner.copy(activeRole="comptable")))
        assertFalse(OfficeSection.TILLS.allows(owner.copy(activeRole="caisse")))
        assertTrue(OfficeSection.TILLS.allows(owner.copy(activeRole="responsable")))
        assertTrue(OfficeSection.REPORTS.allows(owner.copy(activeRole="comptable")))
        assertFalse(OfficeSection.REFERENCES.allows(owner))
        assertFalse(OfficeSection.entries.any { it.allows(owner.copy(activeWorkspace="client")) })
    }

    @Test fun rejectInvalidOrReversedAccountingDates() {
        assertNotNull(officeDates("2024-02-29","2024-02-29"))
        assertNull(officeDates("2026-02-29","2026-03-01"))
        assertNull(officeDates("2026-12-01","2026-01-01"))
        assertNull(officeDates("","2026-12-13"))
    }

    @Test fun assignmentStartInclusiveEndExclusive() {
        val row=JSONObject().put("commence_at",now.toString())
        assertTrue(activeOfficeAssignment(row,now))
        assertFalse(activeOfficeAssignment(row,now.minusSeconds(1)))
        assertFalse(activeOfficeAssignment(row.put("expire_at",now.toString()),now))
        assertFalse(activeOfficeAssignment(row.put("expire_at","invalid"),now))
    }

    @Test fun promoterIntentMustBindDestinationChannelAmountCurrencyAndExpiry() {
        val destination=JSONObject().put("canal","orange_money").put("beneficiaire","NAXA").put("reference_destination","123456")
        val row=JSONObject().put("canal","orange_money").put("destination_snapshot",destination)
            .put("currency","FCFA").put("status","awaiting_payment").put("expected_amount",1000)
            .put("expires_at",now.plusSeconds(1).toString()).put("id",id)
        assertTrue(validOfficeIntent(row,"orange_money",now))
        assertFalse(validOfficeIntent(row,"mtn_momo",now))
        assertFalse(validOfficeIntent(row,"orange_money",now.plusSeconds(1)))
        for ((key,value) in mapOf("expected_amount" to 0,"currency" to "EUR","status" to "expired","id" to "invalid")) {
            assertFalse(validOfficeIntent(JSONObject(row.toString()).put(key,value),"orange_money",now))
        }
        destination.put("canal","mtn_momo")
        assertFalse(validOfficeIntent(row,"orange_money",now))
    }
}
