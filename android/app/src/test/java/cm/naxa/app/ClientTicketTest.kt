package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ClientTicketTest {
    private val id="30b0020a-03c2-4e90-baa2-98880000000a"
    private fun data()=JSONObject("""{
        "receipt_type":"cashier_ticket",
        "reservation":{"reservation_id":"$id","ticket_numero_snapshot":"R123"},
        "sale":{"vente_id":"230001d7-4bd0-4f93-80f2-9eaeb93c0ee0","statut":"payee","total_brut":1200,"total_net":1200},
        "items":[{"total_ligne":1200}],
        "payments":[{"montant":900,"reference":"ASSURANCE:123"},{"montant":300,"montant_percu":500,"monnaie_rendue":200}],
        "assurance":{"montant_assureur_fcfa":900,"montant_client_fcfa":300,"montant_brut_fcfa":1200}
    }""")
    @Test fun insuredTicketSplitsReceivableAndCash() {
        val ticket=data().clientTicket(id,"A")
        assertEquals("000010",ticket.manual)
        assertTrue(("Ticket" to "R123") in ticket.rows)
        assertTrue(("Règlements client enregistrés" to "300 FCFA") in ticket.rows)
        assertTrue(("Monnaie rendue" to "200 FCFA") in ticket.rows)
        assertTrue(("Créance assureur · non encaissée" to "900 FCFA") in ticket.rows)
    }
    @Test fun blocksDifferentReservationOrUnbalancedPayment() {
        assertTrue(runCatching { data().clientTicket("00000000-0000-0000-0000-000000000000","A") }.isFailure)
        val t=data()
        t.getJSONObject("sale").put("total_net",300)
        assertTrue(runCatching { t.clientTicket(id,"A") }.isFailure)
    }
}
