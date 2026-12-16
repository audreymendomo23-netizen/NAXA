package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream

class NaxaDsfPortalTest {
    @Test fun privateReceiptComparison(){
        val first="%PDF-1.7\nsynthetic A".toByteArray()
        val digest=dsfReceiptDigest(first.inputStream())
        assertEquals(64,digest.length)
        val fragmented=object:ByteArrayInputStream(first){
            override fun read(b:ByteArray,off:Int,len:Int):Int=super.read(b,off,minOf(1,len))
        }
        assertEquals(digest,dsfReceiptDigest(fragmented))
        assertNotEquals(digest,dsfReceiptDigest("%PDF-1.7\nsynthetic B".byteInputStream()))
        for(bad in listOf("","%PDF-","not a PDF","%PDX-123")){
            assertTrue(runCatching{dsfReceiptDigest(bad.byteInputStream())}.isFailure)
        }
        assertEquals("https://teledeclaration-dgi.cm/?d=DSF",NAXA_DSF_PORTAL)
    }

    @Test fun prioritizeSourceErrorsBeforeReview(){
        fun step(vararg x:Int)=dsfNextReviewStep(false,x[0],x[1],x[2],x[3],x[4],x[5],x[6])
        assertTrue(step(-1,0,0,0,0,0,0).contains("incomplets"))
        assertTrue(step(1,1,1,1,1,1,1).contains("origine"))
        assertTrue(step(0,2,1,1,1,1,1).contains("erreurs Excel"))
        assertTrue(step(0,0,1,1,1,1,1).contains("Recalculez"))
        assertTrue(step(0,0,0,1,1,1,1).contains("bilan"))
        assertTrue(step(0,0,0,0,1,1,1).contains("lien"))
        assertTrue(step(0,0,0,0,0,1,0).contains("zéro"))
        assertTrue(step(0,0,0,0,0,0,0).contains("justificatifs"))
        assertTrue(dsfNextReviewStep(true,0,0,0,0,0,0,0).contains("dépôts"))
    }
}
