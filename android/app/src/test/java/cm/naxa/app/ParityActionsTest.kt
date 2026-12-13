package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.time.Instant

class ParityActionsTest {
    private val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private val other="60d53618-988c-4db2-bc72-1a76454acb82"
    private fun resolve(path:String,role:String="client")=NaxaNativeDeepLinks.resolve(path,role)
    @Test fun clientDestinations() {
        val pages=mapOf("/panier" to PatientCartRoute,"/gardes" to MarketRoute(Market.DUTY),
            "/parapharmacie" to MarketRoute(Market.PARA),"/examens" to MarketRoute(Market.EXAMS),
            "/bebe-maman" to MarketRoute(Market.BABY),"/prestations" to MarketRoute(Market.HOME),
            "/client/profil/adresse" to PatientFileRoute(PatientSection.ADDRESS),
            "/client/profil/favoris" to PatientFileRoute(PatientSection.FAVORITES),
            "/client/profil/langue" to ModuleRoute("language"),"/client/profil/paiement" to ModuleRoute("payment"),
            "/client/ordonnances" to PatientFileRoute(PatientSection.PRESCRIPTIONS),
            "/client/posologie" to PatientFileRoute(PatientSection.DOSAGE),
            "/client/examens" to PatientFileRoute(PatientSection.RESULTS),
            "/suivi" to ConnectedHealthRoute, "/reservation/$id" to PatientOrderRoute(id),
            "/reservation/$id/recu" to PatientOrderRoute(id), "/prestations/demande/$id" to CareRequestRoute(id),
            "/univers-reservation/$id" to MarketRoute(Market.HISTORY,id))
        pages.forEach { (path,key) ->
            assertEquals(NaxaNativeDeepLink.ClientPage(key),resolve(path))
            for(role in listOf("admin","pharmacy","partner","medical_exams","guest"))
                assertTrue(resolve(path,role) is NaxaNativeDeepLink.Unsupported)
        }
    }
    @Test fun invitations() {
        for(role in listOf("livreur","personnel-examen")) {
            val link="/invitation/$role?token=$id"
            // Replay runs on cleartext emulator loopback. Invitations require HTTPS even there.
            val origin=BuildConfig.NAXA_BASE_URL.trimEnd('/')
            val destination=resolve(link)
            if (origin.startsWith("https://")) {
                assertTrue(destination is NaxaNativeDeepLink.Invitation)
                assertEquals(origin+link,(destination as NaxaNativeDeepLink.Invitation).raw)
            } else {
                assertTrue(destination is NaxaNativeDeepLink.Unsupported)
            }
            assertNotNull(invitationLink("https://example.invalid"+link,"https://example.invalid"))
            assertNull(invitationLink("http://10.0.2.2:3000"+link,"http://10.0.2.2:3000"))
            assertTrue(resolve(link,"admin") is NaxaNativeDeepLink.Unsupported)
            assertTrue(resolve(link+"&token=$other") is NaxaNativeDeepLink.Unsupported)
            assertTrue(resolve(link+"#x") is NaxaNativeDeepLink.Unsupported)
        }
    }
    @Test fun periods() {
        assertEquals(7,closingChecks.size)
        for(code in closingChecks.keys) {
            assertFalse(validControl(code,"valide"," ",""))
            assertFalse(validControl(code,"non_applicable","preuve",""))
            assertTrue(validControl(code,"valide","REF",""))
            assertTrue(validControl(code,"non_applicable","","Motif"))
        }
        assertFalse(validControl("autre","valide","ref",""))
    }
    @Test fun publication() {
        val offer=ServiceDraft("Soins","","Douala","", "")
        assertEquals("draft",offer.body(id,other).getString("status"))
        assertTrue(offer.body(id,other).isNull("price_fcfa"))
        assertFalse(offer.copy(price="-1").valid())
        assertFalse("active" in serviceTransitions(false,true,"draft"))
        assertTrue("active" in serviceTransitions(true,false,"draft"))
        assertTrue(serviceTransitions(false,false,"active").isEmpty())
    }
    @Test fun addressBook() {
        val a=AddressEntry(street="Rue A",district="B",city="Douala")
        val b=a.copy(id=other,street="Rue B")
        assertFalse(a.copy(lat=30.0).valid())
        assertTrue(a.valid())
        val list=listOf(a).upsertAddress(b,false)
        assertEquals(a,list.first())
        assertEquals(listOf(b,a),list.upsertAddress(b,true))
    }
    @Test fun sessions(){
        val now=Instant.parse("2026-12-10T12:00:00Z")
        val row=JSONObject().put("ouvert_par",id).put("caisses",JSONObject().put("pharmacie_id",other))
            .put("id",id).put("ouvert_at",now.minusSeconds(3600).toString()).put("cloture_at",JSONObject.NULL)
        assertEquals(100L,readTillSession(row,id,other,now).hundredths)
        assertTrue(runCatching { readTillSession(row,other,other,now) }.isFailure)
        assertTrue(runCatching { readTillSession(row,id,id,now) }.isFailure)
    }
    @Test fun paymentRecovery() {
        val now=Instant.parse("2026-12-10T12:00:00Z")
        val intent=JSONObject().put("canal","mtn_momo").put("id",id).put("expected_amount",10)
            .put("currency","FCFA").put("status","awaiting_payment").put("expires_at",now.plusSeconds(30).toString())
            .put("destination_snapshot",JSONObject().put("canal","mtn_momo").put("beneficiaire","test").put("reference_destination","test"))
        val data=JSONObject().put("owner",id).put("submitted",true).put("intent",intent)
            .put("device",JSONObject().put("deviceId",other).put("deviceToken","x".repeat(32))).toString()
        assertTrue(readOfficeRecovery(data,id,now)!!.submitted)
        assertNull(readOfficeRecovery(data,id,now.plusSeconds(30)))
        assertTrue(runCatching{readOfficeRecovery(data,other,now)}.isFailure)
    }
}
