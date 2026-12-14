package cm.naxa.app
import org.junit.Assert.*
import org.junit.Test

class PushConsentTest {
    @Test fun sameRecipient() = assertTrue(acceptPush("a","a","a",true))
    @Test fun revoked() = assertFalse(acceptPush("a","a","a",false))
    @Test fun logout() = assertFalse(acceptPush("a",null,"a",true))
    @Test fun switched() = assertFalse(acceptPush("b","b","a",true))
    @Test fun unbound() = assertFalse(acceptPush(null,"a","a",true))
    @Test fun oldMessage() = assertFalse(acceptPush("a","a",null,true))
    @Test fun categories() {
        assertEquals("naxa_fcm_messages",pushChannelId("message"))
        assertEquals("naxa_fcm_calls",pushChannelId("call"))
        assertEquals("naxa_fcm_reminders",pushChannelId("reminder"))
        assertEquals("naxa_fcm_delivery",pushChannelId("delivery"))
        assertEquals("naxa_fcm_general",pushChannelId("reservation"))
        assertEquals("naxa_fcm_alerts",pushChannelId(null))
    }
}
