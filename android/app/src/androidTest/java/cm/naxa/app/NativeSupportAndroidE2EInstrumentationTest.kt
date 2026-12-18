package cm.naxa.app

import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.StaleObjectException
import kotlinx.coroutines.runBlocking
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NativeSupportAndroidE2EInstrumentationTest {
    @Test
    fun nativeClientCompletesAudioAndExplicitScreenShareWithSupportAgent() {
        val args = InstrumentationRegistry.getArguments()
        val accessToken = args.getString("naxaSupportE2EAccessToken").orEmpty()
        val refreshToken = args.getString("naxaSupportE2ERefreshToken").orEmpty()
        val subject = args.getString("naxaSupportE2ESubject").orEmpty()
        val requesterId = args.getString("naxaSupportE2ERequesterId").orEmpty()
        assumeTrue(
            "La recette native Support est réservée au workflow Replay.",
            accessToken.isNotBlank() && refreshToken.isNotBlank() && subject.isNotBlank() && requesterId.isNotBlank()
        )

        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        AgeGateStore(context).declareAdult()
        val store = SecureTokenStore(context)
        store.clear()
        store.save(accessToken, refreshToken)
        check(BuildConfig.SUPABASE_URL == "https://pwfftcsjyeibxxqhwysw.supabase.co")
        check(BuildConfig.NAXA_BASE_URL == "http://10.0.2.2:3000")
        // Distinguish a failed native session from a missing UI element. Do not
        // log the credentials, profile or the accessibility tree.
        val restored = try { runBlocking { AuthRepository(store).restoreSession() } }
            catch (_: Exception) { throw AssertionError("Restauration native de session Support en échec.") }
        check(restored?.userId == requesterId && restored.activeWorkspace == "client" &&
            restored.effectiveRole == "client" && restored.ageVerified) { "Contexte Client Support non validé." }
        println("SUPPORT_NATIVE_CLIENT_SESSION_PASS")
        val device = UiDevice.getInstance(instrumentation)
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        device.waitForIdle()
        val scenario = ActivityScenario.launch(MainActivity::class.java)
        try {
            // Wait for the restored Client workspace before swiping the UI.
            check(waitForText(device, "Rechercher un médicament", 45_000) != null) {
                "Accueil Client absent après restauration de session."
            }
            clickText(device, "Assistance NAXA")
            println("SUPPORT_NATIVE_CARD_PASS")
            assertNotNull("Le ticket Replay authentifié doit être visible dans le Support natif.", findOrScroll(device, subject))
            // The requester is disposable and has exactly one ticket. Refuse
            // to click any ambiguous audio action.
            freshUi {
                val audio = requireNotNull(findOrScroll(device, "Demander un appel audio"))
                check(device.findObjects(By.text("Demander un appel audio")).size == 1) { "Action audio ambiguë." }
                audio.click()
            }
            println("SUPPORT_NATIVE_AUDIO_REQUEST_CLICKED")

            // Keep the Android microphone permission prompt real and explicit.
            val microphoneChoice = device.wait(
                Until.findObject(By.textContains("While using the app")),
                10_000
            ) ?: device.wait(Until.findObject(By.textContains("Allow")), 3_000)
            assertNotNull("Le dialogue système Android du microphone doit être présenté.", microphoneChoice)
            microphoneChoice!!.click()
            println("SUPPORT_NATIVE_MICROPHONE_CONSENT_PASS")

            assertNotNull(
                "Le transport audio natif doit être connecté à l’Agent Support.",
                waitForText(device, "Audio connecté via le canal sécurisé.", 90_000)
            )

            val consent = device.wait(
                Until.findObject(By.desc("NAXA consentement partage écran")),
                15_000
            )
            assertNotNull("Le consentement explicite NAXA au partage doit être accessible.", consent)
            consent!!.click()

            val shareButton = findOrScroll(device, "Partager mon écran")
            assertNotNull("Le partage doit être disponible après consentement.", shareButton)
            shareButton!!.click()

            // Android MediaProjection remains the authority for the capture grant.
            // API 35 defaults to single-app selection. Open the real SystemUI
            // selector before selecting full-screen capture on this synthetic device.
            val mode = requireNotNull(device.wait(Until.findObject(By.res(
                java.util.regex.Pattern.compile("com.android.systemui:id/screen_share_mode_(spinner|options)")
            )), 15_000)) { "Le sélecteur système MediaProjection doit être visible." }
            mode.click()
            val entireScreen = By.text(java.util.regex.Pattern.compile("(?i)(share |record )?entire screen"))
            requireNotNull(device.wait(Until.findObject(entireScreen), 10_000)) {
                "Le mode écran entier doit être proposé par Android."
            }.click()
            requireNotNull(device.wait(Until.findObject(entireScreen), 10_000)) {
                "Le mode écran entier doit être sélectionné avant confirmation."
            }
            val startCapture = requireNotNull(device.wait(Until.findObject(By.res("android:id/button1")
                .text(java.util.regex.Pattern.compile("(?i)start( now| recording| sharing)?"))), 15_000)) {
                "Le dialogue MediaProjection doit exiger une confirmation système."
            }
            startCapture.click()

            assertNotNull(
                "La capture native doit devenir active après confirmation système.",
                waitForText(device, "Arrêter le partage d’écran", 30_000)
            )
            SystemClock.sleep(8_000) // The Agent independently checks decoded frames and RTP.

            val stopButton = findOrScroll(device, "Arrêter le partage d’écran")
            assertNotNull("Le Client doit pouvoir arrêter le partage lui-même.", stopButton)
            stopButton!!.click()
            assertNotNull(
                "L’arrêt explicite doit être visible dans l’application Android.",
                waitForText(device, "Le partage d’écran a été arrêté.", 20_000)
            )

            val hangup = findOrScroll(device, "Raccrocher")
            assertNotNull("La commande de raccrochage doit rester accessible.", hangup)
            hangup!!.click()
            assertNotNull(
                "La fin de l’appel doit être confirmée dans l’interface native.",
                waitForText(device, "Appel terminé", 30_000)
            )
        } finally {
            scenario.close()
            store.clear()
        }
    }

    private fun <T> freshUi(action: () -> T): T {
        repeat(3) {
            try { return action() } catch (_: StaleObjectException) { SystemClock.sleep(250) }
        }
        return action()
    }

    private fun dismissUpdate(device: UiDevice) = freshUi {
        if(device.hasObject(By.textContains("Nouvelle version"))) device.findObject(By.text("Plus tard"))?.click()
    }

    private fun waitForText(device: UiDevice, text: String, timeoutMs: Long): UiObject2? {
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        while (SystemClock.elapsedRealtime() < deadline) {
            dismissUpdate(device)
            device.wait(Until.findObject(By.text(text)), 1_000)?.let { return it }
        }
        return null
    }

    private fun clickText(device: UiDevice, text: String) = freshUi {
        requireNotNull(findOrScroll(device, text)) { "Action native introuvable : $text" }.click()
    }

    private fun findOrScroll(device: UiDevice, text: String): UiObject2? {
        for (down in listOf(true, false)) {
            repeat(8) {
                waitForText(device, text, 1_500)?.let { return it }
                val lower = device.displayHeight * 4 / 5
                val upper = device.displayHeight / 3
                device.swipe(device.displayWidth / 2, if(down) lower else upper,
                    device.displayWidth / 2, if(down) upper else lower, 25)
                device.waitForIdle()
            }
        }
        return device.findObject(By.text(text))
    }
}
