package cm.naxa.app

import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeAlphaNavigationTest {
    private fun unlock(device:UiDevice){
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        device.waitForIdle()
    }
    // On a production-origin test, the official update dialog can legitimately
    // appear. Dismissing it is a normal user action, not a test bypass.
    private fun dismissUpdateIfPresent(device:UiDevice){
        freshUi {
            if(device.hasObject(By.textContains("Nouvelle version")))
                device.findObject(By.text("Plus tard"))?.click()
        }
    }
    // Compose can replace accessibility nodes between lookup and use.
    // Retry only stale UI handles, never a failed assertion or missing screen.
    private fun <T> freshUi(action: () -> T): T {
        repeat(3) {
            try { return action() } catch (_: StaleObjectException) {
                android.os.SystemClock.sleep(250)
            }
        }
        return action()
    }
    @Test fun pendingDriveArchiveSurvivesStoreRecreationAndKeepsOwnersIsolated(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val owner=java.util.UUID.randomUUID().toString()
        val other=java.util.UUID.randomUUID().toString()
        val manual=NaxaPendingBackupStore(context,owner)
        val scheduled=NaxaPendingBackupStore(context,owner,"scheduled")
        val otherStore=NaxaPendingBackupStore(context,other)
        try{
            val archive=NaxaPersonalArchive.seal(NaxaPersonalArchive.snapshot(org.json.JSONObject().put("id",owner),owner),"synthetic phrase 123")
            val upload=NaxaPendingUpload("fixture-account","fixture-folder","fixture-file","NAXA+-fixture.naxabackup",archive)
            manual.save(upload)
            val recovered=requireNotNull(NaxaPendingBackupStore(context,owner).load())
            require(recovered.id==upload.id&&recovered.driveAccount==upload.driveAccount&&recovered.archive.contentEquals(archive))
            require(scheduled.load()==null&&otherStore.load()==null)
            require(runCatching{manual.save(upload)}.isFailure)
            manual.clear()
            require(manual.load()==null)
        }finally{manual.clear();scheduled.clear();otherStore.clear()}
    }
    @Test fun publicReleaseSettingsAccessibleWithoutAccount() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val device=UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        ActivityScenario.launch(MainActivity::class.java).use {
            device.wait(Until.hasObject(By.text("Me connecter")),30000)
            dismissUpdateIfPresent(device)
            var control=device.findObject(By.text("Mises à jour de l’application"))
            repeat(5) {
                if(control==null) {
                    device.swipe(device.displayWidth/2,device.displayHeight*4/5,device.displayWidth/2,device.displayHeight/3,25)
                    control=device.wait(Until.findObject(By.text("Mises à jour de l’application")),2000)
                }
            }
            requireNotNull(control) { "Public release preferences inaccessible at login" }.click()
            requireNotNull(device.wait(Until.findObject(By.text("Notifications de version")),10000))
            requireNotNull(device.wait(Until.findObject(By.textContains("même sans compte")),10000))
            requireNotNull(device.wait(Until.findObject(By.text("Fermer")),10000)).click()
        }
    }
    @Test fun accountRecoveryAndGuestSearch() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(instrumentation.targetContext).clear()
        instrumentation.targetContext.getSharedPreferences("naxa_age_declaration", 0).edit().clear().commit()
        instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).edit().clear().commit()
        fun visible(label: String): androidx.test.uiautomator.UiObject2 {
            dismissUpdateIfPresent(device)
            device.wait(Until.findObject(By.textContains(label)), 5000)?.let { return it }
            // Account and legal sheets may exceed compact viewport height.
            // Search without changing the expectation or creating any real account.
            repeat(4) {
                device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5,
                    device.displayWidth / 2, device.displayHeight / 3, 25)
                device.wait(Until.findObject(By.textContains(label)), 1500)?.let { return it }
            }
            repeat(4) {
                device.swipe(device.displayWidth / 2, device.displayHeight / 3,
                    device.displayWidth / 2, device.displayHeight * 4 / 5, 25)
                device.wait(Until.findObject(By.textContains(label)), 1500)?.let { return it }
            }
            throw AssertionError("Écran attendu introuvable pour $label")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            device.wait(Until.hasObject(By.text("Me connecter")),30000)
            dismissUpdateIfPresent(device)
            val noticeBounds = freshUi { visible("En continuant, j'accepte les").visibleBounds }
            val signInBounds = freshUi { visible("Se connecter").visibleBounds }
            require(noticeBounds.top < signInBounds.top) { "CGU must precede the primary action" }
            require(!device.hasObject(By.textContains("Confirmez votre majorité")))
            val link = device.findObject(By.text("Conditions Générales d'Utilisations"))
            if (link != null) link.click() else {
                val bounds = freshUi { visible("En continuant, j'accepte les").visibleBounds }
                // Link wraps onto the last line on compact screens; try only within the notice.
                device.click(bounds.centerX(), bounds.bottom - 8)
                if (!device.wait(Until.hasObject(By.desc("Fermer les conditions d’utilisation")), 2000))
                    device.click(bounds.left + bounds.width() * 3 / 4, bounds.centerY())
            }
            requireNotNull(device.wait(Until.findObject(By.desc("Fermer les conditions d’utilisation")), 10000))
            visible("1. Acceptation des conditions")
            require(!instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).contains("version"))
            freshUi { requireNotNull(device.wait(Until.findObject(By.desc("Fermer les conditions d’utilisation")), 10000)).click() }
            visible("Créer mon compte").click()
            visible("Prénom")
            require(!device.hasObject(By.textContains("Nom d’utilisateur"))) { "Client signup must not require an identifier" }
            visible("Retour à la connexion").click()
            visible("Mot de passe oublié").click()
            visible("Adresse e-mail")
            visible("Recevoir mon code")
            visible("Retour à la connexion").click()
            visible("Continuer en visiteur").click()
            visible("Rechercher un médicament")
            require(instrumentation.targetContext.getSharedPreferences("naxa_terms_continuation", 0).getString("version", null) == NATIVE_TERMS_VERSION)
        }
    }
    @Test fun guestCanEnterPublicUniversesWithoutAccount() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        ActivityScenario.launch(MainActivity::class.java).use {
            device.wait(Until.hasObject(By.text("Me connecter")),30000)
            dismissUpdateIfPresent(device)
            fun reach(label: String): androidx.test.uiautomator.UiObject2 {
                repeat(7) {
                    device.findObject(By.text(label))?.let { return it }
                    device.swipe(device.displayWidth / 2, device.displayHeight * 4 / 5,
                        device.displayWidth / 2, device.displayHeight / 3, 25)
                    device.waitForIdle()
                }
                return requireNotNull(device.wait(Until.findObject(By.text(label)), 8000)) {
                    "Écran attendu introuvable pour $label"
                }
            }
            freshUi { reach("Continuer en visiteur").click() }
            requireNotNull(device.wait(Until.findObject(By.textContains("Rechercher un médicament")), 15000))
            fun openUniverse(label:String){
                freshUi { requireNotNull(device.wait(Until.findObject(By.desc("Ouvrir le menu")),10000)).click() }
                freshUi { reach(label).click() }
            }
            openUniverse("Parapharmacie")
            // On compact screens the call-to-action can be below the fold.
            // Keep the exact text assertion, including after returning to the drawer.
            reach("Se connecter pour poursuivre")
            device.pressBack()
            requireNotNull(device.wait(Until.findObject(By.desc("Ouvrir le menu")),15000))
            openUniverse("Bébé & Maman")
            reach("Se connecter pour poursuivre")
            device.pressBack()
        }
    }
    @Test fun invitationIntentFromCloudflareSurvivesGuestTransition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val device = UiDevice.getInstance(instrumentation)
        unlock(device)
        SecureTokenStore(context).clear()
        context.getSharedPreferences("naxa_age_declaration", 0).edit().clear().commit()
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
