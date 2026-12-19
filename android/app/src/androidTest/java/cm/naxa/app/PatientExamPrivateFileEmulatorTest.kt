package cm.naxa.app

import androidx.activity.compose.setContent
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import androidx.compose.material3.MaterialTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PatientExamPrivateFileEmulatorTest {
    @Test fun opensPublishedPdfAndImageAndRefusesOtherPatient() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val ctx=instrumentation.targetContext
        assertEquals("http://127.0.0.1:3000",BuildConfig.SUPABASE_URL)
        val device=UiDevice.getInstance(instrumentation)
        val store=SecureTokenStore(ctx)
        val auth=AuthRepository(store)
        val owner="11111111-1111-4111-8111-111111111111"
        val other="22222222-2222-4222-8222-222222222222"
        fun tap(label:String) {
            val selector=By.text(label)
            assertTrue(label,device.wait(Until.hasObject(selector),15000))
            device.findObject(selector).click()
        }
        try {
            store.clear()
            store.save("fixture-owner","fixture-refresh")
            val ops=NativeOperations(auth,NaxaProfile(owner,"client",true))
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent { MaterialTheme { NativePatientExamResults(ops) } }
                }
                tap("Voir le détail")
                for (kind in listOf("PDF","PNG")) {
                    tap("Ouvrir : Pièce fictive "+kind)
                    assertTrue("Dialogue "+kind,device.wait(Until.hasObject(By.text("Mon résultat d’examen")),5000))
                    val image = device.wait(Until.hasObject(By.desc("Page 1 du document")),15000)
                    if(!image) {
                        val probeId=if(kind=="PNG") "66666666-6666-4666-8666-666666666666"
                            else "55555555-5555-4555-8555-555555555555"
                        val failure=runBlocking { runCatching { ops.backupPublishedExamFile(probeId) }.exceptionOrNull() }
                        if(failure!=null) {
                            val lines=failure.stackTrace.filter { it.className.startsWith("cm.naxa.app.") }.take(4)
                            throw AssertionError("Lecture "+kind+": "+failure.javaClass.simpleName+" "+lines.joinToString())
                        }
                    }
                    assertTrue("Aperçu "+kind+" affiché (message d’erreur : "+
                        device.hasObject(By.text("Impossible d’ouvrir ce document depuis votre session."))+")",image)
                    tap("Fermer")
                    assertTrue(device.wait(Until.gone(By.text("Mon résultat d’examen")),8000))
                    assertTrue(device.wait(Until.gone(By.desc("Page 1 du document")),5000))
                    device.waitForIdle(2000)
                }
            }
            store.save("fixture-other","fixture-refresh-other")
            val wrong=NativeOperations(auth,NaxaProfile(other,"client",true))
            runBlocking {
                assertTrue(wrong.patientPublishedExamResults().isEmpty())
                assertTrue(runCatching { wrong.backupPublishedExamFile("55555555-5555-4555-8555-555555555555") }.isFailure)
            }
        } finally { store.clear() }
    }
}
