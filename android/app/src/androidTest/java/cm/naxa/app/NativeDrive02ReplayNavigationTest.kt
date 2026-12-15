package cm.naxa.app

import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Real Replay authentication and navigation; no Google authorization or upload. */
@RunWith(AndroidJUnit4::class)
class NativeDrive02ReplayNavigationTest {
    @Test fun clientAndCashierReachTheirOwnBackupScope() = runBlocking {
        assertEquals("https://pwfftcsjyeibxxqhwysw.supabase.co", BuildConfig.SUPABASE_URL)
        assertEquals("http://127.0.0.1:3000", BuildConfig.NAXA_BASE_URL)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val file = File(context.filesDir, "bulk02-drive-session.json")
        val fixture = JSONObject(file.readText())
        assertTrue(file.delete())
        val cashier = fixture.getJSONObject("driveCashier")
        assertNotEquals(fixture.getString("id"),cashier.getString("id"))
        val store = SecureTokenStore(context)
        val auth = AuthRepository(store)
        val device = UiDevice.getInstance(instrumentation)
        AgeGateStore(context).declareAdult()
        device.wakeUp()
        device.executeShellCommand("wm dismiss-keyguard")
        suspend fun qualify(account: JSONObject, client: Boolean, foreignId: String) {
            store.clear()
            try {
                val profile=auth.signIn(account.getString("email"),account.getString("password")).profile
                assertEquals(account.getString("id"),profile.userId)
                assertTrue(profile.ageVerified)
                assertEquals(if(client)"client" else "caisse",profile.effectiveRole)
                assertEquals(if(client)"client" else "pharmacy",profile.activeWorkspace)
                if(!client)assertEquals(account.getString("pharmacy"),profile.activePharmacyId)
                requireNaxaDriveProfileSession(profile,auth.restoreSession())
                val access=requireNotNull(naxaDriveProfileAccess(profile))
                assertEquals(client,access.clientOptions)
                assertNull(access.institutionKind)
                val own=NativeOperations(auth,profile).ownProfile()
                assertEquals(profile.userId,own.getString("id"))
                val archive=NaxaPersonalArchive.snapshot(own,profile.userId)
                assertEquals("personal_profile_only",archive.getString("coverage"))
                assertEquals(profile.userId,archive.getJSONObject("records").getString("id"))
                assertTrue(runCatching{NaxaPersonalArchive.snapshot(own,foreignId)}.isFailure)
                assertTrue(runCatching{requireNaxaDriveProfileSession(profile.copy(userId=foreignId),auth.restoreSession())}.isFailure)
                val scenario=ActivityScenario.launch(MainActivity::class.java)
                try {
                    val control = if(client) "Ouvrir le menu" else "Plus d’actions"
                    val menu=device.wait(Until.findObject(By.desc(control)),45_000)
                    assertNotNull("Menu du profil authentifié absent",menu)
                    menu!!.click()
                    clickText(device,if(client)"Profil" else "Mon profil")
                    clickText(device,"Sauvegarde Google Drive")
                    assertNotNull("Panneau Drive absent",device.wait(Until.findObject(By.text("Google Drive · Profil personnel")),30_000))
                    assertNotNull("Périmètre affiché incorrect",device.wait(Until.findObject(By.text(
                        if(client)"Périmètre : profil personnel et options Client" else "Périmètre : profil personnel uniquement")),15_000))
                    assertFalse("Accès institutionnel inattendu",device.hasObject(By.text("Sauvegarde institutionnelle")))
                    assertNotNull("Association Google proposée mais non exécutée",findText(device,"Associer mon Google Drive"))
                    assertFalse(device.hasObject(By.textContains("Google Drive associé pour cette session")))
                } finally { scenario.close() }
                android.util.Log.i("NaxaDrive02Replay",if(client)"DRIVE02_REAL_CLIENT_PROFILE_PASS" else "DRIVE02_REAL_CASHIER_PROFILE_PASS")
            } finally { auth.signOut();store.clear() }
            assertNull(auth.restoreSession())
        }
        qualify(fixture,true,cashier.getString("id"))
        qualify(cashier,false,fixture.getString("id"))
    }

    private fun findText(device: UiDevice, text: String): androidx.test.uiautomator.UiObject2? {
        for(down in listOf(true,false)) {
            repeat(5) {
                if(device.hasObject(By.textContains("Nouvelle version"))) device.findObject(By.text("Plus tard"))?.click()
                device.wait(Until.findObject(By.text(text)),2_000)?.let { return it }
                val low=device.displayHeight*4/5
                val high=device.displayHeight/3
                device.swipe(device.displayWidth/2,if(down)low else high,device.displayWidth/2,if(down)high else low,20)
            }
        }
        return device.findObject(By.text(text))
    }
    private fun clickText(device: UiDevice,text: String) {
        repeat(3) {
            try { requireNotNull(findText(device,text)){"Action native absente : $text"}.click();return }
            catch(_:androidx.test.uiautomator.StaleObjectException){android.os.SystemClock.sleep(200)}
        }
        requireNotNull(findText(device,text)){"Action native absente : $text"}.click()
    }
}
