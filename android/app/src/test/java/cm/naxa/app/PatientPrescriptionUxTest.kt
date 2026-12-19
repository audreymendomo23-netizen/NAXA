package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class PatientPrescriptionUxTest {
    @Test fun loadingDoesNotRepresentAnEmptyOrFailedResponse() {
        assertEquals(PrescriptionListState.EMPTY, prescriptionListState(0))
        assertEquals(PrescriptionListState.READY, prescriptionListState(1))
        assertEquals(PrescriptionListState.ERROR, prescriptionListState(0,true))
        assertEquals(PrescriptionListState.ERROR, prescriptionListState(2,true))
        assertNotEquals(PrescriptionListState.LOADING, prescriptionListState(0))
    }
    @Test fun onlyTheCurrentlyListedOfficeCanRemainSelected() {
        val before="A" to "Ancien nom"
        val after="A" to "Nouveau nom"
        assertEquals(after,currentPrescriptionOffice(listOf(after),before) { it.first })
        assertNull(currentPrescriptionOffice(listOf("B" to "Autre"),before) { it.first })
        assertNull(currentPrescriptionOffice(emptyList<Pair<String,String>>(),before) { it.first })
    }
    @Test fun displayNameDoesNotPublishPathsOrProviderControls() {
        assertEquals("Ordonnance médicale.pdf",prescriptionDisplayName("  Ordonnance médicale.pdf "))
        assertEquals("document.png",prescriptionDisplayName("content://test/private/document.png"))
        assertEquals("image.jpg",prescriptionDisplayName("D:\\private\\image.jpg"))
        assertEquals("ab.pdf",prescriptionDisplayName("a\nb.pdf"))
        assertNull(prescriptionDisplayName(null))
        assertNull(prescriptionDisplayName("  "))
        assertEquals(160,prescriptionDisplayName("A".repeat(250))?.length)
    }
}
