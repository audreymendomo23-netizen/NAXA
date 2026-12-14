package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONArray
import org.json.JSONObject

class ExpressMotionGateTest {
    @Test fun stationaryBarcodeIsNeverRepeatedUntilRemoved() {
        val g=ExpressFrameGate()
        assertFalse(g.accept("A",0,true));assertTrue(g.accept("A",120,true))
        assertFalse(g.accept("A",1000,true));assertFalse(g.accept("A",5000,true))
        assertFalse(g.accept(null,5100,true));assertFalse(g.accept(null,5800,true))
        assertFalse(g.accept("A",5900,true));assertTrue(g.accept("A",6020,true))
    }
    @Test fun newBarcodeWaitsForServerConfirmation() {
        val g=ExpressFrameGate()
        assertFalse(g.accept("A",0,true));assertTrue(g.accept("A",120,true))
        assertFalse(g.accept("B",240,false));assertFalse(g.accept("B",360,false))
        assertFalse(g.accept("B",480,true));assertTrue(g.accept("B",600,true))
    }
    @Test fun receiptRequiresPaidSaleSamePharmacyAndConsistentTotals() {
        val sale="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val pharmacy="12345678-1234-4123-8123-123456789abc"
        val row=JSONObject().put("vente_id",sale).put("pharmacie_id",pharmacy).put("statut","payee")
            .put("numero_vente","V-TEST").put("total_net",1000).put("total_brut",1000).put("remise",0)
            .put("produit_id",sale).put("quantite",1).put("total_ligne",1000)
            .put("produit_nom","Produit test").put("produit_dosage","500 mg")
        fun accepted()=runCatching { verifiedExpressReceipt(JSONArray().put(row),sale,pharmacy) }.isSuccess
        assertTrue(accepted())
        row.put("statut","brouillon");assertFalse(accepted())
        row.put("statut","payee").put("pharmacie_id",sale);assertFalse(accepted())
        row.put("pharmacie_id",pharmacy).put("total_ligne",900);assertFalse(accepted())
    }
}
