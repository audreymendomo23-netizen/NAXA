package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NativeStaffSupportTest {
    @Test fun activationRequiresConsentAndMatchingStrongPassword() {
        val valid = "TwelveLetters42"
        assertTrue(validStaffPassword(valid,valid,true))
        assertFalse(validStaffPassword(valid,valid,false))
        assertFalse(validStaffPassword(valid,valid+"!",true))
        for (bad in listOf("Short1",valid.lowercase(),valid.uppercase(),"TwelveLetters",valid.repeat(10)))
            assertFalse(validStaffPassword(bad,bad,true))
    }

    @Test fun internalNotesAndPublicRepliesAreIndependent() {
        val view = setOf("ticket_view_assigned")
        val note = view + "ticket_internal_note"
        val reply = view + "ticket_reply"
        fun allowed(rights: Set<String>, internal: Boolean, status: String = "ouvert") =
            staffCanSend(false,"support_naxa",status,rights,internal)
        assertTrue(allowed(note,true))
        assertFalse(allowed(note,false))
        assertFalse(allowed(reply,true))
        assertTrue(allowed(reply,false))
        assertFalse(allowed(reply - view,false))
        for (status in listOf("resolu","ferme","unknown")) assertFalse(allowed(reply,false,status))
    }

    @Test fun adminMayReplyOnResolvedSupportOnly() {
        assertTrue(staffCanSend(true,"support_naxa","resolu",emptySet(),false))
        assertFalse(staffCanSend(true,"support_naxa","ferme",emptySet(),false))
        assertFalse(staffCanSend(true,"support_naxa","ouvert",emptySet(),true))
        assertFalse(staffCanSend(true,"autre","resolu",emptySet(),false))
    }
}
