package cm.naxa.app
import org.junit.Assert.*
import org.junit.Test

class PatientPrescriptionFileTest {
    @Test fun acceptsPdfOnlyWhenSignatureMatches() {
        val pdf="%PDF-1.7\nfixture".toByteArray()
        assertEquals("pdf",PatientPrescriptionFile.extension("application/pdf",pdf))
        assertNull(PatientPrescriptionFile.extension("image/jpeg",pdf))
        assertNull(PatientPrescriptionFile.extension("application/pdf","fixture".toByteArray()))
    }
    @Test fun rejectsEmptyAndOversized() {
        assertNull(PatientPrescriptionFile.extension("application/pdf",byteArrayOf()))
        assertNull(PatientPrescriptionFile.extension("application/pdf",ByteArray(PatientPrescriptionFile.MAX+1)))
    }
    @Test fun acceptsSafeRasterTypes() {
        assertEquals("jpg",PatientPrescriptionFile.extension("image/jpeg",byteArrayOf(-1,-40,-1,1)))
        assertEquals("png",PatientPrescriptionFile.extension("image/png",byteArrayOf(-119,80,78,71,13,10,26,10,1)))
        assertNull(PatientPrescriptionFile.extension("image/svg+xml","<svg />".toByteArray()))
    }
}
