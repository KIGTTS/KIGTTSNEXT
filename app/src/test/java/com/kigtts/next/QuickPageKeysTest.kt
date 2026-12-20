package com.kigtts.next

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.state.*
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.ui.home.*
import com.kigtts.next.ui.settings.QuickPageKeysPrompt
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
class QuickPageKeysTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()
    private fun model() = testAppModel(app).also { compose.activity.viewModelStore.put("paging", it) }

    @Test fun onlyRecommendOnEnteringInkAndRememberOptOut() {
        val model = model()
        val pref = model.quickPageKeys
        assertFalse(pref.enabled.value)
        val normal = model.state.value.theme.copy(inkScreen = false)
        val ink = normal.copy(inkScreen = true)
        compose.setContent {
            val state by model.state.collectAsState()
            KigttsTheme(state.theme) { QuickPageKeysPrompt(pref) }
        }
        compose.runOnIdle { model.theme(ink) }
        compose.onNodeWithText("暂不开启").performClick()
        compose.runOnIdle { model.theme(ink) }
        compose.onNodeWithText("暂不开启").assertDoesNotExist()
        compose.runOnIdle { model.theme(normal); model.theme(ink) }
        compose.onNodeWithText("下次不再提醒").performClick()
        compose.onNodeWithText("开启").performClick()
        compose.runOnIdle { assertTrue(pref.enabled.value) }
        val restart = QuickPageKeysPreference(app)
        assertTrue(restart.enabled.value)
        restart.choose(false)
        QuickPageKeysPreference(app).also {
            it.inkModeChanged(true)
            assertFalse(it.prompt.value)
            assertFalse(it.enabled.value)
        }
    }

    @Test fun gridAndRowUseTheirCurrentViewportAndStopAtEdges() {
        val model = model()
        val first = model.state.value.selectedCategory
        val categories = listOf(first, "组二")
        val phrases = List(36) { QuickPhrase("词条$it", first) } + QuickPhrase("下一组", "组二")
        var singleRow by mutableStateOf(false)
        var landscape by mutableStateOf(false)
        var expanded by mutableStateOf(true)
        compose.setContent {
            val current by model.state.collectAsState()
            val state = current.copy(theme = current.theme.copy(inkScreen = !singleRow),
                panel = if (expanded) HomePanel.QUICK_TEXT else null,
                panelHeight = if (singleRow) HomePanelSizes.PEEK else 276f)
            KigttsTheme(state.theme) {
                if (landscape) LandscapeQuickPanel(state, phrases, categories, model, rememberLandscapePanel(state, model, 800f),
                    Modifier.height(320.dp))
                else HomePanels(state, phrases, categories, model, rememberHomeSheet(state, model, 800f))
            }
        }
        fun key(label: String) = compose.onNodeWithContentDescription(label)
        fun turn() {
            key("上一页").assertIsNotEnabled()
            key("下一页").assertIsEnabled().performClick()
            key("上一页").assertIsEnabled().performClick()
            key("上一页").assertIsNotEnabled()
        }
        compose.onNodeWithTag("quick-page-keys").assertDoesNotExist()
        compose.runOnIdle { model.quickPageKeys.choose(true) }
        compose.onNodeWithTag("quick-page-keys").assertIsDisplayed()
        compose.onNodeWithTag("quick-group-keys").assertIsDisplayed()
        turn()
        key("上一组").assertIsNotEnabled()
        key("下一组").performClick()
        compose.runOnIdle { assertEquals("组二", model.state.value.selectedCategory) }
        key("下一组").assertIsNotEnabled()
        key("下一页").assertIsNotEnabled()
        key("上一组").performClick()
        compose.runOnIdle { singleRow = true }
        compose.onNodeWithTag("phrases-horizontal").assertIsDisplayed()
        turn()
        compose.runOnIdle { singleRow = false; landscape = true }
        compose.onNodeWithTag("quick-page-keys").assertHeightIsEqualTo(72.dp)
        turn()
        compose.runOnIdle { expanded = false }
        compose.onNodeWithTag("quick-group-keys").assertDoesNotExist()
        compose.onNodeWithTag("quick-page-keys").assertDoesNotExist()
    }

    @Test fun pageDistanceCountsWholeTilesAndNeverSkipsAnOversizedTile() {
        assertEquals(184, quickPageDistance(180, 88, 4))
        assertEquals(184, quickPageDistance(220, 88, 4))
        assertEquals(336, quickPageDistance(370, 164, 4))
        assertEquals(78, quickPageDistance(78, 88, 4))
        assertEquals(0, quickPageDistance(0, 88, 4))
    }
}
