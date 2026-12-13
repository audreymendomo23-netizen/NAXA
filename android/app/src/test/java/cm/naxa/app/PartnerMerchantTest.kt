package cm.naxa.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PartnerMerchantTest {
    private val partner="00000000-0000-4000-8000-000000000001"
    private val user="00000000-0000-4000-8000-000000000002"
    private val data=MerchantDestination("mtn_momo","Établissement","+237 600 000 000","001122",true)
    private fun result(vararg rows: JSONObject) = JSONObject().put("ok",true)
        .put("partner_id",partner).put("destinations",JSONArray(rows.toList()))

    @Test fun accountMustBeResolved() {
        val p=NaxaProfile(user,"client",true,activeRole="owner",activeWorkspace="partner",activePartnerId=partner)
        assertTrue(partnerMerchantAllowed(p))
        assertTrue(partnerMerchantAllowed(p.copy(activeRole="manager")))
        assertFalse(partnerMerchantAllowed(p.copy(activeRole="operator")))
        assertFalse(partnerMerchantAllowed(p.copy(activeRole="partner_context_unresolved")))
        assertFalse(partnerMerchantAllowed(p.copy(activePartnerId=null)))
        assertFalse(partnerMerchantAllowed(p.copy(activeWorkspace="client")))
    }

    @Test fun validatesOperatorAndMerchantFields() {
        assertTrue(data.valid())
        assertTrue(data.copy(channel="orange_money",phone="12345678").valid())
        assertFalse(data.copy(channel="cash").valid())
        assertFalse(data.copy(phone="1234567").valid())
        assertFalse(data.copy(phone="1".repeat(16)).valid())
        assertFalse(data.copy(name=" A ").valid())
        assertFalse(data.copy(code="1122").valid())
        assertFalse(data.copy(code="12345A").valid())
        assertFalse(data.payload(partner).has("actor_id"))
    }

    @Test fun validatesScopeAndRejectsDuplicates() {
        val row=data.payload(partner)
        assertEquals(data,merchantResponse(result(row),partner)["mtn_momo"])
        assertTrue(merchantResponse(result(),partner).isEmpty())
        assertThrows(Exception::class.java) { merchantResponse(result(row,row),partner) }
        assertThrows(Exception::class.java) { merchantResponse(result(row),user) }
        assertThrows(Exception::class.java) { merchantResponse(result(row).put("ok",false),partner) }
        assertThrows(Exception::class.java) { merchantResponse(result(data.payload(user)),partner) }
        assertThrows(Exception::class.java) { merchantResponse(result(row.put("is_active","true")),partner) }
    }
}
