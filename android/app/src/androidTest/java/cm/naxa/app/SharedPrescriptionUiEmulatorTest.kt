package cm.naxa.app

import androidx.activity.compose.setContent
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
    @Test fun displaysWebSubmittedPrescriptionAndDoesNotExposeItToOtherPatient() {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val store=SecureTokenStore(context)
        val auth=AuthRepository(store)
        val owner="11111111-1111-4111-8111-111111111111"
        val other="22222222-2222-4222-8222-222222222222"
        val device=UiDevice.getInstance(instrumentation)
        assertEquals("http://10.0.2.2:3000",BuildConfig.SUPABASE_URL)
        try {
            store.clear()
            store.save("fixture-owner","fixture-refresh")
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val ownerOps=NativeOperations(auth,NaxaProfile(owner,"client",true))
                scenario.onActivity { activity -> activity.setContent { MaterialTheme { NativePatientPrescriptions(ownerOps) } } }
                assertTrue("Le dossier créé depuis l’interface Web est visible",
                    device.wait(Until.hasObject(By.text("En attente du pharmacien")),20000))
                assertTrue(device.hasObject(By.text("Pharmacie fictive")))
                store.save("fixture-other","fixture-refresh-other")
                val otherOps=NativeOperations(auth,NaxaProfile(other,"client",true))
                scenario.onActivity { activity -> activity.setContent { MaterialTheme { NativePatientPrescriptions(otherOps) } } }
                assertTrue("L’autre compte voit son propre historique vide",
                    device.wait(Until.hasObject(By.text("Aucune ordonnance transmise.")),20000))
                assertFalse(device.hasObject(By.text("En attente du pharmacien")))
                assertFalse(device.hasObject(By.text("Ouvrir mon ordonnance")))
            }
        } finally { store.clear() }
    }
}
