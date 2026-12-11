package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeOperationsTest {
    @Test fun collectionRequiresPaidStateAndPaymentOrCredit() {
        val row = JSONObject().put("statut", "payee")
        assertFalse(row.canCollect())
        row.put("paiement_statut", "effectue")
        assertTrue(row.canCollect())
        row.put("statut", "retiree")
        assertFalse(row.canCollect())
        row.put("statut", "payee").put("paiement_statut", "attente").put("credit_request_id", JSONObject.NULL)
        assertFalse(row.canCollect())
        row.put("credit_request_id", "a502b250-16e3-4f66-8222-76d78dace21d")
        assertTrue(row.canCollect())
    }

    @Test fun centerAndPharmacyRolesStaySeparate() {
        assertEquals(Register.STAFF, professionalRegister("medical_exams", "responsable", "Équipe"))
        assertEquals(Register.TEAM, professionalRegister("pharmacy", "responsable", "Équipe"))
        assertNull(professionalRegister("medical_exams", "caisse", "Comptoir"))
        assertNull(professionalRegister("partner", "caisse", "Comptoir"))
        assertNull(professionalRegister("pharmacy", "magasinier", "Paiements"))
    }

    @Test fun professionalTabsResolveToNativeSources() {
        for (role in listOf("promoteur", "pharmacie", "responsable", "caisse", "comptable", "pharmacien", "gestionnaire_stock", "magasinier")) {
            for (page in NaxaNativeWorkspaceCatalog.pharmacy(role).pages) {
                if (role == "gestionnaire_stock" && page.title == "Stock") continue
                assertNotNull(role + " / " + page.title, professionalRegister("pharmacy", role, page.title))
            }
        }
    }
}
