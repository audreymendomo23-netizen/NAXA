package cm.naxa.app

import org.junit.Assert.assertEquals
import org.junit.Test

class MotionDetentTest {
    @Test fun rawMaterialRoundingKeepsExactWholeDetents() {
        assertEquals(50, nearestMotionDetent(49.999996f, 1, 50))
        assertEquals(1, nearestMotionDetent(.9999999f, 1, 50))
        assertEquals(17, nearestMotionDetent(16.999998f, 1, 50))
        assertEquals(50, nearestMotionDetent(50.000004f, 1, 50))
    }

    @Test fun chartSelectionKeepsBothEndsAndIntIndex() {
        assertEquals(0, nearestMotionDetent(-.01f, 0, 2))
        assertEquals(1, nearestMotionDetent(1.000001f, 0, 2))
        assertEquals(2, nearestMotionDetent(1.999999f, 0, 2))
        assertEquals(2, nearestMotionDetent(3f, 0, 2))
    }
}
