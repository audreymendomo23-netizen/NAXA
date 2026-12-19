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
        fun text(label: String) = requireNotNull(device.wait(Until.findObject(By.text(label)),8000))
        fun node(n: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
            if (n == null) return null
            if (n.text?.toString()==label && n.stateDescription!=null) return n
            for(i in 0 until n.childCount) node(n.getChild(i),label)?.let { return it }
            return null
        }
        fun button(label: String): AccessibilityNodeInfo {
            text(label)
            device.waitForIdle()
            return requireNotNull(node(inst.uiAutomation.rootInActiveWindow,label))
        }
        for (dark in listOf(false,true)) {
            val readGate=CompletableDeferred<Boolean>()
            val addGate=CompletableDeferred<Unit>()
            val removeGate=CompletableDeferred<Unit>()
            val calls=mutableListOf<Boolean>()
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity -> activity.setContent {
                    MaterialTheme(colorScheme=if(dark) darkColorScheme() else lightColorScheme()) {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
                            NativeProductFavoriteControl("fixture", readSelected={readGate.await()}, writeSelected={
                                calls+=it
                                if(it) addGate.await() else removeGate.await()
                            })
                        }
                    }
                } }
                assertFalse(button(add).isEnabled)
                readGate.complete(false)
                assertTrue(device.wait(Until.hasObject(By.text(add).enabled(true)),8000))
                val unfavorite=button(add)
                assertEquals("android.widget.Button",unfavorite.className.toString())
                assertEquals("Pas en favori",unfavorite.stateDescription.toString())
                text(add).click()
                assertTrue(device.wait(Until.hasObject(By.text(add).enabled(false)),8000))
                assertFalse(button(add).isEnabled)
                val pending=text(add).visibleBounds
                device.click(pending.centerX(),pending.centerY())
                scenario.onActivity { assertEquals(listOf(true),calls) }
                addGate.complete(Unit)
                assertEquals("En favori",button(remove).stateDescription.toString())
                val folder=requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
                assertTrue(device.takeScreenshot(File(folder,"favorite-$mode-$dark.png")))
                text(remove).click()
                assertTrue(device.wait(Until.hasObject(By.text(remove).enabled(false)),8000))
                removeGate.complete(Unit)
                assertEquals("Pas en favori",button(add).stateDescription.toString())
                scenario.onActivity { assertEquals(listOf(true,false),calls) }
            }
        }
    }
}
