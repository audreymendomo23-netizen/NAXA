package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import org.json.JSONArray

class SettlementTest {
    @Test fun mobileChannelsOnly() {
        assertTrue(validSettlementTarget("orange_money","NAXA","123",""))
        assertTrue(validSettlementTarget("mtn_momo","NAXA","123","a".repeat(500)))
        assertFalse(validSettlementTarget("cash","NAXA","123",""))
        assertFalse(validSettlementTarget("mtn_momo"," A ","123",""))
        assertFalse(validSettlementTarget("mtn_momo","AB"," 12 ",""))
        assertFalse(validSettlementTarget("mtn_momo","AB","123","a".repeat(501)))
    }

    @Test fun noApprovalForStaleOrIncompleteSettlement() {
        val row=JSONObject().put("id","1b3ce081-5864-4111-899a-842037c68859").put("statut","en_attente")
            .put("promoteur_nom","Promoteur").put("pharmacies",JSONArray().put("Centre"))
            .put("montant",1000).put("updated_at","2026-01-01").put("reference","ABCD")
            .put("canal","orange_money").put("compte_payeur","7654321").put("paye_le","2026-01-01")
        assertTrue(settlementReviewable(row))
        assertFalse(settlementReviewable(row.put("statut","confirme")))
        assertFalse(settlementReviewable(row.put("statut","en_attente").put("pharmacies",JSONArray())))
        assertFalse(settlementReviewable(row.put("pharmacies",JSONArray().put(" "))))
    }
}
