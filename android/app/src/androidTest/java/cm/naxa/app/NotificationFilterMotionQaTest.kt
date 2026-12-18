package cm.naxa.app

import android.animation.ValueAnimator
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotificationFilterMotionQaTest {
    @get:Rule val compose = createAndroidComposeRule<MotionQaHostActivity>()

    @Test fun switchesBothWaysAndKeepsOneAccessibleSelection() {
        val expectedMotion = InstrumentationRegistry.getArguments().getString("motion") == "on"
        assertEquals(expectedMotion, ValueAnimator.areAnimatorsEnabled())
        val selected = mutableStateOf(false)
        val count = mutableStateOf(2)
        val calls = mutableListOf<Boolean>()
        compose.setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Column {
                    NotificationReadFilter(selected.value, "Non lues · ${count.value}") {
                        calls.add(it)
                        selected.value = it
                    }
                    Text(if (selected.value) "Uniquement non lues" else "Vue complète")
                }
            }
        }
        compose.onNodeWithText("Toutes").assertIsSelected()
        compose.onNodeWithText("Non lues · 2").assertIsNotSelected().assertHasClickAction()
        compose.onNodeWithText("Non lues · 2").performTouchInput { click() }
        compose.onNodeWithText("Non lues · 2").assertIsSelected()
        compose.onNodeWithText("Toutes").assertIsNotSelected()
        compose.onNodeWithText("Uniquement non lues").assertIsDisplayed()
        compose.runOnIdle { count.value = 1 }
        compose.onNodeWithText("Non lues · 1").assertIsSelected()
        compose.onNodeWithText("Toutes").performClick().assertIsSelected()
        compose.onNodeWithText("Non lues · 1").assertIsNotSelected()
        compose.onNodeWithText("Vue complète").assertIsDisplayed()
        compose.runOnIdle { assertEquals(listOf(true, false), calls) }
    }
}
