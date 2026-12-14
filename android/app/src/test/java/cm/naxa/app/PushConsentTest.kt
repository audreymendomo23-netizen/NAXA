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
}
