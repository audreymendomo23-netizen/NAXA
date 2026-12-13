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
  shot("age")
  compose.mainClock.autoAdvance=false
  sample(6)
  compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performClick()
  sample(14)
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
  compose.mainClock.autoAdvance=false
  compose.onNodeWithText("Rechercher un médicament").performClick()
  sample(11)
  compose.mainClock.autoAdvance=true
  shot("search")
  compose.onNodeWithText("Rechercher").assertIsNotEnabled()
  compose.mainClock.autoAdvance=false
  compose.onNode(hasSetTextAction()).performClick()
  sample(10)
  compose.mainClock.autoAdvance=true
  compose.onNode(hasSetTextAction()).performTextInput("pa")
  compose.onNodeWithText("Rechercher").assertIsEnabled()
  shot("query")
  compose.onNodeWithText("Achats").performClick()
  shot("purchases")
  compose.onNodeWithText("Recherche").performClick()
  compose.onNodeWithText("pa").assertExists()
  compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
  compose.onNodeWithText("Votre pharmacie").assertExists()
  compose.onNodeWithContentDescription("Ouvrir le menu").performClick()
  shot("drawer")
  compose.onNodeWithText("Profil").performClick()
  compose.onNodeWithText("Mon profil").assertExists()
  shot("profile")
 }
 @Test fun signup(){
  compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performClick()
  compose.onNodeWithText("Créer mon compte").performScrollTo().performClick()
  shot("signup")
 }
 @Test fun reset(){
  compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performClick()
  compose.onNodeWithText("Mot de passe oublié").performClick()
  shot("reset")
 }
 @Test fun dark(){
  compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performClick()
  compose.onNodeWithContentDescription("Apparence").performClick()
  compose.onNodeWithText("Sombre").performClick()
  compose.onNodeWithText("Fermer").performClick()
  shot("dark-login")
  compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
  shot("dark-guest")
 }
 @Test @Config(sdk=[35],qualifiers="fr-rCM-w840dp-h700dp-normal-land-xhdpi")
 fun tablet(){
   compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performScrollTo().performClick()
   compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
   compose.onNodeWithText("Recherche").assertIsDisplayed().performClick()
   compose.onNodeWithText("Trouver un médicament").assertIsDisplayed()
   shot("tablet-search")
 }
 @Test @Config(sdk=[35],qualifiers="fr-rCM-w320dp-h610dp-normal-port-xhdpi")
 fun compact(){
   compose.onNodeWithText("Je confirme avoir 18 ans ou plus").performScrollTo().performClick()
   shot("compact-login")
   compose.onNodeWithText("Continuer en visiteur").performScrollTo().performClick()
   shot("compact-guest")
   compose.onNodeWithText("Achats").performClick()
   compose.onNodeWithText("Explorer le catalogue").performScrollTo().performClick()
   compose.onNodeWithText("Trouver un médicament").assertExists()
 }
}
