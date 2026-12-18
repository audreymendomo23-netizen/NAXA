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

    @Test fun searchVariants() {
        assertTrue("Échéances de l’officine".matchesNaxaQuery("echeances  DE l'officine"))
        assertFalse("Vente".matchesNaxaQuery("achat"))
        assertTrue("À retirer".matchesNaxaQuery("a retirer"))
    }

    @Test fun deliveryFilters() {
        var selected by mutableStateOf<String?>(null)
        render { TaskFilters(listOf("En route","Livrée","Livrée"),selected) {selected=it} }
        ui.onNodeWithText("Livrée · 2").performScrollTo().performClick().assertIsSelected()
        capture("delivery-filter")
        ui.runOnIdle { assertEquals("Livrée",selected) }
        ui.onNodeWithText("Tout · 3").performScrollTo().performClick()
        ui.runOnIdle { assertNull(selected) }
    }

    @Test fun fiscalMethods() {
        var excel by mutableStateOf(false)
        render { DsfMethodSwitch(excel,true) {excel=it} }
        ui.onNodeWithText("Comptabilité").assertIsSelected()
        capture("dsf-bookkeeping")
        ui.onNodeWithText("Classeur Excel").performClick().assertIsSelected()
        capture("dsf-excel")
        ui.onNodeWithText("Comptabilité").performClick().assertIsSelected()
    }

    @Test fun incompleteDsfKeepsOriginalPage() {
        val models=org.json.JSONArray()
        val stats=org.json.JSONArray()
        repeat(6) { index ->
            models.put(org.json.JSONObject().put("page","État "+index).put("fieldCount",14))
            stats.put(org.json.JSONObject().put("missing",if(index==5) 2 else 0))
        }
        var page=""
        render { DsfPageDirectory(models,stats,true) {page=it.getString("page")} }
        ui.onNodeWithText("Obligatoires manquants").performClick()
        ui.onNodeWithText("État 0",substring=true).assertDoesNotExist()
        capture("dsf-incomplete")
        ui.onNodeWithText("État 5",substring=true).performClick()
        ui.runOnIdle {assertEquals("État 5",page)}
    }

    @Test fun readonlyDsfDoesNotDiscardEdits() {
        val models=org.json.JSONArray().put(org.json.JSONObject().put("page","Bilan").put("fieldCount",1))
        render { DsfPageDirectory(models,null,false) {error("Page inaccessible")} }
        ui.onNodeWithText("Bilan",substring=true).assertIsNotEnabled()
    }

    @Test @Config(sdk=[35],qualifiers="fr-rCM-w840dp-h700dp-normal-land-xhdpi")
    fun tabletDetail() {
        render { DetailFields(listOf("Référence" to "Ticket 42","Débit" to "45 000 FCFA","Origine" to "")) }
        ui.onNodeWithText("45 000 FCFA",useUnmergedTree=true).assertIsDisplayed()
        ui.onNodeWithText("Non renseigné",useUnmergedTree=true).assertIsDisplayed()
        capture("tablet-detail")
    }

    @Test fun readableCompactErrors() {
        var retries=0
        render {
            val density=androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit.Density(density.density,1.6f)) {
                RecoveryNotice("Connexion interrompue. Votre saisie est conservée.") { retries++ }
            }
        }
        ui.onNodeWithText("Réessayer").assertIsDisplayed().performClick()
        ui.runOnIdle {assertEquals(1,retries)}
        capture("large-text-recovery")
    }

    @Test fun largeChoiceKeepsIdentifier() {
        val choices=(1..9).associate { "key-"+it to "Établissement "+it }
        var picked by mutableStateOf("key-1")
        render { OptionPicker(choices,picked) {picked=it} }
        ui.onNodeWithText("Établissement 1").performClick()
        ui.onNode(hasSetTextAction()).performTextInput("etablissement 9")
        ui.onNodeWithText("Établissement 9").performClick()
        ui.runOnIdle {assertEquals("key-9",picked)}
    }

    @Test fun reportSeparatesAbsentAndZero() {
        val report=org.json.JSONObject().put("pharmacie","Officine de test").put("personnel","Agent de test")
            .put("phase","opening").put("source_kind","caisse")
            .put("metrics",org.json.JSONObject().put("references_en_ecart",0).put("references_comptees",42)
                .put("fond_initial_fcfa",org.json.JSONObject.NULL))
        render { ServiceReportSummary(report) }
        ui.onNodeWithText("0",useUnmergedTree=true).assertExists()
        ui.onNodeWithText("42",useUnmergedTree=true).assertExists()
        ui.onNodeWithText("Fond initial (FCFA)",useUnmergedTree=true).assertDoesNotExist()
        capture("service-report")
    }

    @Test fun compactFiltersAtDoubleScale() {
        var selected by mutableStateOf(true)
        render {
            val density=androidx.compose.ui.platform.LocalDensity.current
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density,2f)) {
                ResultCount(if(selected) 2 else 17,17) { selected=false }
                if(selected) NaxaLoadingRows(label="Chargement des dossiers")
            }
        }
        ui.onNodeWithText("Chargement des dossiers").assertIsDisplayed()
        ui.onNodeWithText("Effacer les filtres").assertIsDisplayed().assertHeightIsAtLeast(48.dp)
        capture("filters-200")
        ui.onNodeWithText("Effacer les filtres").performClick()
        ui.onNodeWithText("17 sur 17").assertIsDisplayed()
    }

    @Test fun helpFilterAndRecovery() {
        ui.setContent { NaxaTheme { NativeHelp {} } }
        ui.onNode(hasSetTextAction()).performTextInput("zzz000zzz")
        ui.onNodeWithText("Aucune réponse. Essayez un autre mot.").assertExists()
        ui.onNodeWithText("Effacer les filtres").performClick()
        ui.onNodeWithText("Effacer les filtres").assertDoesNotExist()
        capture("help-reset")
    }

    @Test fun professionalNavigation() {
        checkDestinations(false)
    }

    @Test @Config(sdk=[35],qualifiers="fr-rCM-w840dp-h700dp-normal-land-xhdpi")
    fun professionalRail() {
        checkDestinations(true)
    }

    private fun checkDestinations(rail:Boolean) {
        val profiles = listOf("promoteur","pharmacie","responsable","caisse","comptable",
            "pharmacien","gestionnaire_stock","magasinier").map { it to NaxaNativeWorkspaceCatalog.pharmacy(it) } +
            listOf("medecin" to NaxaNativeWorkspaceCatalog.medicalExams("medecin"),
                "technicien" to NaxaNativeWorkspaceCatalog.medicalExams("technicien"),
                "partenaire" to NaxaNativeWorkspaceCatalog.partner("owner","parapharmacie"))
        var active by mutableIntStateOf(0)
        var selected by mutableIntStateOf(0)
        ui.setContent {
            NaxaTheme {
                key(active) {
                    val definition=profiles[active].second
                    NaxaWorkspaceScaffold(title=definition.title,
                        destinations=definition.pages.map { workspaceDestination(it.title) },
                        selected=selected,onSelect={ selected=it },menuActions=emptyList()) { pads ->
                        Column(Modifier.fillMaxSize().padding(pads).padding(16.dp)) {
                            Text("Données de test")
                            Text(definition.pages[selected].title,style=MaterialTheme.typography.headlineSmall)
                            definition.pages[selected].modules.forEach { Text(it.title) }
                        }
                    }
                }
            }
        }
        profiles.forEachIndexed { index,(id,definition) ->
            ui.runOnIdle { selected=0; active=index }
            assertTrue(definition.pages.isNotEmpty())
            definition.pages.indices.forEach { page ->
                if(page<4) {
                    ui.onNodeWithTag("workspace_tab_"+page).assertIsDisplayed().performClick().assertIsSelected()
                } else {
                    ui.onNodeWithContentDescription("Ouvrir le menu").performClick()
                    ui.onNodeWithTag("workspace_more_"+page).performScrollTo().performClick()
                }
                ui.runOnIdle { assertEquals(page,selected) }
            }
            capture((if(rail) "rail-" else "phone-")+id)
        }
    }

    @Test fun searchAnimationDoesNotSubmitTwice() {
        var calls=0
        var loading by mutableStateOf(false)
        render { CatalogueSearchAction(loading,true) { calls++; loading=true } }
        ui.onNodeWithText("Rechercher").performClick()
        ui.onNode(SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription,"Recherche en cours"),useUnmergedTree=true).assertExists()
        ui.onNode(hasClickAction()).assertIsNotEnabled()
        capture("search-wait")
        ui.runOnIdle { assertEquals(1,calls); loading=false }
        ui.onNodeWithText("Rechercher").assertIsEnabled()
        ui.runOnIdle { assertEquals(1,calls) }
    }

    @Test fun reportAdviceKeepsLocalAndRemoteSeparate() {
        var online by mutableStateOf(false)
        render {
            val response=org.json.JSONObject().put("status",if(online)"disponible" else "local")
                .put("actions",org.json.JSONArray().put("Vérifier le comptage").put("Vérifier le comptage"))
                .put("points",org.json.JSONArray().put("Références comptées · 3"))
            ServiceAnalysisPanel(response)
        }
        ui.onNodeWithText("Conseils locaux").assertExists()
        ui.onNodeWithText("• Références comptées · 3").assertDoesNotExist()
        ui.onAllNodesWithText("• Vérifier le comptage").assertCountEquals(1)
        capture("jia-local")
        ui.runOnIdle { online=true }
        ui.onNodeWithText("Conseils locaux").assertDoesNotExist()
        ui.onNodeWithText("• Références comptées · 3").assertExists()
        capture("jia-remote-fixture")
    }
}
