package cm.naxa.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PromoterReceiptTest {
    private val user="00000000-0000-0000-0000-000000000001"
    private val id="00000000-0000-0000-0000-000000000002"
    private fun row()=JSONObject().put("id",id).put("promoteur_id",user)
        .put("statut","confirme").put("identifiant_paiement","P123").put("numero_recu","R123")
        .put("montant",12000).put("canal","mtn_momo").put("periode_du","2026-01-01")
        .put("periode_au","2026-02-01").put("paye_le","2025-12-31T23:05:00Z")
        .put("confirme_le","2026-01-01T00:20:00Z")
    private fun data(vararg rows:JSONObject)=JSONObject().put("promoteur_id",user).put("nom","Test")
        .put("pharmacies",JSONArray()).put("recus",JSONArray(rows.toList()))
    @Test fun roleRequired() {
        val p=NaxaProfile(user,"promoteur",true,activeWorkspace="pharmacy")
        assertTrue(receiptAccess(p))
        assertFalse(receiptAccess(p.copy(activeRole="caisse")))
        assertFalse(receiptAccess(p.copy(role="client")))
    }
    @Test fun confirmedOnlyAndLocalTime() {
        val result=parsePromoterReceipts(user,data(row())).single()
        assertEquals("R123",result.number)
        assertTrue(result.fields.toMap().getValue("Paiement déclaré").endsWith("00:05"))
    }
    @Test fun rejectsWrongOwnerAndDuplicates() {
        assertThrows(Exception::class.java) { parsePromoterReceipts(id,data(row())) }
        assertThrows(Exception::class.java) { parsePromoterReceipts(user,data(row().put("promoteur_id",id))) }
        assertThrows(Exception::class.java) { parsePromoterReceipts(user,data(row(),row())) }
    }
    @Test fun rejectsUnsafeProofs() {
        for ((k,v) in mapOf("statut" to "en_attente","numero_recu" to " ","montant" to -1,
            "identifiant_paiement" to "","periode_au" to "2025-10-01")) {
            assertThrows(Exception::class.java) { parsePromoterReceipts(user,data(row().put(k,v))) }
        }
    }
}
