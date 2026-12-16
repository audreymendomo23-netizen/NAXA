package cm.naxa.app

import android.graphics.Bitmap
import androidx.compose.material.icons.rounded.SupportAgent
import android.graphics.Canvas
import java.io.File
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Isolated presentation checks. Only in-memory fixtures, no network or payment. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35],qualifiers="fr-rCM-w360dp-h780dp-normal-port-xhdpi")
class BusinessRendersTest {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private fun capture(name: String) {
        ui.waitForIdle()
        val file = File(System.getProperty("proofDir"), "fixture-$name.png")
        file.parentFile!!.mkdirs()
        val image = ui.runOnUiThread {
            val root = ui.activity.window.decorView
            Bitmap.createBitmap(root.width,root.height,Bitmap.Config.ARGB_8888).also { root.draw(Canvas(it)) }
        }
        file.outputStream().use { check(image.compress(Bitmap.CompressFormat.PNG,100,it)) }
        image.recycle()
    }

    private fun render(content: @Composable () -> Unit) {
        ui.setContent {
            NaxaTheme {
                Surface {
                    Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Text("Données de test",style=MaterialTheme.typography.labelLarge)
                        content()
                    }
                }
            }
        }
    }

    @Test fun offerAndQuantity() {
        val cart=NativeCartState()
        val id="f21d9ad2-9c94-48ed-96bf-27cdb7891788"
        val offer=NativePartnerOffer("60d53618-988c-4db2-bc72-1a76454acb82","Officine de test",2,1200)
        val medicine=NativeMedicine(id,"Article test",null,null,null,"disponible",1,1200,emptyList(),id,listOf(offer))
        var opened=0
        render { NativeProductOfferActions(medicine,cart,{opened++},{},false) }
        capture("cart-before")
        ui.mainClock.autoAdvance=false
        ui.onNodeWithText("Ajouter au panier").performClick()
        repeat(12) {
            ui.mainClock.advanceTimeBy(48)
            capture("cart-"+it.toString().padStart(2,'0'))
        }
        ui.mainClock.autoAdvance=true
        ui.onNodeWithContentDescription("Réduire la quantité").assertIsNotEnabled()
        ui.onNodeWithContentDescription("Augmenter la quantité").performClick()
        ui.onNodeWithContentDescription("Augmenter la quantité").assertIsNotEnabled()
        capture("cart-max")
        ui.onNodeWithText("Voir mon panier (2)").performClick()
        ui.runOnIdle { assertEquals(2,cart.lines.single().quantity); assertEquals(1,opened) }
        ui.onNodeWithContentDescription("Réduire la quantité").performClick()
        ui.runOnIdle { assertEquals(1,cart.lines.single().quantity) }
    }

    @Test fun inventoryFilters() {
        var filter by mutableStateOf<String?>(null)
        render { WorkStockOverview(listOf("Rupture","Stock faible","Stock faible"),filter) {filter=it} }
        ui.onNodeWithText("Stock faible · 2").performClick().assertIsSelected()
        capture("stock")
        ui.runOnIdle { assertEquals("Stock faible",filter) }
        ui.onNodeWithText("Stock faible · 2").performClick().assertIsNotSelected()
        ui.runOnIdle { assertNull(filter) }
    }

    @Test fun missionStates() {
        var state by mutableStateOf("picked_up")
        render { MissionMilestones(state,when(state) { "picked_up" -> "En route"; "arrived" -> "Livreur arrivé"; else -> "Livraison annulée" }) }
        ui.onNodeWithText("3 / 5",useUnmergedTree=true).assertExists()
        capture("courier-route")
        ui.mainClock.autoAdvance=false
        ui.runOnIdle {state="arrived"}
        repeat(10) {
            ui.mainClock.advanceTimeBy(48)
            capture("courier-"+it.toString().padStart(2,'0'))
        }
        ui.mainClock.autoAdvance=true
        ui.onNodeWithText("4 / 5",useUnmergedTree=true).assertExists()
        capture("courier-arrived")
        ui.runOnIdle {state="cancelled"}
        ui.onNodeWithText("4 / 5",useUnmergedTree=true).assertDoesNotExist()
        ui.onNodeWithText("5 / 5",useUnmergedTree=true).assertDoesNotExist()
    }
    @Test fun paymentIsNotConfirmedByDeclaration() {
        var done by mutableStateOf(false)
        render { FinanceStatus(if(done)"Paiement confirmé par la pharmacie." else "Déclaration transmise",done) }
        ui.onNodeWithText("Déclaration transmise").assertExists()
        ui.onNodeWithText("Paiement confirmé par la pharmacie.").assertDoesNotExist()
        capture("payment-review")
        ui.runOnIdle {done=true}
        capture("payment-approved")
        ui.onNodeWithText("Paiement confirmé par la pharmacie.").assertExists()
        ui.onNodeWithText("Déclaration transmise").assertDoesNotExist()
    }

    @Test fun serviceSelection() {
        val visits=mutableListOf<Market>()
        render {
            SearchScene {}
            NaxaActionTile("Assistance NAXA","",androidx.compose.material.icons.Icons.Rounded.SupportAgent,
                highlighted=true,onClick={})
            ServiceStrip { visits.add(it) }
        }
        ui.onNodeWithText("Assistance NAXA").assertIsDisplayed()
        capture("services")
        ui.onNodeWithText(Market.DUTY.label).performClick()
        ui.onNodeWithText(Market.HISTORY.label).performScrollTo().assertIsDisplayed().performClick()
        assertEquals(listOf(Market.DUTY,Market.HISTORY),visits)
        capture("services-end")
    }
    @Test fun unreadAndUnknownStates() {
        var read by mutableIntStateOf(1)
        render {
            WorkHeadline("Notifications","Mon espace")
            ReadingSummary(read,3)
            ReadingSummary(0,0)
            CareTrend(emptyList(),0f,0f,"")
        }
        ui.onNodeWithText("2 messages à lire",useUnmergedTree=true).assertExists()
        ui.onNodeWithText("Aucune mesure").assertExists()
        capture("unread")
        ui.runOnIdle {read=3}
        ui.onNodeWithText("Tout est lu",useUnmergedTree=true).assertExists()
        capture("read")
    }

    @Test @Config(sdk=[35],qualifiers="fr-rCM-w412dp-h892dp-normal-long-port-420dpi")
    fun administrativeIndicators() {
        render {
            FinanceTotals("Pharmacies hors démonstration","28","12 quartiers déclarés")
            NetworkAlerts("—","3")
        }
        ui.onNodeWithText("—",useUnmergedTree=true).assertExists()
        ui.onNodeWithText("Pharmacies indisponibles",useUnmergedTree=true).assertExists()
        capture("admin-alerts")
    }

    @Test fun offerWithoutPrice() {
        val row = org.json.JSONObject().put("name","Examen de test").put("city","Douala")
        render { PublicOfferSummary(row) }
        ui.onNodeWithText("Tarif à confirmer").assertIsDisplayed()
        ui.onNodeWithText("0 FCFA").assertDoesNotExist()
        capture("offer-no-price")
    }

    @Test fun registerAmountSource() {
        var opened=false
        render {
            WorkHeadline("Ventes","Officine de test")
            WorkRecordLine("Vente",listOf("Référence" to "Ticket 27","Total net" to "12 500 FCFA"),"Payée") { opened=true }
        }
        ui.onNodeWithText("Total net",useUnmergedTree=true).assertExists()
        ui.onNodeWithText("12 500 FCFA",useUnmergedTree=true).assertExists()
        capture("register")
        ui.onNodeWithText("Ticket 27").performClick()
        ui.runOnIdle { assertTrue(opened) }
    }

    @Test fun verificationReturnsToEditing() {
        var busy by mutableStateOf(false)
        var failed by mutableStateOf(false)
        render { AccountOtp("123456",busy,failed) {} }
        capture("code-entry")
        ui.mainClock.autoAdvance=false
        ui.runOnIdle { busy=true }
        repeat(5) {
            ui.mainClock.advanceTimeBy(180)
            capture("code-motion-$it")
        }
        ui.mainClock.autoAdvance=true
        ui.runOnIdle { busy=false; failed=true }
        ui.onNodeWithContentDescription("Code de vérification").assertIsEnabled()
        capture("code-correction")
    }
}
