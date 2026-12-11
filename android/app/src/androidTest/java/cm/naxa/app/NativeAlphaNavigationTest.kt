package cm.naxa.app

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeAlphaNavigationTest {
    @Test fun accountRecoveryAndGuestSearch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        AgeGateStore(instrumentation.targetContext).declareAdult()
        fun visible(label: String) = requireNotNull(device.wait(Until.findObject(By.textContains(label)), 15000)) {
            "Écran attendu introuvable pour $label"
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            visible("Créer mon compte").click()
            visible("Nom d’utilisateur")
            visible("Retour à la connexion").click()
            visible("Mot de passe oublié").click()
            visible("Recevoir mon code")
            visible("Retour à la connexion").click()
            visible("Continuer en visiteur").click()
            visible("Rechercher un médicament")
        }
    }
}
