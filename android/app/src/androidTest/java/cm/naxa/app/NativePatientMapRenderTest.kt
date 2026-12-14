package cm.naxa.app

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import java.util.concurrent.atomic.AtomicInteger
import androidx.activity.compose.setContent
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NativePatientMapRenderTest {
    @Test fun consentRenderAndHideRealMap() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        device.waitForIdle()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val markerColor = AtomicInteger()
            val ringOffset = AtomicInteger()
            scenario.onActivity { activity ->
                activity.setContent {
                    markerColor.set(MaterialTheme.colorScheme.primary.toArgb())
                    ringOffset.set(with(LocalDensity.current) { 7.dp.roundToPx() })
                    NativePatientDeliveryMap(4.05, 9.7, "lab-map")
                }
            }
            assertTrue("Consentement cartographique visible après démarrage",device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 30000))
            assertFalse(device.hasObject(By.descStartsWith("Carte chargée")))
            device.findObject(By.text("Afficher la carte dans NAXA")).click()
            fun assertRendered(zoom: Int) {
                val description = "Carte chargée, position du livreur, zoom $zoom"
                assertTrue("All visible real OSM raster tiles must decode and render at zoom $zoom",
                    device.wait(Until.hasObject(By.desc(description)), 120000))
                val bounds = device.findObject(By.desc(description)).visibleBounds
                device.waitForIdle()
                // Pixel proof of the actual marker, not just a semantic label.
                val screenshot = File(instrumentation.targetContext.cacheDir, "map-proof.png")
                try {
                    assertTrue(device.takeScreenshot(screenshot))
                    val image = BitmapFactory.decodeFile(screenshot.path)
                    assertNotNull(image)
                    val x = bounds.centerX()
                    val y = bounds.centerY()
                    fun checkColor(dx: Int, expected: Int) {
                        val pixel = image.getPixel(x + dx, y)
                        for (shift in listOf(0, 8, 16)) {
                            val delta = ((pixel ushr shift) and 255) - ((expected ushr shift) and 255)
                            assertTrue("Marker color mismatch at offset $dx, zoom $zoom", kotlin.math.abs(delta) <= 8)
                        }
                    }
                    // White centre (3 dp), primary ring (3–10 dp), white rim (10–13 dp).
                    checkColor(0, Color.WHITE)
                    val radius = ringOffset.get()
                    assertTrue(radius > 0)
                    checkColor(radius, markerColor.get())
                    checkColor(-radius, markerColor.get())
                    image.recycle()
                } finally { screenshot.delete() }
            }
            assertRendered(16)
            device.findObject(By.text("Zoom +")).click()
            assertRendered(17)
            device.findObject(By.text("Masquer la carte")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 10000))
            assertFalse(device.hasObject(By.descStartsWith("Carte chargée")))
        }
    }

    @Test fun visibleTileGeometry() {
        val tiles = DeliveryTilePlan.visible(4.05, 9.7, 16, IntSize(512, 260), 256)
        assertTrue(tiles.isNotEmpty())
        assertTrue(tiles.size <= 9)
        assertTrue(tiles.all { it.x in 0 until (1 shl 16) && it.y in 0 until (1 shl 16) })
        assertTrue(tiles.any { it.left <= 256 && it.left + 256 > 256 && it.top <= 130 && it.top + 256 > 130 })
        val wrapped = DeliveryTilePlan.visible(0.0, 180.0, 16, IntSize(512, 260), 256)
        assertTrue(wrapped.any { it.x == 0 })
        assertTrue(wrapped.any { it.x == (1 shl 16) - 1 })
    }
}
