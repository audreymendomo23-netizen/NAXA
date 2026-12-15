package cm.naxa.app

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import android.os.SystemClock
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
            val mapHeight = AtomicInteger()
            scenario.onActivity { activity ->
                activity.setContent {
                    MaterialTheme {
                        markerColor.set(MaterialTheme.colorScheme.primary.toArgb())
                        ringOffset.set(with(LocalDensity.current) { 7.dp.roundToPx() })
                        mapHeight.set(with(LocalDensity.current) { 300.dp.roundToPx() })
                        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                            NativePatientDeliveryMap(4.05, 9.7, "lab-map")
                        }
                    }
                }
            }
            assertTrue("Consentement cartographique visible après démarrage",device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 30000))
            assertFalse(device.hasObject(By.descStartsWith("Carte chargée")))
            device.findObject(By.text("Afficher la carte dans NAXA")).click()
            fun assertRendered(zoom: Int) {
                val description = "Carte chargée, position du livreur, zoom $zoom"
                assertTrue("All visible real OSM raster tiles must decode and render at zoom $zoom",
                    device.wait(Until.hasObject(By.desc(description)), 120000))
                // Semantics can appear before the rendered frame reaches the compositor.
                // Measure the same three exact pixels, on a fully visible canvas, after
                // a bounded wait for two successive matching screenshots.
                val screenshot = File(instrumentation.targetContext.cacheDir, "map-proof.png")
                val deadline = SystemClock.elapsedRealtime() + 10_000
                var matchingFrames = 0
                var evidence = "no screenshot"
                try {
                    while (SystemClock.elapsedRealtime() < deadline && matchingFrames < 2) {
                        device.waitForIdle()
                        val bounds = device.findObject(By.desc(description))?.visibleBounds
                        val radius = ringOffset.get()
                        if (bounds == null || radius <= 0 || kotlin.math.abs(bounds.height() - mapHeight.get()) > 1) {
                            evidence = "map not fully visible; height=" + bounds?.height() + ", expected=" + mapHeight.get()
                            matchingFrames = 0
                        } else if (device.takeScreenshot(screenshot)) {
                            val image = BitmapFactory.decodeFile(screenshot.path)
                            if (image != null) {
                                try {
                                    val x = bounds.centerX()
                                    val y = bounds.centerY()
                                    if (x - radius >= 0 && x + radius < image.width && y in 0 until image.height) {
                                        val pixels = listOf(image.getPixel(x,y),image.getPixel(x-radius,y),image.getPixel(x+radius,y))
                                        val expected = listOf(Color.WHITE,markerColor.get(),markerColor.get())
                                        val match = pixels.zip(expected).all { (actual,target) ->
                                            listOf(0,8,16).all { shift ->
                                                kotlin.math.abs(((actual ushr shift) and 255)-((target ushr shift) and 255)) <= 8
                                            }
                                        }
                                        evidence = "center/rings=" + pixels.joinToString(",") { "%08x".format(it) } +
                                            " expected=" + expected.joinToString(",") { "%08x".format(it) } +
                                            " bounds=" + bounds.toShortString()
                                        matchingFrames = if (match) matchingFrames + 1 else 0
                                    } else {
                                        matchingFrames = 0
                                        evidence = "marker outside screenshot"
                                    }
                                } finally { image.recycle() }
                            } else {
                                matchingFrames = 0
                                evidence = "screenshot decode failed"
                            }
                        } else {
                            matchingFrames = 0
                            evidence = "screenshot failed"
                        }
                        if (matchingFrames < 2) SystemClock.sleep(250)
                    }
                    assertEquals("Marker color mismatch at zoom $zoom: $evidence",2,matchingFrames)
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
