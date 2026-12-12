package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeReceiptTest {
    private val id="30b0020a-03c2-4e90-baa2-988889c53fa2"
    private fun ticket() = JSONObject("""{
        "receipt_type":"cashier_ticket",
        "reservation":{"reservation_id":"$id"},
        "sale":{"vente_id":"230001d7-4bd0-4f93-80f2-9eaeb93c0ee0","statut":"payee","total_brut":1200,"total_net":1200},
        "items":[{"total_ligne":500},{"total_ligne":700}],
        "payments":[{"montant":900,"reference":"ASSURANCE:123"},{"montant":300}],
        "assurance":{"montant_assureur_fcfa":900,"montant_client_fcfa":300,"montant_brut_fcfa":1200}
    }""")
    @Test fun validSaleAndCorrectOwner() {
        assertTrue(ticket().matchesReceipt(id))
        assertFalse(ticket().matchesReceipt("eb0723c5-4f6c-4cdc-a2e0-a749377ac4d1"))
        assertFalse(ticket().put("receipt_type","draft").matchesReceipt(id))
        assertFalse(ticket().apply { getJSONObject("sale").put("statut","annulee") }.matchesReceipt(id))
    }
    @Test fun rejectsUnbalancedInsurerAndCustomer() {
        val t=ticket()
        t.getJSONObject("assurance").put("montant_assureur_fcfa",300).put("montant_client_fcfa",900)
        assertFalse(t.matchesReceipt(id))
    }
    @Test fun refusesIncompleteOrCorruptProof() {
        assertFalse(ticket().apply { remove("items") }.matchesReceipt(id))
        assertFalse(ticket().apply { getJSONArray("payments").getJSONObject(1).put("montant",400) }.matchesReceipt(id))
        assertFalse(ticket().apply { getJSONArray("items").getJSONObject(0).put("total_ligne","NaN") }.matchesReceipt(id))
        assertFalse(ticket().apply { getJSONObject("sale").put("total_net",1100) }.matchesReceipt(id))
    }
    @Test fun validatesOnlyDistinctClockTimes() {
        assertTrue(validHours(listOf("00:00","23:59")))
        assertFalse(validHours(emptyList()))
        assertFalse(validHours(listOf("09:00","09:00")))
        assertFalse(validHours(listOf("24:00")))
        assertFalse(validHours(listOf("12:60")))
        assertFalse(validHours((0..8).map { "0$it:00" }))
    }
    @Test fun onlyOwnHttpsInvitationsAreRecognized() {
        val base="https://example.invalid"
        val path="/invitation/livreur?token=$id"
        assertFalse(requireNotNull(invitationLink(base+path,base)).center)
        assertTrue(requireNotNull(invitationLink(base+path.replace("livreur","personnel-examen"),base)).center)
        assertNull(invitationLink("https://other.invalid"+path,base))
        assertNull(invitationLink(base+path+"&token="+id,base))
        assertNull(invitationLink("http://example.invalid"+path,base))
    }
    @Test fun pendingPaymentAndDifferentAmountsBlockNewDeclarations() {
        val row=JSONObject("""{"monthly_fee_fcfa":5000,"dossier_status":"validated","payments":[],"destinations":[{"canal":"mtn_momo"}]}""")
        assertTrue(row.canSubmitFee(5000,"mtn_momo"))
        assertFalse(row.canSubmitFee(5001,"mtn_momo"))
        assertFalse(row.canSubmitFee(5000,"orange_money"))
        row.getJSONArray("payments").put(JSONObject().put("status","pending"))
        assertFalse(row.canSubmitFee(5000,"mtn_momo"))
    }
}
