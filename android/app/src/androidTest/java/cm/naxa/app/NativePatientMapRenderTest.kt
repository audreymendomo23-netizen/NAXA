package cm.naxa.app

import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class NativePatientMapRenderTest {
    private fun findWebView(view: View): WebView? {
        if (view is WebView) return view
        if (view is ViewGroup) for (i in 0 until view.childCount) {
            findWebView(view.getChildAt(i))?.let { return it }
        }
        return null
    }
    @Test fun consentRenderAndHideRealMap() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                // Synthetic point, never a patient's or courier's location.
                activity.setContent { NativePatientDeliveryMap(4.05, 9.7, "lab-map") }
            }
            assertTrue(device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 20000))
            scenario.onActivity { assertNull(findWebView(it.window.decorView)) }
            device.findObject(By.text("Afficher la carte dans NAXA")).click()
            val deadline = System.currentTimeMillis() + 90000
            var rendered = false
            var lastDiagnostic = "no WebView"
            while (!rendered && System.currentTimeMillis() < deadline) {
                val latch = CountDownLatch(1)
                var result = ""
                scenario.onActivity { activity ->
                    val web = findWebView(activity.window.decorView)
                    if (web == null) latch.countDown()
                    else web.evaluateJavascript(
                        "Boolean(document.querySelector('.leaflet-marker-icon') && Array.from(document.querySelectorAll('img.leaflet-tile-loaded')).some(i=>i.complete&&i.naturalWidth>0))"
                    ) { value -> result = value; latch.countDown() }
                }
                latch.await(5, TimeUnit.SECONDS)
                rendered = result == "true"
                if (!rendered) Thread.sleep(2000)
            }
            if (!rendered) {
                val latch = CountDownLatch(1)
                scenario.onActivity { activity ->
                    val web = findWebView(activity.window.decorView)
                    if (web == null) latch.countDown()
                    else web.evaluateJavascript(
                        "JSON.stringify({host:location.hostname,ready:document.readyState,leaflet:!!window.L,map:!!document.querySelector('#map'),marker:document.querySelectorAll('.leaflet-marker-icon').length,tiles:document.querySelectorAll('img.leaflet-tile').length,loaded:Array.from(document.querySelectorAll('img.leaflet-tile')).filter(i=>i.complete&&i.naturalWidth>0).length})"
                    ) { value -> lastDiagnostic = value; latch.countDown() }
                }
                latch.await(5, TimeUnit.SECONDS)
            }
            assertTrue("OSM real tile and marker not rendered; DOM diagnostic: $lastDiagnostic", rendered)
            assertTrue(device.wait(Until.hasObject(By.text("Masquer la carte")), 10000))
            device.findObject(By.text("Masquer la carte")).click()
            assertTrue(device.wait(Until.hasObject(By.text("Afficher la carte dans NAXA")), 10000))
            scenario.onActivity { assertNull(findWebView(it.window.decorView)) }
        }
    }
}
