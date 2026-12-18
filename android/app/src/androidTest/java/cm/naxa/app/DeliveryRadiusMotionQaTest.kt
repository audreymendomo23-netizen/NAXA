package cm.naxa.app

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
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
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class DeliveryRadiusMotionQaTest {
    @Test fun narrowLight() = qualify("light")
    @Test fun narrowDark() = qualify("dark")

    private fun qualify(appearance: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val motion = when (InstrumentationRegistry.getArguments().getString("motion")) {
            "on" -> true
            "off" -> false
            else -> error("Provide instrumentation flag motion=on|off")
        }
        val device = UiDevice.getInstance(instrumentation)
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        val proofDir = File(instrumentation.targetContext.filesDir, "delivery-radius-proof").apply { mkdirs() }
        val background = AtomicInteger()
        val saves = AtomicInteger()
        val sliderSelector = By.clazz("android.widget.SeekBar")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertEquals("System animator setting", motion, ValueAnimator.areAnimatorsEnabled())
                activity.getSharedPreferences("naxa_display", 0).edit().putString("appearance", appearance).commit()
                activity.setContent {
                    NaxaTheme {
                        background.set(MaterialTheme.colorScheme.inverseSurface.toArgb())
                        var radius by remember { mutableIntStateOf(18) }
                        var enabled by remember { mutableStateOf(true) }
                        Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                            Column(Modifier.padding(24.dp)) {
                                Text("Rayon de livraison · $radius km")
                                VelocityTiltSlider(radius, { radius = it }, enabled = enabled)
                                Button({ saves.incrementAndGet() }, enabled = enabled) { Text("Enregistrer la zone") }
                                Button({ enabled = false }) { Text("Désactiver le curseur (recette)") }
                            }
                        }
                    }
                }
            }
            val slug = appearance + if (motion) "-motion" else "-reduced"
            fun readBounds(): Rect {
                assertTrue("Exactly one native range control", device.wait(Until.hasObject(sliderSelector), 15000))
                return device.findObject(sliderSelector).visibleBounds
            }
            fun currentRadius(): Int {
                val label = device.findObject(By.textStartsWith("Rayon de livraison · "))?.text
                return label.orEmpty().substringAfter("· ").substringBefore(" km").toIntOrNull()
                    ?: error("Missing selected radius (label=$label)")
            }
            fun awaitValue(km: Int) {
                assertTrue("Visible accessible value: $km km (started from ${currentRadius()} km)",
                    device.wait(Until.hasObject(By.text("Rayon de livraison · $km km")), 8000))
                assertFalse("Decorative bubble must not be announced twice", device.hasObject(By.text("$km km")))
            }
            fun proof(name: String): Int {
                device.waitForIdle()
                val rect = readBounds()
                val file = File(proofDir, "$slug-$name.png")
                // Avoid sampling a previous frame on a busy runner.
                Thread.sleep(350)
                assertTrue("Capture $name", device.takeScreenshot(file))
                val bitmap = requireNotNull(BitmapFactory.decodeFile(file.absolutePath))
                return try {
                    val boxTop = (rect.top - 2 * rect.height()).coerceAtLeast(0)
                    val color = background.get()
                    val xs = mutableListOf<Int>()
                    for (y in boxTop until rect.top.coerceAtMost(bitmap.height)) {
                        for (x in rect.left.coerceAtLeast(0) until rect.right.coerceAtMost(bitmap.width)) {
                            if ((bitmap.getPixel(x,y) and 0xffffff) == (color and 0xffffff)) xs.add(x)
                        }
                    }
                    assertTrue("Rendered radius bubble visible over range ($slug $name)", xs.size > 70)
                    val left = xs.minOrNull()!!
                    val right = xs.maxOrNull()!!
                    assertTrue("Bubble remains inside the range container", left >= rect.left && right < rect.right)
                    (left + right) / 2
                } finally { bitmap.recycle() }
            }
            awaitValue(18)
            val bounds = readBounds()
            assertEquals(1, device.findObjects(sliderSelector).size)
            assertTrue(device.findObject(sliderSelector).isEnabled)
            val origin = proof("18km")
            val firstThumbX = bounds.left + (bounds.width() * 17 / 49)
            assertTrue("Injected rightwards gesture", device.swipe(firstThumbX, bounds.centerY(), bounds.right - 4, bounds.centerY(), 35))
            device.waitForIdle()
            val draggedRight = currentRadius()
            android.util.Log.i("NaxaRadiusQA", "$slug rightwards drag ended at $draggedRight km, bounds=$bounds")
            assertTrue("Rightwards drag must increase radius from 18 km; got $draggedRight", draggedRight > 27)
            device.click(bounds.right - 1, bounds.centerY())
            awaitValue(50)
            val right = proof("50km")
            assertTrue("Bubble tracks value to the right", right > origin + bounds.width() / 5)
            assertTrue("Injected leftwards gesture", device.swipe(bounds.right - 8, bounds.centerY(), bounds.left + 4, bounds.centerY(), 35))
            device.waitForIdle()
            val draggedLeft = currentRadius()
            android.util.Log.i("NaxaRadiusQA", "$slug leftwards drag ended at $draggedLeft km")
            assertTrue("Leftwards drag must decrease radius from 50 km; got $draggedLeft", draggedLeft < 40)
            device.click(bounds.left + 1, bounds.centerY())
            awaitValue(1)
            val left = proof("1km")
            assertTrue("Bubble tracks value to the left", left < origin - bounds.width() / 8)
            assertEquals("No save from gestures",0,saves.get())
            device.findObject(By.text("Enregistrer la zone")).click()
            device.waitForIdle()
            assertEquals("Explicit save reaches only the fixture callback", 1, saves.get())
            device.findObject(By.text("Désactiver le curseur (recette)")).click()
            assertFalse("Range disabled when busy",device.findObject(sliderSelector).isEnabled)
            device.swipe(bounds.centerX(), bounds.centerY(), bounds.right - 1, bounds.centerY(), 12)
            awaitValue(1)
            assertEquals(1,saves.get())
        }
    }
}
