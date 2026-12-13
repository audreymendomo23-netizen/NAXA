package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativeGovernanceTest {
    private val user = "11111111-1111-4111-8111-111111111111"
    private val partner = "22222222-2222-4222-8222-222222222222"

    @Test fun authorityMustMatchActiveWorkspace() {
        val row = JSONObject().put("id",partner).put("status","pending").put("is_admin_required",false)
            .put("approver_id",user).put("organization_type","pharmacie").put("organization_id",partner)
        val admin = NaxaProfile(user,"admin",true)
        val owner = NaxaProfile(user,"promoteur",true)
        val spd = NaxaProfile(user,"prestations",true,activePartnerId = partner,activeWorkspace = "partner")
        assertFalse(canDecideCumul(admin,row))
        assertTrue(canDecideCumul(owner,row))
        assertFalse(canDecideCumul(owner.copy(userId = partner),row))
        assertFalse(canDecideCumul(owner.copy(activeWorkspace = "client"),row))
        row.put("organization_type","spd")
        assertTrue(canDecideCumul(spd,row))
        assertFalse(canDecideCumul(spd.copy(activePartnerId = user),row))
        row.put("is_admin_required",true)
        assertFalse(canDecideCumul(spd,row))
        assertTrue(canDecideCumul(admin,row))
        assertFalse(canDecideCumul(admin,row.put("status","approved")))
    }

    @Test fun explicitFlagOverridesDemoPattern() {
        val office = JSONObject().put("nom","Pharmacie Démo")
        assertFalse(isOperationalOffice(office))
        assertTrue(isOperationalOffice(office.put("est_demo",false)))
        assertFalse(isOperationalOffice(office.put("est_demo",true)))
        assertTrue(isOperationalOffice(JSONObject().put("nom","Pharmacie Testard")))
    }

    @Test fun recallChecksAndNullReference() {
        val args = recallArgs(listOf(" Produit "," Lot "," ","Motif","Consigne"))
        assertTrue(args.isNull("p_reference_avis"))
        assertEquals("Lot",args.getString("p_numero_lot"))
        assertThrows(IllegalArgumentException::class.java) { recallArgs(listOf("Produit"," ","","Motif","Consigne")) }
        assertThrows(IllegalArgumentException::class.java) { recallArgs(listOf("Produit","1","","Bref","Consigne")) }
    }

    @Test fun conventionUsesTrimmedSha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",conventionHash(" abc\n"))
    }
}
