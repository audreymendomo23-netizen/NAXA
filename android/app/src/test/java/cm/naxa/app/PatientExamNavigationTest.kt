package cm.naxa.app

import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class PatientExamNavigationTest {
    private val user="edba7e9a-7dc8-407a-be6b-154770b5b468"
    private val other="b78f3e4d-6ba0-429f-a703-5e1f5aa57f07"
    private val center="295fd88a-98fd-42a0-aa2c-8a2550104115"
    private val appointment="c0263540-8943-4ddd-9fb3-fae45ea70839"
    private val thread="670051bd-7d79-48db-99d0-5b33b5376748"
    @Test fun notificationTargetsRequireMatchingAccountAndTypedObject() {
        val alert=NaxaNotificationItem(thread,user,"message","","",thread,null,appointment,null,null,"")
        assertEquals(PatientNotificationTarget.PharmacyThread(thread),alert.patientTarget(user))
        assertEquals(PatientNotificationTarget.Order(appointment),alert.copy(type="delivery_arrived").patientTarget(user))
        assertEquals(PatientNotificationTarget.Exam(appointment),examNotificationTarget(appointment))
        assertNull(examNotificationTarget("invalid"))
        assertNull(alert.patientTarget(other))
        assertNull(alert.copy(type="thread_unrelated").patientTarget(user))
        assertNull(alert.copy(threadId=null).patientTarget(user))
        assertNull(alert.copy(type="reservation_status",reservationId=null).patientTarget(user))
    }
    @Test fun bookOwnerCreatesOneThreadAndOpensPersistedExchange() = runBlocking {
        var stored:JSONObject?=null
        var message:JSONObject?=null
        var opened=0
        val repo=PatientExamThreadRepository(user,true,{ table,_,filters ->
            when(table) {
                "exam_appointments" -> {
                    assertTrue(filters.contains("client_id" to "eq.$user"))
                    listOf(JSONObject().put("id",appointment).put("client_id",user).put("center_id",center).put("status","booked"))
                }
                "exam_conversations" -> listOfNotNull(stored)
                "exam_messages" -> listOfNotNull(message)
                else -> error(table)
            }
        },{ table,data,returnRow ->
            when(table) {
                "exam_conversations" -> {
                    assertTrue(returnRow)
                    opened++
                    stored=data.put("id",thread)
                    listOf(requireNotNull(stored))
                }
                "exam_messages" -> {
                    assertFalse(returnRow)
                    message=data.put("id","9095d25c-e113-43bd-9d50-652f1d32a53e")
                    emptyList()
                }
                else -> error(table)
            }
        })
        assertEquals(thread,repo.openOrCreate(appointment,"Préparation"))
        assertEquals(thread,repo.openOrCreate(appointment,"Préparation"))
        assertEquals(1,opened)
        repo.send(thread,"Question")
        assertEquals("Question",repo.messages(thread).second.single().getString("body"))
        assertEquals(user,message?.getString("sender_id"))
        stored?.put("status","closed")
        assertTrue(runCatching { repo.send(thread,"Plus rien") }.isFailure)
        assertEquals("Question",repo.messages(thread).second.single().getString("body"))
    }
    @Test fun mismatchedAccountAndRoleNeverReadMessagesOrWrite() = runBlocking {
        val read:suspend (String,String,Array<out Pair<String,String>>) -> List<JSONObject> = { table,_,_->
            check(table!="exam_messages")
            listOf(JSONObject().put("id",if(table=="exam_conversations") thread else appointment)
                .put("client_id",other).put("center_id",center).put("status","open"))
        }
        val write:suspend (String,JSONObject,Boolean)->List<JSONObject> = { _,_,_->error("Unexpected write") }
        val client=PatientExamThreadRepository(user,true,read,write)
        val visitor=PatientExamThreadRepository(user,false,{ _,_,_->error("Unexpected read") },write)
        assertTrue(runCatching { client.openOrCreate(appointment,"Question") }.isFailure)
        assertTrue(runCatching { client.messages(thread) }.isFailure)
        assertTrue(runCatching { client.send(thread,"Question") }.isFailure)
        assertTrue(runCatching { visitor.appointments() }.isFailure)
        assertTrue(runCatching { visitor.notifications() }.isFailure)
    }
}
