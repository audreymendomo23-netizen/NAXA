package cm.naxa.app

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import org.junit.Assert.*
import org.junit.Test

class NaxaSupportSignalQueueTest {
    @Test fun signalsKeepTheirArrivalOrderAcrossSuspensions() = runBlocking {
        val queue=NaxaSupportSignalQueue<String>(4)
        assertTrue(queue.offer("offer"))
        assertTrue(queue.offer("candidate"))
        assertTrue(queue.offer("candidate2"))
        queue.close()
        val received=mutableListOf<String>()
        queue.consume { value -> delay(1); received.add(value) }
        assertEquals(listOf("offer","candidate","candidate2"),received)
        assertFalse(queue.offer("late"))
    }
    @Test fun overflowIsExplicitAndDoesNotEvictExistingSignals() = runBlocking {
        val queue=NaxaSupportSignalQueue<String>(2)
        assertTrue(queue.offer("offer"))
        assertTrue(queue.offer("candidate"))
        assertFalse(queue.offer("overflow"))
        queue.close()
        val received=mutableListOf<String>()
        queue.consume { received.add(it) }
        assertEquals(listOf("offer","candidate"),received)
    }
}
