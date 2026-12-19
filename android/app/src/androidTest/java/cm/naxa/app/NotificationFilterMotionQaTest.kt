package cm.naxa.app

import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotificationFilterMotionQaTest {
    private fun find(node: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.text?.toString() == label) return node
        return (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it), label) }
    }

    @Test fun switchesNotificationsBothWays() = verifyFilter("Toutes", "Non lues", true)
    @Test fun switchesHistoryBothWays() = verifyFilter("Commandes", "Achats confirmés", false)

    private fun verifyFilter(firstLabel: String, secondLabel: String, liveCount: Boolean) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val expectedMotion = InstrumentationRegistry.getArguments().getString("motion") == "on"
        assertEquals(if (expectedMotion) 1f else 0f,
            android.provider.Settings.Global.getFloat(inst.targetContext.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, -1f), .001f)
        val device = UiDevice.getInstance(inst)

        for (dark in listOf(false, true)) {
            val selected = mutableStateOf(false)
            val count = mutableStateOf(2)
            val calls = mutableListOf<Boolean>()
            ActivityScenario.launch(MotionQaHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                            Surface(Modifier.fillMaxSize().safeDrawingPadding()) {
                                Column {
                                    NaxaBinarySegmentedControl(selected.value, firstLabel,
                                        if (liveCount) "$secondLabel · ${count.value}" else secondLabel) {
                                        calls.add(it)
                                        selected.value = it
                                    }
                                    Text(if (selected.value) "Uniquement non lues" else "Vue complète")
                                }
                            }
                        }
                    }
                }
                fun waitText(label: String) {
                    assertTrue("Texte attendu: $label", device.wait(Until.hasObject(By.text(label)), 8000))
                    device.waitForIdle()
                }
                fun tab(label: String): AccessibilityNodeInfo {
                    val result = requireNotNull(find(inst.uiAutomation.rootInActiveWindow, label)) { "Onglet absent: $label" }
                    val chain = generateSequence(result) { it.parent }.take(5).toList()
                    android.util.Log.i("NaxaFilterQA", "$label: " + chain.joinToString { node ->
                        "${node.className}/selected=${node.isSelected}/click=${node.isClickable}/collection=${node.collectionItemInfo?.isSelected}"
                    })
                    // Android makes an already-selected Compose Tab non-clickable. Resolve its
                    // selected accessibility node before considering a clickable ancestor.
                    return chain.firstOrNull {
                        it.isSelected || it.collectionItemInfo?.isSelected == true || it.isClickable
                    } ?: result
                }
                waitText("Vue complète")
                assertTrue(tab(firstLabel).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                assertFalse(tab((if (liveCount) "$secondLabel · 2" else secondLabel)).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                assertTrue(tab((if (liveCount) "$secondLabel · 2" else secondLabel)).isClickable)
                device.findObject(By.text((if (liveCount) "$secondLabel · 2" else secondLabel))).click()
                waitText("Uniquement non lues")
                assertTrue(tab((if (liveCount) "$secondLabel · 2" else secondLabel)).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                assertFalse(tab(firstLabel).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                scenario.onActivity { count.value = 1 }
                waitText((if (liveCount) "$secondLabel · 1" else secondLabel))
                assertTrue(tab((if (liveCount) "$secondLabel · 1" else secondLabel)).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                assertTrue(tab(firstLabel).performAction(AccessibilityNodeInfo.ACTION_CLICK))
                waitText("Vue complète")
                assertTrue(tab(firstLabel).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                assertFalse(tab((if (liveCount) "$secondLabel · 1" else secondLabel)).let { it.isSelected || it.collectionItemInfo?.isSelected == true })
                scenario.onActivity { assertEquals(listOf(true, false), calls) }
            }
        }
    }
}
