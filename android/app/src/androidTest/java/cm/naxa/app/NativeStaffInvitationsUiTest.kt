package cm.naxa.app

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NativeStaffInvitationsUiTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val device=UiDevice.getInstance(i)
    private val context=i.targetContext
    private val host="http://10.0.2.2:8765"
    private val user="11111111-1111-4111-8111-111111111111"
    private val site="22222222-2222-4222-8222-222222222222"
    private val mode=InstrumentationRegistry.getArguments().getString("theme")?:"default"
    private val http=OkHttpClient()

    private fun node(label:String)=checkNotNull(device.wait(Until.findObject(By.text(label)),15000)) {
        device.dumpWindowHierarchy(File(context.filesDir,mode+"-window.xml")); shot("failure"); "Libellé absent : "+label
    }
    private fun click(label:String){
        repeat(20) {
            val candidate=device.findObject(By.text(label))
            if(candidate?.isEnabled==true){candidate.click();return}
            Thread.sleep(250)
        }
        val target=node(label)
        check(target.isEnabled){"Commande indisponible : "+label}
        target.click()
    }
    private fun shot(label:String){assertTrue(device.takeScreenshot(File(context.filesDir,mode+"-"+label+".png")))}
    private fun lab(stage:String) { http.newCall(Request.Builder().url(host+"/lab/"+stage).post("".toRequestBody(null)).build())
        .execute().use{assertEquals(200,it.code)} }
    private fun configure(labMode:String):SecureTokenStore {
        assertEquals(host,BuildConfig.NAXA_BASE_URL)
        assertEquals(host,BuildConfig.SUPABASE_URL)
        lab("reset/"+labMode)
        return SecureTokenStore(context).also{it.save("ui-fixture-token","ui-fixture-refresh")}
    }
    private fun enterAddress() {
        val label=node("Adresse e-mail du collaborateur")
        val edit=By.clazz("android.widget.EditText")
        val field=device.findObjects(edit).minByOrNull{
            kotlin.math.abs(it.visibleBounds.centerY()-label.visibleBounds.centerY())
        } ?: checkNotNull(device.wait(Until.findObject(edit),10000))
        field.click()
        field.setText("pilote@example.invalid")
        if(device.executeShellCommand("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
    }

    @Test fun partnerModuleStopsWhenParapharmacyDelegationIsWithdrawn() {
        val store=configure("para")
        try {
            val p=NaxaProfile(user,"responsable",true,activeWorkspace="partner",activePartnerId=site,activePartnerType="parapharmacie")
            val ops=NativeOperations(AuthRepository(store),p)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { NaxaTheme { Surface { PartnerAdministrationModule("partner-team",ops) } } } }
                node("Aucun élément dans cette liste.")
                click("Ouvrir les invitations de l’équipe")
                node("Masquer les invitations de l’équipe")
                node("Invitations de l’équipe")
                node("Adresse e-mail du collaborateur")
                click("Caisse")
                enterAddress()
                click("Vérifier l’invitation")
                lab("withdraw")
                click("Confirmer")
                node("Action non confirmée. Actualisez la liste avant de réessayer.")
                assertFalse(device.hasObject(By.text("Vérifier l’invitation")))
                assertFalse(device.hasObject(By.text("Technicien de laboratoire")))
                shot("para-revoked")
            }
            lab("check/para")
        } finally {store.clear()}
    }

    @Test fun pharmacyOffersOnlyServerRoleAndShowsDraftNotDelivery() {
        val store=configure("pharmacy")
        try {
            val p=NaxaProfile(user,"promoteur",true,activePharmacyId=site)
            val ops=NativeOperations(AuthRepository(store),p)
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { NaxaTheme { Surface {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        NativeInvitationsPanel(ops,requireNotNull(nativeStaffInvitationScope(p)))
                    }
                } } } }
                click("Préparateur")
                assertFalse(device.hasObject(By.text("Caisse")))
                enterAddress()
                click("Vérifier l’invitation")
                click("Confirmer")
                node("pilote@example.invalid · En attente")
                assertFalse(device.hasObject(By.text("Envoi confirmé")))
                shot("pharmacy-pending")
            }
            lab("check/pharmacy")
        } finally {store.clear()}
    }
}
