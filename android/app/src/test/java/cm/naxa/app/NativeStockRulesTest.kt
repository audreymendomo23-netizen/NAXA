package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NativeStockRulesTest {
    @Test fun sendsOnlyNonEmptyDraftAndReceivesOnlyRemainder() {
        assertFalse(NativeStockRules.canSend("brouillon",0))
        assertTrue(NativeStockRules.canSend("brouillon",2))
        assertFalse(NativeStockRules.canSend("envoyee",2))
        assertFalse(NativeStockRules.canReceive("brouillon",2,8,0))
        assertTrue(NativeStockRules.canReceive("envoyee",3,8,0))
        assertTrue(NativeStockRules.canReceive("partielle",5,8,3))
        assertFalse(NativeStockRules.canReceive("partielle",6,8,3))
        assertFalse(NativeStockRules.canReceive("recue",1,8,8))
    }
    @Test fun cannotCrossAssignedPharmaciesOrReplayUnconfirmedMutation() {
        val offices=setOf("source","destination")
        assertTrue(NativeStockRules.canTransfer("source","destination",offices,4,4))
        assertFalse(NativeStockRules.canTransfer("source","source",offices,4,4))
        assertFalse(NativeStockRules.canTransfer("source","outside",offices,4,4))
        assertFalse(NativeStockRules.canTransfer("source","destination",offices,5,4))
        assertFalse(NativeStockRules.canSubmit(true,false))
        assertFalse(NativeStockRules.canSubmit(false,true))
        assertTrue(NativeStockRules.canSubmit(false,false))
    }
    @Test fun workflowsAreMountedInTheAuthorizedStockNavigation() {
        assertEquals(Register.PURCHASES,professionalRegister("pharmacy","magasinier","Accueil"))
        assertEquals(Register.LOTS,professionalRegister("pharmacy","gestionnaire_stock","Péremptions"))
        assertEquals(Register.STOCK_SHIFT,additionalRegisters("pharmacy","magasinier")["Mon service"])
        assertEquals(Register.MOVEMENTS,additionalRegisters("pharmacy","promoteur")["Transferts et écarts"])
        assertNull(additionalRegisters("partner","promoteur")["Transferts et écarts"])
        assertFalse(NativeStockRules.roles.contains("caisse"))
    }
    @Test fun noImplicitZeroCountOrFraction() {
        assertNull(NativeStockRules.quantity("",0,Int.MAX_VALUE))
        assertNull(NativeStockRules.quantity("1.5",0,Int.MAX_VALUE))
        assertNull(NativeStockRules.quantity("-1",0,Int.MAX_VALUE))
        assertNull(NativeStockRules.quantity("2147483648",0,Int.MAX_VALUE))
        assertEquals(0,NativeStockRules.quantity("0",0,Int.MAX_VALUE))
        assertNull(NativeStockRules.quantity("0",1,Int.MAX_VALUE))
    }
}
