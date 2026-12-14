package cm.naxa.app

import android.content.Intent
import android.net.Uri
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
    @Test fun invitationIntentFromCloudflareSurvivesGuestTransition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        SecureTokenStore(context).clear()
        AgeGateStore(context).declareAdult()
        org.junit.Assume.assumeTrue("Dedicated Cloudflare origin qualification", BuildConfig.NAXA_BASE_URL == "https://naxa-plus.naxa-home.workers.dev")
        val token = "f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        for (kind in listOf("livreur", "personnel-examen")) {
            val url = Uri.parse(BuildConfig.NAXA_BASE_URL + "/invitation/$kind?token=$token")
            val intent = Intent(Intent.ACTION_VIEW, url).addCategory(Intent.CATEGORY_BROWSABLE)
                .setPackage(context.packageName)
            val resolved = requireNotNull(context.packageManager.resolveActivity(intent, 0))
            require(resolved.activityInfo.name == MainActivity::class.java.name)
            intent.setClassName(context.packageName, resolved.activityInfo.name)
            ActivityScenario.launch<MainActivity>(intent).use {
                fun visible(label: String) = requireNotNull(device.wait(Until.findObject(By.textContains(label)), 20000)) {
                    "Écran attendu introuvable pour $label"
                }
                visible("Continuer en visiteur").click()
                visible("Connectez-vous avec l’adresse destinataire pour ouvrir votre invitation.")
                device.pressBack()
                // The parser must not route a guest to a privileged acceptance screen.
                require(!device.hasObject(By.textContains("Accepter · Livreur")))
                require(!device.hasObject(By.textContains("Accepter · Personnel")))
            }
        }
    }
}
