package cm.naxa.app

import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.setContent
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.net.ssl.SSLHandshakeException
import androidx.compose.material3.MaterialTheme
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SharedPrescriptionUiEmulatorTest {
    @Test fun depositsSelectedPrescriptionOverTlsAndDoesNotExposeItToOtherPatient() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val store=SecureTokenStore(context)
        val auth=AuthRepository(store)
        val owner="11111111-1111-4111-8111-111111111111"
        val other="22222222-2222-4222-8222-222222222222"
        val device=UiDevice.getInstance(instrumentation)
        assertEquals("https://10.0.2.2:3443",BuildConfig.SUPABASE_URL)
        val tls = OkHttpClient()
        var foreignRejected = false
        try {
            tls.newCall(Request.Builder().url("https://10.0.2.2:3444/health").build()).execute().use { }
        } catch (_: SSLHandshakeException) { foreignRejected = true }
        assertTrue("Une autorité de certification différente doit être refusée", foreignRejected)
        val pdf = tls.newCall(Request.Builder().url(BuildConfig.SUPABASE_URL + "/fixture.pdf").build())
            .execute().use { response ->
                check(response.isSuccessful)
                checkNotNull(response.body).bytes()
            }
        val resolver = context.contentResolver
        val name = "Recette-Android-fictive.pdf"
        val item = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            checkNotNull(resolver.openOutputStream(item)).use { it.write(pdf) }
            resolver.update(item, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            store.clear()
            store.save("fixture-owner","fixture-refresh")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val ownerOps=NativeOperations(auth,NaxaProfile(owner,"client",true))
                scenario.onActivity { activity -> activity.setContent { MaterialTheme { NativePatientPrescriptions(ownerOps) } } }
                fun click(label: String) {
                    val target = device.wait(Until.findObject(By.text(label)), 15000)
                    assertNotNull("Action introuvable : $label", target)
                    target!!.click()
                }
                assertTrue(device.wait(Until.hasObject(By.text("Aucune ordonnance transmise.")),20000))
                click("Choisir la pharmacie")
                click("Pharmacie fictive · Douala")
                click("Joindre un PDF, JPEG ou PNG (10 Mo max.)")
                assertTrue("Le véritable sélecteur de documents doit être affiché",
                    device.wait(Until.hasObject(By.pkg("com.google.android.documentsui")),10000)
                    || device.hasObject(By.pkg("com.android.documentsui")))
                var doc = device.wait(Until.findObject(By.text(name)),5000)
                if (doc == null) {
                    val nav = device.findObject(By.desc("Show roots"))
                        ?: device.findObject(By.descContains("navigation drawer"))
                        ?: device.findObject(By.res("com.google.android.documentsui","toolbar"))?.children?.firstOrNull()
                    assertNotNull("Accès au menu des emplacements du sélecteur", nav)
                    nav!!.click()
                    click("Downloads")
                    doc = device.wait(Until.findObject(By.text(name)),10000)
                }
                assertNotNull("Le PDF fictif apparaît dans le sélecteur système", doc)
                doc!!.click()
                assertTrue("Le document choisi doit être affiché avant envoi",
                    device.wait(Until.hasObject(By.text("Document joint : " + name)),15000))
                click("Transmettre à la pharmacie")
                fun show(label: String): Boolean {
                    repeat(3) {
                        if (device.wait(Until.hasObject(By.text(label)),3500)) return true
                        if (device.hasObject(By.textStartsWith("Transmission non confirmée"))) return false
                        device.swipe(360,1000,360,590,30)
                    }
                    return device.wait(Until.hasObject(By.text(label)),5000)
                }
                val confirmed = show("Ordonnance transmise.")
                val uncertain = device.hasObject(By.textStartsWith("Transmission non confirmée"))
                val rejected = device.hasObject(By.textStartsWith("Document refusé"))
                assertTrue("Retour de dépôt Android confirmé (incertain=$uncertain, format refusé=$rejected)", confirmed)
                assertTrue("Le dossier créé depuis le sélecteur Android est visible", show("En attente du pharmacien"))
                click("Ouvrir mon ordonnance")
                assertTrue("Le PDF privé est rendu dans la fiche native",
                    device.wait(Until.hasObject(By.desc("Page 1 du document")),15000))
                click("Fermer")
                store.save("fixture-other","fixture-refresh-other")
                val otherOps=NativeOperations(auth,NaxaProfile(other,"client",true))
                scenario.onActivity { activity -> activity.setContent { MaterialTheme { NativePatientPrescriptions(otherOps) } } }
                assertTrue("L’autre compte voit son propre historique vide",
                    device.wait(Until.hasObject(By.text("Aucune ordonnance transmise.")),20000))
                assertFalse(device.hasObject(By.text("En attente du pharmacien")))
                assertFalse(device.hasObject(By.text("Ouvrir mon ordonnance")))
            }
        } finally { store.clear(); resolver.delete(item,null,null) }
    }
}
