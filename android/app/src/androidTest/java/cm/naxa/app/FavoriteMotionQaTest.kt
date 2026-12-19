package cm.naxa.app
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FavoriteMotionQaTest {
    @Test fun favoriteOnlyChangesWhenServerConfirms() {
        val inst=InstrumentationRegistry.getInstrumentation()
        val mode=InstrumentationRegistry.getArguments().getString("motion") ?: "on"
        assertEquals(if (mode=="on") 1f else 0f, Settings.Global.getFloat(
            inst.targetContext.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, -1f), .001f)
        val device=UiDevice.getInstance(inst)
        val add="Ajouter aux favoris"
        val remove="Retirer des favoris"
        fun labelled(n: AccessibilityNodeInfo?, label: String): Boolean {
            if (n == null) return false
            if (n.text?.toString()?.contains(label)==true || n.contentDescription?.toString()?.contains(label)==true) return true
            return (0 until n.childCount).any { labelled(n.getChild(it),label) }
        }
        fun node(n: AccessibilityNodeInfo?, label: String, enabled: Boolean): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.stateDescription!=null && n.isEnabled==enabled && labelled(n,label) &&
                (!enabled || (n.className?.toString()=="android.widget.Button" && n.isClickable))) return n
            for(i in 0 until n.childCount) node(n.getChild(i),label,enabled)?.let { return it }
            return null
        }
        fun button(label: String, enabled: Boolean): AccessibilityNodeInfo {
            val end = android.os.SystemClock.uptimeMillis() + 8000L
            while (android.os.SystemClock.uptimeMillis() < end) {
                val match = node(inst.uiAutomation.rootInActiveWindow,label,enabled)
                if (match != null) return match
                android.os.SystemClock.sleep(50)
            }
            fun inspect(n: AccessibilityNodeInfo?, depth: Int=0) {
                if (n == null || depth > 10) return
                if (labelled(n,label) || n.stateDescription!=null)
                    android.util.Log.i("NaxaFavoriteQA", "depth=$depth class=${n.className} enabled=${n.isEnabled} click=${n.isClickable} name=${n.contentDescription} text=${n.text} state=${n.stateDescription}")
                for(i in 0 until n.childCount) inspect(n.getChild(i),depth+1)
            }
            val root = inst.uiAutomation.rootInActiveWindow
            android.util.Log.i("NaxaFavoriteQA", "foreground=${device.currentPackageName}, rootPackage=${root?.packageName}, rootClass=${root?.className}")
            val folder = requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
            device.takeScreenshot(File(folder, "favorite-fail-$mode.png"))
            runCatching { device.dumpWindowHierarchy(File(folder, "favorite-fail-$mode.xml")) }
            inspect(root)
            error("Bouton accessible introuvable : $label ; activé=$enabled")
        }
        fun tap(n: AccessibilityNodeInfo) {
            val bounds=android.graphics.Rect()
            n.getBoundsInScreen(bounds)
            assertFalse(bounds.isEmpty)
            device.click(bounds.centerX(),bounds.centerY())
        }
        for (dark in listOf(false,true)) {
            val readGate=CompletableDeferred<Boolean>()
            val addGate=CompletableDeferred<Unit>()
            val removeGate=CompletableDeferred<Unit>()
            val calls=mutableListOf<Boolean>()
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity -> activity.getSharedPreferences("naxa_display", 0).edit().putString("appearance", if (dark) "dark" else "light").apply(); activity.setContent {
                    NaxaTheme { androidx.compose.material3.Surface(Modifier.fillMaxSize()) {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                            NativeProductFavoriteControl("fixture", readSelected={readGate.await()}, writeSelected={
                                calls+=it
                                if(it) addGate.await() else removeGate.await()
                            })
                        }
                    } }
                } }
                assertTrue("Le harnais favori doit être au premier plan", device.wait(Until.hasObject(
                    By.pkg(inst.targetContext.packageName).depth(0)), 12_000))
                assertFalse(button(add,false).isEnabled)
                readGate.complete(false)
                val unfavorite=button(add,true)
                assertEquals("android.widget.Button",unfavorite.className.toString())
                assertEquals("Pas en favori",unfavorite.stateDescription.toString())
                tap(unfavorite)
                assertFalse(button(add,false).isEnabled)
                tap(button(add,false))
                scenario.onActivity { assertEquals(listOf(true),calls) }
                addGate.complete(Unit)
                assertEquals("En favori",button(remove,true).stateDescription.toString())
                val folder=requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
                assertTrue(device.takeScreenshot(File(folder,"favorite-$mode-$dark.png")))
                tap(button(remove,true))
                assertFalse(button(remove,false).isEnabled)
                removeGate.complete(Unit)
                assertEquals("Pas en favori",button(add,true).stateDescription.toString())
                scenario.onActivity { assertEquals(listOf(true,false),calls) }
            }
        }
    }
}
