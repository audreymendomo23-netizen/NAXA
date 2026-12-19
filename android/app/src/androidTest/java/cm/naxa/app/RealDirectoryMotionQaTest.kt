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
class RealDirectoryMotionQaTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val mode = InstrumentationRegistry.getArguments().getString("motion") ?: "on"
    private fun text(label: String): UiObject2 {
        val selector = if (label == "Rechercher un professionnel" || label.contains("qualification")) By.textContains(label) else By.text(label)
        val node = device.wait(Until.findObject(selector), 12000)
        if (node != null) return node
        val folder = requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
        device.dumpWindowHierarchy(File(folder, "$mode-$label-window.xml"))
        device.takeScreenshot(File(folder, "$mode-$label-failure.png"))
        error("Texte absent: $label")
    }
    private fun shot(tag: String) {
        val folder = requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
        assertTrue(device.takeScreenshot(File(folder, "real-directory-$mode-$tag.png")))
    }
    private fun loading(n: AccessibilityNodeInfo?): Boolean = n != null &&
        (n.stateDescription?.toString() == "Chargement de l’annuaire" || (0 until n.childCount).any { loading(n.getChild(it)) })

    @Test fun completeRealDirectoryWithLocalRemoteFixture() {
        val expectedScale = if(mode == "off") 0f else 1f
        assertEquals(expectedScale, android.provider.Settings.Global.getFloat(inst.targetContext.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, -1f), .001f)
        for (dark in listOf(false,true)) {
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val prefs=activity.getSharedPreferences("naxa_display",0)
                    prefs.edit().putString("appearance",if(dark) "dark" else "light").apply()
                    val store=SecureTokenStore(activity)
                    store.save("qa-visual-local-access", "qa-visual-local-refresh")
                    val auth=AuthRepository(store)
                    activity.setContent { NaxaTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                        NativeMedicalDirectory(auth)
                    } } }
                }
                shot("$dark-ouverture-origine")
                text("Rechercher un professionnel")
                assertTrue("Le vrai écran doit présenter son attente, avant le retour de la fixture",
                    loading(inst.uiAutomation.rootInActiveWindow))
                shot("$dark-attente")
                text("Professionnel de test")
                assertFalse(loading(inst.uiAutomation.rootInActiveWindow))
                shot("$dark-liste")
                val label = "Nom, spécialité ou besoin"
                text(label).click()
                if (InstrumentationRegistry.getArguments().getString("visualCandidate") == "candidat") {
                    val close = text("Fermer")
                    close.click()
                    assertTrue("La fermeture locale retire effectivement le champ",device.wait(Until.gone(By.clazz("android.widget.EditText")),8000))
                    text("Rechercher un professionnel")
                    shot("$dark-replie")
                    text(label).click()
                }
                val edit=By.clazz("android.widget.EditText")
                assertTrue(device.wait(Until.hasObject(By.clazz("android.widget.EditText").focused(true)),8000))
                device.findObject(edit).text="Douala"
                assertTrue("La saisie Douala doit être reçue",device.wait(Until.hasObject(By.text("Douala")),8000))
                val submit= requireNotNull(device.wait(Until.findObject(By.text("Rechercher").enabled(true)),8000)) { "La recherche ne devient pas disponible" }
                submit.click()
                text("Recherche…")
                shot("$dark-recherche")
                text("Suggestions locales")
                assertTrue(device.wait(Until.gone(By.text("Recherche…")),8000))
                shot("$dark-resultat")
                scenario.onActivity { SecureTokenStore(it).clear() }
            }
        }
    }
}
