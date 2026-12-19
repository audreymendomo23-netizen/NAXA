package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)
class NativeAdminUniverseActivationTest {
    @Test fun universeAllowlistAndTrackingFlag() {
        assertEquals(listOf("universe.examens"),AdminUniverseActivation.verificationFlags("examens"))
        assertEquals(listOf("universe.suivi","suivi_connecte"),AdminUniverseActivation.verificationFlags("suivi"))
        assertTrue(runCatching { AdminUniverseActivation.verificationFlags("pharmacie") }.isFailure)
    }
    @Test fun verifiesPersistenceAndRejectsAmbiguousRows() {
        val row=JSONObject().put("flag_key","universe.suivi").put("enabled",true)
        AdminUniverseActivation.checkValue(listOf(row),"universe.suivi",true)
        assertTrue(runCatching { AdminUniverseActivation.checkValue(emptyList(),"universe.suivi",true) }.isFailure)
        assertTrue(runCatching { AdminUniverseActivation.checkValue(listOf(row,row),"universe.suivi",true) }.isFailure)
        assertTrue(runCatching { AdminUniverseActivation.checkValue(listOf(row),"suivi_connecte",true) }.isFailure)
        assertTrue(runCatching { AdminUniverseActivation.checkValue(listOf(row),"universe.suivi",false) }.isFailure)
    }
}
