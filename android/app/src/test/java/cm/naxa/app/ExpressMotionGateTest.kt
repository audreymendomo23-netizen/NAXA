package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class ExpressMotionGateTest {
    @Test fun stationaryBarcodeIsNeverRepeatedUntilRemoved() {
        val g=ExpressFrameGate()
        assertFalse(g.accept("A",0,true));assertTrue(g.accept("A",120,true))
        assertFalse(g.accept("A",1000,true));assertFalse(g.accept("A",5000,true))
        assertFalse(g.accept(null,5100,true));assertFalse(g.accept(null,5800,true))
        assertFalse(g.accept("A",5900,true));assertTrue(g.accept("A",6020,true))
    }
    @Test fun newBarcodeWaitsForServerConfirmation() {
        val g=ExpressFrameGate()
        assertFalse(g.accept("A",0,true));assertTrue(g.accept("A",120,true))
        assertFalse(g.accept("B",240,false));assertFalse(g.accept("B",360,false))
        assertFalse(g.accept("B",480,true));assertTrue(g.accept("B",600,true))
    }
}
