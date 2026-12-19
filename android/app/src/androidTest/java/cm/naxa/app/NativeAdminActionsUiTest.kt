package cm.naxa.app

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class NativeAdminActionsUiTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val device=UiDevice.getInstance(i)
    private val context=i.targetContext
    private val host="http://10.0.2.2:8765"
    private val owner="11111111-1111-4111-8111-111111111111"
    private val partner="22222222-2222-4222-8222-222222222222"
    private val mode=InstrumentationRegistry.getArguments().getString("theme") ?: "default"

    private fun waitFor(label:String): androidx.test.uiautomator.UiObject2 {
        return device.wait(Until.findObject(By.text(label)),10000) ?: run {
            device.takeScreenshot(File(context.filesDir,mode+"-failure.png"))
            val root=File(context.filesDir,mode+"-window.xml")
            device.dumpWindowHierarchy(root)
            val text=Regex("text=\"([^\"]+)\"").findAll(root.readText())
                .map { it.groupValues[1] }.joinToString(" | ")
            error("Absent: "+label+" ; fenêtre="+text)
        }
    }
    private fun click(label:String) { waitFor(label).click() }
    private fun shot(name:String) { assertTrue(device.takeScreenshot(File(context.filesDir,mode+"-"+name+".png"))) }

    @Test fun confirmsAndRejectsUniverseActions() {
        lab("universe")
        val store=SecureTokenStore(context)
        store.save("ui-fixture-token","ui-fixture-refresh")
        try {
            val ops=NativeOperations(AuthRepository(store),NaxaProfile(owner,"admin",true))
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { NaxaTheme {
                    Surface { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) { AdminUniverseStatus(ops) } }
                } } }
                click("Ouvrir Parapharmacie")
                waitFor("Ouvrir Parapharmacie ?")
                shot("univers-confirmation")
                click("Annuler")
                click("Ouvrir Parapharmacie")
                click("Ouvrir")
                waitFor("Le nouvel état est confirmé.")
                waitFor("Fermer Parapharmacie")
                shot("univers-succes")
                click("Ouvrir Bébé & Maman")
                click("Ouvrir")
                waitFor("Changement non confirmé. L’état actuel va être actualisé.")
                waitFor("Ouvrir Bébé & Maman")
                shot("univers-refus")
            }
            checkLab("universe")
        } finally { store.clear() }
    }

    @Test fun confirmsAndRejectsPartnerPosition() {
        lab("partner")
        val store=SecureTokenStore(context)
        store.save("ui-fixture-token","ui-fixture-refresh")
        try {
            val ops=NativeOperations(AuthRepository(store),NaxaProfile(owner,"admin",true))
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { it.setContent { NaxaTheme {
                    var report by remember { mutableStateOf("") }
                    val scope=rememberCoroutineScope()
                    Surface { Column(Modifier.fillMaxSize().padding(12.dp)) {
                        AdminPartnerPositionForm("4.05","9.7",true) { latitude,longitude ->
                            scope.launch {
                                report=runCatching { ops.changeAdminPartnerPosition(partner,latitude,longitude) }
                                    .fold({ "Position confirmée dans la recette" },{ android.util.Log.i("NaxaAdminUI","Position refus: "+it.javaClass.simpleName+" "+it.message); "Position refusée dans la recette" })
                            }
                        }
                        Text(report)
                    } }
                } } }
                click("Modifier la position de référence")
                waitFor("La position renseignée par le professionnel reste prioritaire.")
                shot("position-confirmation")
                click("Annuler")
                click("Modifier la position de référence")
                click("Enregistrer")
                waitFor("Position refusée dans la recette")
                shot("position-refus")
                click("Modifier la position de référence")
                click("Enregistrer")
                waitFor("Position confirmée dans la recette")
                shot("position-succes")
            }
            checkLab("partner")
        } finally { store.clear() }
    }

    private fun lab(mode:String) {
        assertEquals(host,BuildConfig.NAXA_BASE_URL)
        assertEquals(host,BuildConfig.SUPABASE_URL)
        assertEquals("local-admin-fixture-only",BuildConfig.SUPABASE_ANON_KEY)
        val request=Request.Builder().url("$host/lab/reset/"+mode).post("".toRequestBody(null)).build()
        OkHttpClient().newCall(request).execute().use { assertEquals(200,it.code) }
    }
    private fun checkLab(mode:String) {
        OkHttpClient().newCall(Request.Builder().url("$host/lab/check/"+mode).build()).execute().use {
            assertEquals("Aucune commande après Annuler et une requête par confirmation",200,it.code)
        }
    }
}
