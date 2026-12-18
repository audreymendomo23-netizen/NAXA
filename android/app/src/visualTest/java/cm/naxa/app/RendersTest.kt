package cm.naxa.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rCM-w412dp-h892dp-normal-long-port-420dpi")
class RendersTest {
 @get:Rule val compose = createAndroidComposeRule<MainActivity>()

 private fun shot(name:String) {
   // The IO dispatcher can still be decoding after Compose becomes idle.
   // Do not wait on intermediate frames, which intentionally include loading.
   val photoTag=when(name) {
     "guest","compact-guest","dark-guest" -> "guest_photo_ready"
     "login","compact-login","dark-login" -> "entry_photo_ready"
     "signup" -> "account_banner_ready"
     else -> null
   }
   if(photoTag!=null) {
     val photos=compose.onAllNodesWithTag(photoTag,useUnmergedTree=true)
     compose.waitUntil(timeoutMillis=8000L) { photos.fetchSemanticsNodes().isNotEmpty() }
     photos[0].assertIsDisplayed()
   }
   compose.waitForIdle()
   val file=File(System.getProperty("proofDir"),"$name.png")
   file.parentFile!!.mkdirs()
   val bitmap=compose.runOnUiThread {
     val view=compose.activity.window.decorView
     Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).also {
       view.draw(Canvas(it))
     }
   }
   file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
   bitmap.recycle()
 }

 private var number=0
 private fun sample(count:Int) {
    repeat(count) {
       compose.mainClock.advanceTimeBy(48L)
       shot("seq"+ (number++).toString().padStart(3,'0'))
    }
 }
 @Test fun access(){
  compose.waitForIdle()
  compose.onNodeWithText("Me connecter").assertExists()
  compose.mainClock.autoAdvance=false
  sample(20)
  shot("login")
  compose.mainClock.autoAdvance=true
  compose.onNodeWithText("Continuer en visiteur").performScrollTo()
  shot("login-more")
  compose.mainClock.autoAdvance=false
  sample(5)
  compose.onNodeWithText("Continuer en visiteur").performClick()
  sample(20)
  compose.mainClock.autoAdvance=true
  compose.waitForIdle()
  shot("guest")
  compose.onNodeWithText("Nos univers").performScrollTo()
  compose.onNodeWithTag("universe_board").performScrollTo()
  shot("universes")
  compose.onNodeWithText("Rechercher un médicament").performScrollTo()
  compose.mainClock.autoAdvance=false
  compose.onNodeWithText("Rechercher un médicament").performClick()
  sample(11)
  compose.mainClock.autoAdvance=true
  shot("search")
  compose.onNodeWithText("Rechercher").assertIsNotEnabled()
  compose.mainClock.autoAdvance=false
  compose.onNodeWithTag("catalogue_query").performClick()
  sample(10)
  compose.mainClock.autoAdvance=true
  compose.onNodeWithTag("catalogue_query").performTextInput("pa")
  compose.onNodeWithText("Rechercher").assertIsEnabled()
  shot("query")
  compose.onNodeWithText("Achats").performClick()
  shot("purchases")
  compose.onNodeWithText("Recherche").performClick()
  compose.onNodeWithText("pa").assertExists()
  compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
  compose.onNodeWithText("Votre pharmacie").assertExists()
  compose.onNodeWithContentDescription("Ouvrir le menu").performClick()
  compose.onAllNodes(hasText("Centre d’aide") and hasAnyAncestor(hasTestTag("workspace_drawer"))).assertCountEquals(1)
  shot("drawer")
  compose.onNodeWithText("Profil").performClick()
  compose.onNodeWithText("Mon profil").assertExists()
  shot("profile")
 }
 @Test fun signup(){
  compose.onNodeWithText("Créer mon compte").performScrollTo().performClick()
  shot("signup")
 }
 @Test fun reset(){
  compose.onNodeWithText("Mot de passe oublié").performScrollTo().performClick()
  shot("reset")
 }
 @Test fun dark(){
  compose.onNodeWithContentDescription("Apparence").performClick()
  compose.onNodeWithText("Sombre").performClick()
  compose.onNodeWithText("Fermer").performClick()
  shot("dark-login")
  compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
  shot("dark-guest")
  compose.onNodeWithTag("universe_board").performScrollTo()
  shot("dark-universes")
 }
 @Test @Config(sdk=[35],qualifiers="fr-rCM-w840dp-h700dp-normal-land-xhdpi")
 fun tablet(){
   compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
   compose.onNodeWithText("Recherche").assertIsDisplayed().performClick()
   compose.onNodeWithText("Trouver un médicament").assertIsDisplayed()
   shot("tablet-search")
 }
 @Test @Config(sdk=[35],qualifiers="fr-rCM-w320dp-h610dp-normal-port-xhdpi")
 fun compact(){
   shot("compact-login")
   compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
   shot("compact-guest")
   compose.onNodeWithText("Achats").performClick()
   compose.onNodeWithText("Explorer le catalogue").performScrollTo().performClick()
   compose.onNodeWithText("Trouver un médicament").assertExists()
 }

 @Test fun keyboardAndRecoveryBack() {
   val fields=compose.onAllNodes(hasSetTextAction())
   fields[0].performScrollTo().performClick().performTextInput("visiteur-test")
   fields[0].performImeAction()
   fields[1].assertIsFocused().performImeAction()
   fields[1].assertIsNotFocused()
   compose.onNodeWithText("Se connecter").assertIsNotEnabled()
   compose.onNodeWithText("Mot de passe oublié").performScrollTo().performClick()
   compose.onNodeWithText("Retrouver mon compte").assertExists()
   compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
   compose.onNodeWithText("Me connecter").assertExists()
   compose.onNodeWithText("visiteur-test").assertExists()
   compose.onNodeWithText("Se connecter").assertIsNotEnabled()
 }
 @Test fun noMatchThenOpenProfile() {
   compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
   compose.onNodeWithContentDescription("Ouvrir le menu").performClick()
   val input=compose.onNode(hasSetTextAction() and hasAnyAncestor(hasTestTag("workspace_drawer")))
   input.performTextInput("zzzzzzzz")
   compose.onNodeWithText("Aucun service trouvé").assertIsDisplayed()
   shot("drawer-empty")
   input.performTextReplacement("profil")
   compose.onNodeWithText("Profil").performClick()
   compose.onNodeWithText("Mon profil").assertExists()
   compose.onNodeWithContentDescription("Ouvrir le menu").performClick()
   compose.onNodeWithText("Centre d’aide").assertExists()
 }
 @Test @Config(sdk=[35],qualifiers="fr-rCM-w320dp-h610dp-normal-port-xhdpi")
 fun compactRegistrationKeyboard(){
   compose.onNodeWithText("Créer mon compte").performScrollTo().performClick()
   val fields=compose.onAllNodes(hasSetTextAction())
   fields[0].performScrollTo().performClick().performImeAction()
   fields[1].assertIsFocused().performImeAction()
   fields[2].assertIsFocused().performImeAction()
   fields[2].assertIsNotFocused()
   compose.onNodeWithText("Continuer").performScrollTo().assertIsDisplayed().assertIsNotEnabled()
   shot("compact-registration")
 }
}
