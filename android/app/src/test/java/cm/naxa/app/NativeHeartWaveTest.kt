package cm.naxa.app

import org.junit.Assert.*
import org.junit.Test

class NativeHeartWaveTest {
    private val points = (0..20).map { it / 20f }

    @Test fun endpointsAreStableAndOutflowIsFaster() {
        assertTrue(points.all { nativeHeartWaveY(0f, it) == 1f })
        assertTrue(points.all { nativeHeartWaveY(1f, it) == 0f })
        assertEquals(800, NativeHeartFillMillis)
        assertEquals(250, NativeHeartDrainMillis)
        assertTrue(NativeHeartDrainMillis in 1 until NativeHeartFillMillis)
    }

    @Test fun intermediateSurfaceWavesAndDampsWithoutOvershoot() {
        fun amplitude(fill: Float): Float {
            val values = points.map { nativeHeartWaveY(fill, it) }
            assertTrue(values.all { it in 0f..1f })
            return values.maxOrNull()!! - values.minOrNull()!!
        }
        assertTrue(amplitude(.5f) > .15f)
        assertTrue(amplitude(.04f) < .01f)
        assertTrue(amplitude(.96f) < .01f)
    }
}
