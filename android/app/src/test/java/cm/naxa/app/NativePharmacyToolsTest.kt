package cm.naxa.app

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class NativePharmacyToolsTest {
    private val id="96b4bd5c-cf4f-4036-a320-d6dbf8f9eec8"
    private val other="53a61f89-30bc-43b4-b96f-d1e0cb245d82"
    @Test fun toolsRequireActiveRoleAndOffice() {
        val p=NaxaProfile(id,"client",true,"pharmacien",other)
        assertTrue(PharmacyTool.REVIEW in pharmacyTools(p))
        assertFalse(pharmacyToolsAllowed(p.copy(activePharmacyId=null)))
        assertFalse(pharmacyToolsAllowed(p.copy(ageVerified=false)))
        assertFalse(pharmacyToolsAllowed(p.copy(activeWorkspace="client")))
        assertEquals(listOf(PharmacyTool.INBOX),pharmacyTools(p.copy(activeRole="gestionnaire_stock")))
        val owner=NaxaProfile(id,"promoteur",true)
        assertTrue(PharmacyTool.SECURITY in pharmacyTools(owner))
        assertFalse(PharmacyTool.FOLLOW in pharmacyTools(owner))
    }
    @Test fun incompletePrescriptionNeedsReview() {
        val lines=JSONArray()
        assertFalse(prescriptionCanApprove(lines))
        val line=JSONObject().put("designation_prescrite","Produit")
        assertFalse(prescriptionCanApprove(lines.put(line)))
        line.put("quantite_prescrite",1)
        assertTrue(prescriptionCanApprove(lines))
        assertFalse(prescriptionCanApprove(lines.put(JSONObject())))
    }
}
