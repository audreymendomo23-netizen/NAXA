package cm.naxa.app

import android.graphics.BitmapFactory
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
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent { NativePatientDeliveryMap(4.05, 9.7, "lab-map") }
            }
            assertTrue(device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 20000))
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
                    val pixel = image.getPixel(bounds.centerX(), bounds.centerY())
                    assertTrue("Courier marker red pixel missing", android.graphics.Color.red(pixel) > android.graphics.Color.green(pixel) + 40 &&
                        android.graphics.Color.red(pixel) > android.graphics.Color.blue(pixel) + 40)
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
