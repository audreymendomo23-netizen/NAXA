package cm.naxa.app

import android.content.Intent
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
class NativeAccessInvitationsUiTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val device=UiDevice.getInstance(i)
    private val context=i.targetContext
    private val host="http://10.0.2.2:8765"
    private val user="11111111-1111-4111-8111-111111111111"
    private val partner="22222222-2222-4222-8222-222222222222"
    private val mode=InstrumentationRegistry.getArguments().getString("theme")?:"default"
    private val http=OkHttpClient()
    private fun click(label:String){node(label).click()}
    private fun node(label:String)=checkNotNull(device.wait(Until.findObject(By.text(label)),15000)) {
        device.dumpWindowHierarchy(File(context.filesDir,mode+"-window.xml"))
        "Libellé absent : "+label
    }
    private fun shot(name:String){assertTrue(device.takeScreenshot(File(context.filesDir,mode+"-"+name+".png")))}
    private fun reset(lab:String):SecureTokenStore {
        assertEquals(host,BuildConfig.NAXA_BASE_URL)
        assertEquals(host,BuildConfig.SUPABASE_URL)
        http.newCall(Request.Builder().url(host+"/lab/reset/"+lab).post("".toRequestBody(null)).build()).execute()
            .use{assertEquals(200,it.code)}
        return SecureTokenStore(context).also{it.save("ui-fixture-token","ui-fixture-refresh")}
    }
    private fun verify(lab:String){http.newCall(Request.Builder().url(host+"/lab/check/"+lab).build()).execute().use{assertEquals(200,it.code)}}
    @Test fun accessLinkWaitsForTapAndShowsRefusalThenAccepts() {
        val store=reset("accept")
        try {
            val link="https://10.0.2.2:8765/invitation/acces#token="+"4a".repeat(32)
            // Real ACTION_VIEW entry point, with component explicit only to avoid relying on
            // Android OS association of the fixture hostname with an uninstalled web origin.
            val entry=Intent(Intent.ACTION_VIEW,android.net.Uri.parse(link),context,MainActivity::class.java)
            ActivityScenario.launch<MainActivity>(entry).use {
                node("Accepter une invitation")
                verify("before")
                click("Accepter l’invitation")
                node("Invitation non confirmée. Vérifiez le compte destinataire ou demandez un nouveau lien.")
                shot("accept-refusal")
                click("Accepter l’invitation")
                node("Invitation acceptée.")
                shot("accept-success")
            }
            verify("accept")
        } finally {store.clear()}
    }

    @Test fun preparesMaskedWhatsAppAndCancelsWithoutReportingSent() {
        val store=reset("whatsapp")
        try {
            val ops=NativeOperations(AuthRepository(store),NaxaProfile(user,"admin",true))
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { NaxaTheme {
                    Surface { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
                        NativeInvitationsPanel(ops,NativeInvitationScope("partner",partner,"holder",user))
                    } }
                } } }
                click("Préparer WhatsApp")
                node("Ouvrir WhatsApp ?")
                node("Destinataire : ••• 678. Le message n’est pas envoyé par NAXA+.")
                shot("wa-confirmation")
                click("Annuler")
                node("pilote@example.invalid · En attente")
                assertFalse(device.hasObject(By.text("Envoi confirmé")))
                shot("wa-cancel")
            }
            verify("whatsapp")
        } finally {store.clear()}
    }
}
