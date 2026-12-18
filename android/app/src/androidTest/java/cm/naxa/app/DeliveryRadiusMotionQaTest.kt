package cm.naxa.app

import android.animation.ValueAnimator
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import java.util.concurrent.atomic.AtomicReference
import androidx.compose.material3.Slider
import androidx.compose.foundation.layout.fillMaxWidth
import kotlin.math.roundToInt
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

    private fun seek(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.className?.toString() == "android.widget.SeekBar") return node
        return (0 until node.childCount).firstNotNullOfOrNull { seek(node.getChild(it)) }
    }

    private fun setProgress(value: Float) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        deviceWaitForSeekValue(instrumentation, value, invert = true)
        val node = requireNotNull(seek(instrumentation.uiAutomation.rootInActiveWindow))
        assertTrue("Accessible SetProgress action for $value", node.performAction(
            AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
            Bundle().apply { putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE, value) }
        ))
        deviceWaitForSeekValue(instrumentation, value)
    }

    private fun deviceWaitForSeekValue(inst: android.app.Instrumentation, value: Float, invert: Boolean = false) {
        val limit = android.os.SystemClock.elapsedRealtime() + 8000
        var observed: Float? = null
        while (android.os.SystemClock.elapsedRealtime() < limit) {
            observed = seek(inst.uiAutomation.rootInActiveWindow)?.rangeInfo?.current
            if (observed != null && ((kotlin.math.abs(observed - value) < .0001f) != invert)) return
            android.os.SystemClock.sleep(160)
        }
        fail("Accessibility range expected ${if (invert) "not " else ""}$value; saw $observed")
    }

    @Test fun radiusAccessibilityRange() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(inst)
        ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NaxaTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                        Column(Modifier.padding(24.dp)) {
                            var radius by remember { mutableIntStateOf(18) }
                            Text("Rayon de livraison · $radius km")
                            VelocityTiltSlider(radius, { radius = it }, enabled = true)
                        }
                    } }
                }
            }
            assertTrue(device.wait(Until.hasObject(By.text("Rayon de livraison · 18 km")), 15000))
            val control = device.findObject(By.clazz("android.widget.SeekBar"))
            assertEquals("Rayon de livraison", control.contentDescription)
            setProgress(50f)
            assertTrue(device.wait(Until.hasObject(By.text("Rayon de livraison · 50 km")), 8000))
            setProgress(1f)
            assertTrue(device.wait(Until.hasObject(By.text("Rayon de livraison · 1 km")), 8000))
            assertEquals("One native accessibility range", 1, device.findObjects(By.clazz("android.widget.SeekBar")).size)
            assertFalse(device.hasObject(By.text("1 km")))
        }
    }

    @Test fun existingMeasurementsSelector() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(inst)
        ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NaxaTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                        CareTrend(listOf(10.5f, 13f, 17.25f), 10f, 20f, "mm")
                    } }
                }
            }
            assertTrue(device.wait(Until.hasObject(By.text("Mesure 3 sur 3")), 15000))
            assertEquals(1, device.findObjects(By.clazz("android.widget.SeekBar")).size)
            setProgress(0f)
            assertTrue(device.wait(Until.hasObject(By.text("Mesure 1 sur 3")), 6000))
            assertEquals("Decorative bubble must not create a second announcement", 1, device.findObjects(By.text("10.5 mm")).size)
            setProgress(1f)
            assertTrue(device.wait(Until.hasObject(By.text("Mesure 2 sur 3")), 6000))
            val file = File(inst.targetContext.filesDir, "delivery-radius-proof").apply { mkdirs() }
            val mode=InstrumentationRegistry.getArguments().getString("motion")
            assertTrue(device.takeScreenshot(File(file, "trend-$mode.png")))
        }
    }

    @Test fun materialRawDiagnostic() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(inst)
        val value = AtomicReference<Float>(18f)
        val width = AtomicReference<Rect>()
        ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NaxaTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                        Column(Modifier.padding(24.dp)) {
                            var shown by remember { mutableStateOf(18f) }
                            Text("Diagnostic curseur")
                            Slider(shown, { shown = it; value.set(it) },
                                valueRange = 1f..50f, steps = 48,
                                modifier = Modifier.fillMaxWidth().onGloballyPositioned { coords ->
                                    val physical = coords.boundsInWindow()
                                    width.set(Rect(physical.left.roundToInt(), physical.top.roundToInt(),
                                        physical.right.roundToInt(), physical.bottom.roundToInt()))
                                })
                        }
                    } }
                }
            }
            assertTrue(device.wait(Until.hasObject(By.text("Diagnostic curseur")), 15000))
            assertTrue(device.wait(Until.hasObject(By.clazz("android.widget.SeekBar")), 10000))
            val accessible = device.findObject(By.clazz("android.widget.SeekBar")).visibleBounds
            val physical = requireNotNull(width.get())
            device.click(accessible.right - 1, physical.centerY())
            device.waitForIdle()
            val semanticEdge = value.get()
            device.click(physical.right - 2, physical.centerY())
            device.waitForIdle()
            val physicalEdge = value.get()
            setProgress(1f); device.waitForIdle()
            assertEquals(1f, value.get(), .00001f)
            setProgress(50f); device.waitForIdle()
            val actionEdge = value.get()
            android.util.Log.i("NaxaRadiusQA", "RADIUS_RAW: accessible=$accessible physical=$physical accessibility-edge-value=$semanticEdge physical-edge-value=$physicalEdge SetProgress-value=$actionEdge")
            assertEquals("Physical track end yields Float 50", 50f, physicalEdge, .00001f)
            assertEquals("Accessible range action yields Float 50", 50f, actionEdge, .00001f)
        }
    }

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
        val controlBounds = AtomicReference<Rect>()
        ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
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
                                VelocityTiltSlider(radius, { radius = it }, enabled = enabled,
                                    modifier = Modifier.onGloballyPositioned { coords ->
                                        val box = coords.boundsInWindow()
                                        controlBounds.set(Rect(box.left.roundToInt(), box.top.roundToInt(), box.right.roundToInt(), box.bottom.roundToInt()))
                                    })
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
                val found = device.wait(Until.hasObject(By.text("Rayon de livraison · $km km")), 15000)
                assertTrue("Visible accessible value: $km km (observed ${runCatching { currentRadius() }.getOrNull()} km)", found)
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
            val physical = requireNotNull(controlBounds.get())
            scenario.onActivity { activity ->
                val root = activity.window.decorView
                val safe = root.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.systemGestures())
                android.util.Log.i("NaxaRadiusQA", "$slug geometry root=${root.width} physical=$physical accessible=$bounds systemGestures=$safe oldReverseStartX=${physical.right - 8}")
            }
            val firstThumbX = physical.left + (physical.width() * 17 / 49)
            assertTrue("Injected rightwards gesture", device.swipe(firstThumbX, bounds.centerY(), physical.right - 4, bounds.centerY(), 35))
            device.waitForIdle()
            val draggedRight = currentRadius()
            android.util.Log.i("NaxaRadiusQA", "$slug rightwards drag ended at $draggedRight km, bounds=$bounds")
            assertTrue("Rightwards drag must increase radius from 18 km; got $draggedRight", draggedRight > 27)
            device.click(physical.right - 2, bounds.centerY())
            awaitValue(50)
            val right = proof("50km")
            assertTrue("Bubble tracks value to the right", right > origin + bounds.width() / 5)
            // Test the backward drag from an interior track detent; qualify 50
            // separately. Record system gesture insets instead of assuming them.
            setProgress(42f)
            awaitValue(42)
            val interiorThumbX = physical.left + (physical.width() * 41 / 49)
            assertTrue("Injected leftwards gesture", device.swipe(interiorThumbX, bounds.centerY(), physical.left + 16, bounds.centerY(), 35))
            device.waitForIdle()
            val draggedLeft = currentRadius()
            android.util.Log.i("NaxaRadiusQA", "$slug leftwards drag ended at $draggedLeft km")
            assertTrue("Leftwards drag must decrease radius from 42 km; got $draggedLeft", draggedLeft < 34)
            device.click(physical.left + 2, bounds.centerY())
            awaitValue(1)
            val left = proof("1km")
            assertTrue("Bubble tracks value to the left", left < origin - bounds.width() / 8)
            assertEquals("No save from gestures",0,saves.get())
            setProgress(50f)
            awaitValue(50)
            setProgress(1f)
            awaitValue(1)
            assertEquals("No save from the accessibility action", 0, saves.get())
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
