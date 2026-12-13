package cm.naxa.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeliveryUxTest {
    @Test fun terminalFailuresAndMissingDataNeverImplyProgress() {
        listOf(null,"failed","cancelled","confirmed","effectue","", "unknown").forEach {
            assertNull(deliveryMilestone(it))
        }
    }
    @Test fun arrivalDoesNotImplyHandover() {
        assertEquals(listOf(0,1,2,3,4),listOf("available","accepted","picked_up","arrived","delivered").map(::deliveryMilestone))
    }
    @Test fun gaugeRequiresValidDenominatorAndPercentage() {
        assertNull(acceptancePercent(null,0.0))
        assertNull(acceptancePercent(0L,0.0))
        assertNull(acceptancePercent(25L,Double.NaN))
        assertNull(acceptancePercent(25L,100.1))
        assertEquals(0.0,requireNotNull(acceptancePercent(25L,0.0)),0.0)
        assertEquals(99.9,requireNotNull(acceptancePercent(1000L,99.9)),0.0)
    }
}
