package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class AlphaLabTest {
    @Test fun pastedCodeSupportsBothFormats() {
        assertEquals("0123",demoDigits("01-23 456",4))
        assertEquals("012345",demoDigits("01-23 456",6))
        assertEquals("",demoDigits("abcd",4))
    }
    @Test fun roleAndDomainSplitAllNotificationScenarios() {
        val all = demoNoticeIds(0,0)
        assertEquals(1000,all.size)
        val segmented = (1..10).flatMap { role ->
            (1..10).flatMap { domain -> demoNoticeIds(role,domain).also { assertEquals(10,it.size) } }
        }
        assertEquals(all,segmented)
        assertEquals(100,demoNoticeIds(0,9).size)
        assertEquals(100,demoNoticeIds(3,0).size)
    }
    @Test fun directoryOnlyNavigatesLocally() {
        val routes=labDirectoryLinks()
        assertEquals(45,routes.size)
        assertTrue(routes.values.flatten().all { it in routes })
        assertTrue("paiement" in routes.getValue("vente"))
        assertTrue("ticket" in routes.getValue("historique"))
    }
}
