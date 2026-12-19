package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeExamCenterResultPolicyTest {
    private val center="f0000000-0000-4000-8000-000000000001"
    private val result="f0000000-0000-4000-8000-000000000002"
    private val author="f0000000-0000-4000-8000-000000000003"
    private val actor="f0000000-0000-4000-8000-000000000004"
    @Test fun capabilitiesAndIndependentReview() {
        val p=ExamCenterResultPolicy
        assertTrue(p.canDraft("technicien_laboratoire"))
        assertFalse(p.canDraft("directeur"))
        assertEquals(emptyList<String>(),p.next("draft","technicien_laboratoire",author,actor))
        assertEquals(emptyList<String>(),p.next("draft","biologiste",author,author))
        assertEquals(listOf("validated"),p.next("draft","biologiste",author,actor))
        assertEquals(listOf("published","withdrawn"),p.next("validated","radiologue",author,actor))
        assertEquals(listOf("withdrawn"),p.next("published","radiologue",author,actor))
    }
    @Test fun acknowledgementRejectsEmptyOrWrongScope() {
        val p=ExamCenterResultPolicy
        assertTrue(runCatching { p.transitionResponse("[]",result,center,"validated") }.isFailure)
        val exact="""[{"id":"$result","center_id":"$center","status":"validated"}]"""
        p.transitionResponse(exact,result,center,"validated")
        assertTrue(runCatching { p.transitionResponse(exact,result,actor,"validated") }.isFailure)
        assertTrue(runCatching { p.transitionResponse(exact,result,center,"published") }.isFailure)
    }
}
