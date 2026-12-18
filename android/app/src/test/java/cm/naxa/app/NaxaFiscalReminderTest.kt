package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NaxaFiscalReminderTest {
    @Test fun cutoffsAndDelayedRecovery(){
        assertNull(NaxaFiscalReminder.band(31))
        listOf(30,29,16,15,14,8,7,6,4,3,2,1,0,-1).zip(listOf(30,30,30,15,15,15,7,7,7,3,3,3,0,0)).forEach{(d,want)->
            assertEquals(want,NaxaFiscalReminder.band(d.toLong()))
        }
    }
    @Test fun isolatedPerOwnerRolePharmacyAndVersion(){
        val keys=listOf(
            NaxaFiscalReminder.key("a","comptable","x","doc",1),
            NaxaFiscalReminder.key("b","comptable","x","doc",1),
            NaxaFiscalReminder.key("a","promoteur","x","doc",1),
            NaxaFiscalReminder.key("a","comptable","y","doc",1),
            NaxaFiscalReminder.key("a","comptable","x","doc",2),
            NaxaFiscalReminder.key("a","comptable","x","other",1)
        )
        assertEquals(6,keys.distinct().size)
        assertTrue(keys.all{it.matches(Regex("fiscal-[0-9a-f]{64}"))})
    }
}
