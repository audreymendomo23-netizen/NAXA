package cm.naxa.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeAdminUniverseStatusTest {
    @Test fun onlyExplicitServerBooleansAreReported() {
        val states=AdminUniverseStatusProjection.decode("""[{"slug":"examens","enabled":true},{"slug":"suivi","enabled":false}]""")
        assertEquals(5,states.size)
        assertEquals(true,states["examens"])
        assertEquals(false,states["suivi"])
        assertNull(states["bebe-maman"])
        assertTrue(AdminUniverseStatusProjection.decode("[]").values.all { it == null })
    }
    @Test fun ambiguousOrMalformedPayloadIsRefused() {
        val p=AdminUniverseStatusProjection
        listOf("""[{"slug":"examens","enabled":true},{"slug":"examens","enabled":false}]""",
            """[{"slug":"suivi","enabled":"true"}]""","""[{"slug":"surprise","enabled":true}]""").forEach {
            assertTrue(runCatching { p.decode(it) }.isFailure)
        }
    }
}
