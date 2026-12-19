package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class NativeExamAgendaTransitionTest {
    private val center="ba000000-0000-4000-8000-000000000001"
    private val appointment="ba000000-0000-4000-8000-000000000002"
    private fun row(status:String)=JSONObject().put("id",appointment).put("center_id",center).put("status",status)

    @Test fun allowedTransitionsAndCenter() {
        ExamAgendaTransition.requireRequest(row("booked"),center,"confirmed")
        ExamAgendaTransition.requireRequest(row("confirmed"),center,"completed")
        for (state in listOf("booked","confirmed"))
            ExamAgendaTransition.requireRequest(row(state),center,"cancelled")
        assertTrue(runCatching { ExamAgendaTransition.requireRequest(row("booked"),center,"completed") }.isFailure)
        assertTrue(runCatching { ExamAgendaTransition.requireRequest(row("cancelled"),center,"confirmed") }.isFailure)
        assertTrue(runCatching { ExamAgendaTransition.requireRequest(row("booked"),appointment,"confirmed") }.isFailure)
    }
    @Test fun requiresExactAuthoritativeResponse() {
        ExamAgendaTransition.requireResponse("\"confirmed\"","confirmed")
        assertTrue(runCatching { ExamAgendaTransition.requireResponse("\"cancelled\"","confirmed") }.isFailure)
        assertTrue(runCatching { ExamAgendaTransition.requireResponse("[]","confirmed") }.isFailure)
        assertTrue(runCatching { ExamAgendaTransition.requireResponse("confirmed","confirmed") }.isFailure)
    }
}
