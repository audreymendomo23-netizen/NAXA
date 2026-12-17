package cm.naxa.app

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
class NaxaDsfManualHandoffVisualTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun openWorkbook() {
        val context = compose.activity
        val ops = NativeOperations(
            AuthRepository(SecureTokenStore(context)),
            NaxaProfile(userId="test-comptable",role="comptable",ageVerified=true)
        )
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    NaxaDsfWorkbookPanel(ops, canWrite=false, online=false)
                }
            }
        }
    }

    @Test fun normalAsksAndroidToSaveTheCorrectExcelFile() = assertModel("Normal","DSF_Normal_VEROUILLE-09-03-2021.xlsx")
    @Test fun smtAsksAndroidToSaveTheCorrectExcelFile() = assertModel("SMT","DSF_SMT_VEROUILLE-09-03-2021.xlsx")

    private fun assertModel(regime:String,filename:String) {
        openWorkbook()
        compose.onNodeWithText(regime).performScrollTo().assertIsDisplayed().performClick()
        compose.onNodeWithText("Enregistrer le modèle Excel intégré").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            val started = requireNotNull(shadowOf(compose.activity).nextStartedActivityForResult).intent
            assertEquals(Intent.ACTION_CREATE_DOCUMENT,started.action)
            assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",started.type)
            assertEquals(filename,started.getStringExtra(Intent.EXTRA_TITLE))
        }
    }

    @Test fun manualPortalButtonOpensOnlyCanonicalPublicUrlWithoutAFileOrIdentity() {
        openWorkbook()
        compose.onNodeWithText("Ouvrir le portail officiel DGI").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle {
            val started = requireNotNull(shadowOf(compose.activity).nextStartedActivity)
            assertEquals(Intent.ACTION_VIEW,started.action)
            assertEquals("https://teledeclaration-dgi.cm/?d=DSF",started.dataString)
            assertNull(started.clipData)
            assertNull(started.extras)
        }
    }
}
