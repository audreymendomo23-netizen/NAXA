package cm.naxa.app

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class FinishingMotionQaTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val mode = InstrumentationRegistry.getArguments().getString("motion") ?: "on"
    private fun text(label: String): UiObject2 =
        requireNotNull(device.wait(Until.findObject(By.text(label)), 8000)) { "Texte absent: $label" }
    private fun switch(): UiObject2 = requireNotNull(device.wait(Until.findObject(By.desc("Livraison à domicile")), 8000))
    private fun absent(label: String) =
        assertTrue("Élément encore visible: $label", device.wait(Until.gone(By.text(label)), 8000))
    private fun shot(label: String) {
        val folder = requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
        assertTrue(device.takeScreenshot(File(folder, "$mode-$label.png")))
    }
    @androidx.compose.runtime.Composable
    private fun Scene(dark: Boolean, body: @androidx.compose.runtime.Composable ColumnScope.() -> Unit) {
        NaxaTheme {
            Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                Column(Modifier.padding(androidx.compose.ui.unit.Dp(16f)), content=body)
            }
        }
    }

    @Test fun deliverySwitchTogglesBothDirectionsWithSemantics() {
        for (dark in listOf(false,true)) {
            val checked = mutableStateOf(false)
            val enabled = mutableStateOf(true)
            val changes = mutableListOf<Boolean>()
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.getSharedPreferences("naxa_display", 0).edit().putString("appearance", if (dark) "dark" else "light").apply()
                    activity.setContent {
                    Scene(dark) {
                        DeliverySquashToggle(checked.value, { checked.value=it; changes+=it }, enabled.value)
                        Text(if(checked.value) "Livraison activée" else "Livraison désactivée")
                        if (!enabled.value) Text("Rapport de recette : interrupteur désactivé")
                    }
                } }
                text("Livraison désactivée")
                assertTrue(switch().isCheckable)
                assertFalse(switch().isChecked)
                switch().click()
                text("Livraison activée")
                assertTrue(switch().isChecked)
                shot("switch-$dark")
                switch().click()
                text("Livraison désactivée")
                assertFalse(switch().isChecked)
                scenario.onActivity { enabled.value=false }
                text("Rapport de recette : interrupteur désactivé")
                val disabled = requireNotNull(device.wait(Until.findObject(By.desc("Livraison à domicile").enabled(false)), 8000)) {
                    "En composition désactivée, l’interrupteur doit aussi être désactivé dans l’accessibilité"
                }
                assertTrue(disabled.isCheckable)
                assertFalse(disabled.isChecked)
                assertFalse(disabled.isEnabled)
                val bounds = disabled.visibleBounds
                device.click(bounds.centerX(), bounds.centerY())
                device.waitForIdle()
                text("Livraison désactivée")
                assertFalse(switch().isChecked)
                scenario.onActivity { assertEquals(listOf(true,false), changes) }
            }
        }
    }

    @Test fun shortMenuAnchorsCommitsSelectionAndDismisses() {
        for (dark in listOf(false,true)) {
            val chosen = mutableStateOf("first")
            var calls=0
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.getSharedPreferences("naxa_display", 0).edit().putString("appearance", if (dark) "dark" else "light").apply()
                    activity.setContent {
                    Scene(dark) {
                        OptionPicker(linkedMapOf("first" to "Première zone", "second" to "Deuxième zone"), chosen.value) {
                            chosen.value=it; calls++
                        }
                        Text("Choix : "+chosen.value)
                    }
                } }
                val anchor = text("Première zone")
                val anchorY = anchor.visibleBounds.centerY()
                anchor.click()
                val option = text("Deuxième zone")
                assertTrue("Le menu s'ouvre sous son ancre", option.visibleBounds.top > anchorY)
                shot("menu-$dark")
                option.click()
                text("Choix : second")
                absent("Première zone")
                text("Deuxième zone").click()
                text("Première zone")
                device.pressBack()
                absent("Première zone")
                text("Choix : second")
                scenario.onActivity { assertEquals(1,calls) }
            }
        }
    }

    @Test fun saveZoneCallsOnceAndIgnoresDisabledTap() {
        for (dark in listOf(false,true)) {
            val enabled=mutableStateOf(false)
            val saves=mutableStateOf(0)
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.getSharedPreferences("naxa_display", 0).edit().putString("appearance", if (dark) "dark" else "light").apply()
                    activity.setContent {
                    Scene(dark) {
                        DeliveryPressButton(enabled.value) { saves.value++ }
                        Text("Appels : "+saves.value)
                    }
                } }
                val bounds=text("Enregistrer la zone").visibleBounds
                device.click(bounds.centerX(), bounds.centerY())
                device.waitForIdle()
                scenario.onActivity { assertEquals(0,saves.value); enabled.value=true }
                device.waitForIdle()
                text("Enregistrer la zone").click()
                text("Appels : 1")
                shot("save-$dark")
                scenario.onActivity { assertEquals(1,saves.value) }
            }
        }
    }
}
