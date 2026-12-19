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
class DirectoryCartMotionQaTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val mode = InstrumentationRegistry.getArguments().getString("motion") ?: "on"
    private fun waitText(label: String): UiObject2 {
        assertTrue("Texte attendu: $label", device.wait(Until.hasObject(By.text(label)), 8000))
        return requireNotNull(device.findObject(By.text(label)))
    }
    private fun absent(label: String) =
        assertTrue("Texte encore visible: $label", device.wait(Until.gone(By.text(label)), 8000))
    private fun find(n: AccessibilityNodeInfo?, predicate: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? {
        if (n == null) return null
        if (predicate(n)) return n
        return (0 until n.childCount).firstNotNullOfOrNull { find(n.getChild(it), predicate) }
    }
    private fun snapshot(name: String) {
        val folder = requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
        assertTrue(device.takeScreenshot(File(folder, "$mode-$name.png")))
    }
    private fun checkMode() {
        assertEquals(if (mode == "off") 0f else 1f,
            android.provider.Settings.Global.getFloat(inst.targetContext.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, -1f), .001f)
    }

    @Test fun directorySearchLoadingAndPending() {
        checkMode()
        for (dark in listOf(false, true)) {
            val loaded = mutableStateOf(false)
            val query = mutableStateOf("")
            val pending = mutableStateOf(false)
            var submitted = 0
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                            Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                                Column {
                                    DirectoryExpandingSearch(query.value, { query.value = it }, !pending.value)
                                    DirectoryMorphButton(pending.value, query.value.isNotBlank()) {
                                        submitted++
                                        pending.value = true
                                    }
                                    if (loaded.value) Text("Annuaire prêt") else DirectoryInitialSkeleton()
                                }
                            }
                        }
                    }
                }
                val label = "Nom, spécialité ou besoin"
                waitText("Rechercher")
                assertNotNull(find(inst.uiAutomation.rootInActiveWindow) {
                    it.stateDescription?.toString() == "Chargement de l’annuaire"
                })
                snapshot("skeleton-$dark")
                scenario.onActivity { loaded.value = true }
                waitText("Annuaire prêt")
                assertNull(find(inst.uiAutomation.rootInActiveWindow) {
                    it.stateDescription?.toString() == "Chargement de l’annuaire"
                })
                waitText(label).click()
                val edit = By.clazz("android.widget.EditText")
                assertTrue(device.wait(Until.hasObject(edit), 8000))
                assertTrue("Le champ reçoit le focus", device.wait(Until.hasObject(By.clazz("android.widget.EditText").focused(true)), 8000))
                device.findObject(edit).text = "Paris"
                waitText("Effacer").click()
                assertTrue("Le bouton Effacer replie le champ", device.wait(Until.gone(edit), 8000))
                waitText(label).click()
                assertTrue(device.wait(Until.hasObject(By.clazz("android.widget.EditText").focused(true)), 8000))
                device.findObject(edit).text = "Paris"
                // Le premier Retour peut être absorbé par le clavier Android.
                device.pressBack()
                if (!device.wait(Until.gone(edit), 750)) device.pressBack()
                assertTrue("Retour replie sans quitter l’annuaire", device.wait(Until.gone(edit), 8000))
                waitText("Paris")
                waitText("Annuaire prêt")
                waitText("Rechercher").click()
                val wait = waitText("Recherche…")
                wait.click()
                scenario.onActivity { assertEquals(1, submitted) }
                snapshot("pending-$dark")
                scenario.onActivity { pending.value = false }
                absent("Recherche…")
                waitText("Rechercher")
            }
        }
    }

    @Test fun cartTapAndHoldOnlyRequestConfirmation() {
        checkMode()
        for (dark in listOf(false, true)) {
            val confirm = mutableStateOf(false)
            var requests = 0
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                            Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                                Column {
                                    Text("Panier : 2 articles")
                                    DraftCartHoldToConfirm(true) { requests++; confirm.value = true }
                                    if (confirm.value) AlertDialog(onDismissRequest = { confirm.value = false },
                                        title = { Text("Confirmer le vidage") },
                                        confirmButton = { TextButton(onClick = { confirm.value = false }) { Text("Annuler") } })
                                }
                            }
                        }
                    }
                }
                waitText("Vider").click()
                waitText("Confirmer le vidage")
                waitText("Annuler").click()
                absent("Confirmer le vidage")
                waitText("Panier : 2 articles")
                val control = waitText("Vider")
                val box = Rect(control.visibleBounds)
                assertTrue(device.swipe(box.centerX(), box.centerY(), box.centerX(), box.centerY(), 130))
                waitText("Confirmer le vidage")
                snapshot("confirm-$dark")
                waitText("Annuler").click()
                waitText("Panier : 2 articles")
                scenario.onActivity { assertEquals(2, requests) }
            }
        }
    }
}
