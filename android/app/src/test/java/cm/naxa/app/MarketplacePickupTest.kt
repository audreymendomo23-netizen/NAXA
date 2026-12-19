package cm.naxa.app

import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant

class MarketplacePickupTest {
    private val id="66840ed7-9903-42ab-ab96-c8cdb59b5602"
    private val site="31922908-f06a-4d80-9c78-63aa19d810d2"
    private val actor="3d952f47-8830-4048-9ff6-c636eef0e4ac"
    private val till="57ec1173-e6cc-479f-b356-d3ecb03a2e70"
    private val session="3736c9ac-efab-46b3-8c60-5afcbcabb226"
    private val sale="17499d73-22d1-4390-9803-11c059a2658b"
    private val code="ABC12345"

    @Test fun exactCodeAndInsuranceSplit() {
        assertEquals(code,normalizedPickupCode(" naxa:pay: abc12345 "))
        assertNull(normalizedPickupCode("https://example.invalid/"+code))
        val snapshot=JSONObject().put("valide_client",true).put("controle_documents_statut","conforme").put("montant_brut_fcfa",1000)
        val dossier=JSONObject().put("statut","accepte").put("montant_total",1000)
            .put("montant_client",250).put("montant_prise_en_charge",750)
        val part=PickupSplit.verify(1000,snapshot,dossier)
        assertEquals(PickupSplit(250,750),part)
        part.validateAmount("especes",300)
        part.validateAmount("mtn_momo",250)
        assertTrue(runCatching { part.validateAmount("mtn_momo",1000) }.isFailure)
        assertTrue(runCatching { PickupSplit.verify(1000,snapshot,null) }.isFailure)
        assertTrue(runCatching { PickupSplit.verify(1000,snapshot,dossier.put("montant_client",250.2)) }.isFailure)
    }
    @Test fun approvedCreditDispatchDoesNotDeclareMoneyReceived()=runBlocking {
        var paid=false
        var calls=0
        val repo=MarketplacePickupRepository(site,actor,true,{ table,_,_ ->
            if(table=="reservations") listOf(JSONObject().put("id",id).put("pharmacie_id",site).put("mode","reservation")
                .put("code_paiement",code).put("credit_request_id",till).put("total",1000)
                .put("statut",if(paid)"payee" else "confirmee").put("expires_at","2030-01-01T00:00:00Z"))
            else if(table=="ventes") listOf(JSONObject().put("id",sale).put("numero_vente","CREDIT-1").put("total_net",1000)
                .put("pharmacie_id",site).put("statut","payee").put("reservation_id",id))
            else error(table)
        },{ CounterState(JSONObject().put("id",session).put("ouvert_par",actor),null) },{ rpc,args ->
            assertEquals("vente_reservation_credit_finaliser",rpc)
            assertEquals(code,args.getString("p_reference"))
            assertFalse(args.has("p_montant_percu"))
            assertFalse(args.has("p_canal"))
            calls++;paid=true
            JSONArray().put(JSONObject().put("vente_id",sale).put("numero_vente","CREDIT-1").put("total",1000)).toString()
        },{ Instant.parse("2026-12-20T10:00:00Z") })
        assertEquals(RegisteredPickup(code,"CREDIT-1",true),repo.settle(till,code,id,true,null,null,null))
        assertEquals(1,calls)
    }
    @Test fun atomicallySettleAtMostOnceAndReadActualTicket()=runBlocking {
        var paid=false
        var writes=0
        var activeActor=actor
        var expiration="2030-01-01T00:00:00Z"
        var ticketVisible=true
        val repo=MarketplacePickupRepository(site,actor,true,{ table,_,filter ->
            when(table) {
                "reservations"->{
                    assertTrue(filter.contains("code_paiement" to "eq.$code"))
                    listOf(JSONObject().put("id",id).put("pharmacie_id",site).put("mode","reservation").put("total",1000)
                        .put("statut",if(paid)"payee" else "confirmee").put("expires_at",expiration)
                        .put("credit_request_id",JSONObject.NULL).put("code_paiement",code).put("paiement_statut",if(paid)"effectue" else "en_attente"))
                }
                "ventes" -> if(ticketVisible) listOf(JSONObject().put("id",sale).put("numero_vente","TICKET-1").put("total_net",1000)
                    .put("pharmacie_id",site).put("statut","payee").put("reservation_id",id)) else emptyList()
                else -> emptyList()
            }
        },{ CounterState(JSONObject().put("id",session).put("ouvert_par",activeActor),null) },{ rpc,args ->
            assertEquals("vente_reservation_encaisser",rpc)
            assertEquals(session,args.getString("p_session"))
            assertEquals(code,args.getString("p_code_paiement"))
            writes++;paid=true
            JSONArray().put(JSONObject().put("vente_id",sale).put("numero_vente","TICKET-1").put("total",1000)).toString()
        },{ Instant.parse("2026-12-20T10:00:00Z") })
        suspend fun settle()=repo.settle(till,code,id,false,PickupSplit(1000,0),"especes",1000)
        activeActor=site
        assertTrue(runCatching { settle() }.isFailure)
        activeActor=actor;expiration="2026-12-19T00:00:00Z"
        assertTrue(runCatching { settle() }.isFailure)
        assertEquals(0,writes)
        expiration="2030-01-01T00:00:00Z";ticketVisible=false
        assertTrue(runCatching { settle() }.isFailure)
        assertEquals(1,writes)
        assertTrue(runCatching { settle() }.isFailure)
        assertEquals(1,writes)
        ticketVisible=true
        assertEquals(RegisteredPickup(code,"TICKET-1",false),repo.existingTicket(code))
    }
}
