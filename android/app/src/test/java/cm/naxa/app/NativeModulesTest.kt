package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NativeModulesTest {
    private val client = NaxaProfile("user","client",true)
    @Test fun clientAndAdminSeparate() {
        assertTrue(availableModules(client).keys.containsAll(listOf("payment","language")))
        assertFalse("staff" in availableModules(client))
        assertTrue("staff" in availableModules(NaxaProfile("user","admin",true,activeWorkspace="admin")))
        assertTrue(availableModules(client.copy(ageVerified=false)).isEmpty())
    }
    @Test fun unresolvedPartnerNeverGetsCenterOrSettings() {
        val denied = client.copy(activeWorkspace="partner",activeRole="partner_context_unresolved",
            activePartnerId="id",activePartnerType="professionnel_domicile")
        assertFalse("reminders" in availableModules(denied))
        assertFalse("exams" in availableModules(denied))
        assertTrue("reminders" in availableModules(denied.copy(activeRole="operator")))
    }
    @Test fun centerScopeIsRequired() {
        val director = client.copy(activeWorkspace="medical_exams",activeRole="directeur")
        assertFalse(centerAssistantAllowed(director))
        assertTrue(centerAssistantAllowed(director.copy(activeCenterId="id")))
        assertFalse(centerAssistantAllowed(director.copy(activeRole="technicien",activeCenterId="id")))
    }
    @Test fun networkBoundaries() {
        for (prefix in listOf("651","654","670","689")) {
            val n = prefix+"000000"
            assertTrue(PaymentChoice(mtn=n).valid())
            assertFalse(PaymentChoice("orange_money",orange=n).valid())
        }
        for (prefix in listOf("655","659","640","690")) {
            val n = prefix+"000000"
            assertFalse(PaymentChoice(mtn=n).valid())
            assertTrue(PaymentChoice("orange_money",orange=n).valid())
        }
        assertTrue(PaymentChoice("cash").valid())
        assertFalse(PaymentChoice(mtn="67").valid())
        assertFalse(PaymentChoice("unknown").valid())
    }
}
