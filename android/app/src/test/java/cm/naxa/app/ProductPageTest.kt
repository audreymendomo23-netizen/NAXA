package cm.naxa.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ProductPageTest {
    private val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
    private val office="60d53618-988c-4db2-bc72-1a76454acb82"
    @Test fun directLinks() {
        assertEquals(NaxaNativeDeepLink.Product(id,null), NaxaNativeDeepLinks.resolve("/produit/$id","client"))
        assertEquals(NaxaNativeDeepLink.Product(id,office), NaxaNativeDeepLinks.resolve("/offre/$office/$id","client"))
        for (role in listOf("guest","admin","pharmacy","medical_exams","courier")) {
            assertTrue(NaxaNativeDeepLinks.resolve("/offre/$office/$id",role) is NaxaNativeDeepLink.Unsupported)
            assertTrue(NaxaNativeDeepLinks.resolve("/produit/$id",role) is NaxaNativeDeepLink.Unsupported)
        }
    }
    @Test fun malformedLinks() {
        for (path in listOf("/produit/$id/more","/offre/$office","/offre/$office%2F$id","/produit/unknown"))
            assertTrue(NaxaNativeDeepLinks.resolve(path,"client") is NaxaNativeDeepLink.Unsupported)
    }
    @Test fun licensedPhotosOnly() {
        val row=JSONObject().put("photo_path","catalogue/a b.webp").put("photo_licence","test")
        val origin="https://example.org"
        assertNull(verifiedPhotoUrl(row,origin))
        row.put("photo_verifiee_le","2026-12-12")
        assertEquals("$origin/storage/v1/object/public/medicaments/catalogue/a%20b.webp",verifiedPhotoUrl(row,origin))
        assertNull(verifiedPhotoUrl(row,"http://example.org"))
        for (path in listOf("../private","/external","https://example.org/other","a/%2e%2e/b","a?query","")) {
            assertNull(verifiedPhotoUrl(row.put("photo_path",path),origin))
        }
        assertNull(verifiedPhotoUrl(row.put("photo_path","a").put("photo_licence",JSONObject.NULL),origin))
    }
    @Test fun stockAndPrice() {
        val row=JSONObject().put("office",JSONObject().put("id",office).put("nom","A")).put("quantite",50)
        assertNull(currentOffer(row,office))
        row.put("prix",1200)
        assertEquals(NativeCartLimit,currentOffer(row,office)?.maxQuantity)
        assertNull(currentOffer(row,id))
        assertNull(currentOffer(row.put("quantite",0),office))
        assertNull(currentOffer(row.put("quantite",1).put("prix",-1),office))
    }
    @Test fun financialAndDeliveryGates() {
        for(status in listOf(null,"manual_review","awaiting_pair","financially_confirmed_waiting_pos","unknown","not_submitted")) {
            assertFalse(PatientOrderPolicy.canStartPayment(false,status))
            assertEquals(status=="not_submitted",PatientOrderPolicy.canStartPayment(true,status))
        }
        assertFalse(PatientOrderPolicy.canConfirmReceipt("picked_up",null))
        assertFalse(PatientOrderPolicy.canConfirmReceipt("arrived","confirmed"))
        assertTrue(PatientOrderPolicy.canConfirmReceipt("arrived",null))
        assertFalse(PatientOrderPolicy.isPaymentEligible("acceptee","active","a_verifier",null))
    }
}
