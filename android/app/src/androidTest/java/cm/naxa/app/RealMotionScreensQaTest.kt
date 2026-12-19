package cm.naxa.app

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class RealMotionScreensQaTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(inst)
    private val mode = InstrumentationRegistry.getArguments().getString("motion") ?: "on"
    private val candidate = InstrumentationRegistry.getArguments().getString("visualCandidate") == "candidat"
    private val office = "10000000-0000-4000-8000-000000000001"
    private val product = "20000000-0000-4000-8000-000000000001"
    private val user = "30000000-0000-4000-8000-000000000001"
    private fun text(label: String): UiObject2 =
        requireNotNull(device.wait(Until.findObject(By.text(label)), 12000)) { "Texte absent: $label" }
    private fun target(label:String): UiObject2 {
        repeat(4) {
            val item = device.findObject(By.desc(label)) ?: device.findObject(By.text(label))
            if(item != null) return item
            device.swipe(500,1000,500,540,20)
            device.waitForIdle()
        }
        error("Contrôle absent : $label")
    }
    private fun shot(tag:String) {
        val folder=requireNotNull(inst.targetContext.getExternalFilesDir("motion-proof"))
        assertTrue(device.takeScreenshot(File(folder,"$mode-$tag.png")))
    }
    private fun screen(role:String, dark:Boolean, ui:@androidx.compose.runtime.Composable (NativeOperations)->Unit,
                       exercise:()->Unit) {
        val scale = if(mode=="off") 0f else 1f
        assertEquals(scale,android.provider.Settings.Global.getFloat(inst.targetContext.contentResolver,
            android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,-1f),.001f)
        ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.getSharedPreferences("naxa_display",0).edit().putString("appearance",if(dark)"dark" else "light").apply()
                val tokenStore=SecureTokenStore(activity)
                tokenStore.save("qa-motion-$role","qa-motion-local-refresh")
                val ops=NativeOperations(AuthRepository(tokenStore),NaxaProfile(user, role, true,
                    activePharmacyId = if(role=="client") null else office))
                activity.setContent { NaxaTheme { Surface(Modifier.fillMaxSize().safeDrawingPadding()) { ui(ops) } } }
            }
            try { exercise() } finally { scenario.onActivity { SecureTokenStore(it).clear() } }
        }
    }

    @Test fun officeDeliveryBeforeAfterAndServerConfirmation() {
        for(dark in listOf(false,true)) screen("promoteur",dark,
            ui={ops->RegisterPage(ops, Register.OFFICE, "Mon officine")}) {
            text("Officine de qualification").click()
            val sw=target("Livraison à domicile")
            assertTrue(sw.isCheckable)
            shot("office-$dark-before")
            val bounds=sw.visibleBounds
            device.click(bounds.centerX(),bounds.centerY())
            assertTrue(device.wait(Until.hasObject(By.desc("Livraison à domicile").checked(true)),8000))
            shot("office-$dark-after")
            target("Enregistrer la zone").click()
            text("Enregistrement confirmé.")
        }
    }

    @Test fun marketDraftTapAndHoldKeepSameConfirmation() {
        for(dark in listOf(false,true)) screen("client",dark,
            ui={ops->MarketPage(ops,Market.PARA,back={},order={error("Pas de commande dans cette recette")})}) {
            text("Savon de qualification")
            target("Ajouter une unité de Savon de qualification").click()
            val clear=text("Vider")
            shot("market-$dark-before")
            clear.click()
            text("Vider ce panier ?")
            shot("market-$dark-tap")
            text("Conserver").click()
            val b=text("Vider").visibleBounds
            assertTrue(device.swipe(b.centerX(),b.centerY(),b.centerX(),b.centerY(),130))
            text("Vider ce panier ?")
            shot("market-$dark-hold")
            text("Conserver").click()
            text("Vider")
        }
    }

    @Test fun existingProductDetailAndFavoriteMutation() {
        for(dark in listOf(false,true)) screen("client",dark,ui={ops->
            ProductPage(ProductRoute(product,null),ops,NativeCartState(),back={},openCart={},search={})
        }) {
            text("Produit de qualification")
            shot("product-$dark-before")
            if(candidate) {
                target("Ajouter aux favoris").click()
                target("Retirer des favoris")
                shot("product-$dark-heart")
                target("Retirer des favoris").click()
                target("Ajouter aux favoris")
                shot("product-$dark-restored")
            } else {
                assertFalse(device.hasObject(By.text("Ajouter aux favoris")))
                assertFalse(device.hasObject(By.desc("Ajouter aux favoris")))
            }
        }
    }
}
