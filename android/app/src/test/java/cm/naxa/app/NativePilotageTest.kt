package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativePilotageTest {
    private val admin = NaxaProfile("account", "admin", true)
    private val till = NaxaProfile("account", "caisse", true, activePharmacyId = "officine")

    @Test fun activeWorkspaceAndRoleMustAgree() {
        assertTrue(pilotageAllowed(admin))
        assertTrue(pilotageAllowed(till))
        assertTrue(pilotageAllowed(till.copy(activeRole = "responsable")))
        assertTrue(pilotageAllowed(till.copy(activeRole = "promoteur")))
        assertFalse(pilotageAllowed(till.copy(activeRole = "admin")))
        assertFalse(pilotageAllowed(admin.copy(activeRole = "client")))
        assertFalse(pilotageAllowed(till.copy(activeWorkspace = "medical_exams")))
        assertFalse(pilotageAllowed(till.copy(activeRole = "gestionnaire_stock")))
        assertFalse(pilotageAllowed(till.copy(activeRole = "pharmacie")))
    }

    @Test fun tillStatsArePersonalAndBoundToRequest() {
        val data = JSONObject("""{"role":"caisse","jours":7,"pharmacie_id":"officine","ca":0,"paiements":0}""")
        data.checkPilotage(till, 7)
        assertThrows(IllegalArgumentException::class.java) { data.checkPilotage(till, 30) }
        assertThrows(IllegalArgumentException::class.java) { data.checkPilotage(admin, 7) }
        assertThrows(IllegalArgumentException::class.java) { data.checkPilotage(till.copy(activePharmacyId = "autre"), 7) }
        assertThrows(IllegalArgumentException::class.java) { data.put("jours", 99).checkPilotage(till, 99) }
    }

    @Test fun unconfiguredOrExpiredContractsAreNotValid() {
        val row = JSONObject("""{"promoteur_actif":true,"statut":"actif","abonnement_id":"a",
            "convention_id":"c","echeance":"2026-12-13","montant_mensuel":3000}""")
        assertEquals("À vérifier", row.validityLabel())
        assertEquals("Valide", row.put("jours_restants", 0).validityLabel())
        assertEquals("À régulariser", row.put("jours_restants", -1).validityLabel())
        assertEquals("Non configuré", row.put("montant_mensuel", JSONObject.NULL).validityLabel())
        assertEquals("Inactif", row.put("promoteur_actif", false).validityLabel())
    }

    @Test fun exportedMetricsDistinguishUnknownFromZero() {
        val data = JSONObject("""{"role":"admin","jours":365,"ca":0,"entonnoir":{"ventes":2},"pharmacies":{"actives":1}}""")
        data.checkPilotage(admin, 365)
        val csv = pilotCsv("admin", 365, data.pilotMetrics(null))
        assertTrue(csv.contains("admin;365;Ventes;2\r\n"))
        assertTrue(csv.contains("admin;365;Chiffre d’affaires (FCFA);0\r\n"))
        assertTrue(csv.contains("admin;365;Ruptures;\r\n"))
    }
}
