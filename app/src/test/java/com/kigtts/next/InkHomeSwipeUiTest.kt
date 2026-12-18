package com.kigtts.next

import android.app.Application
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import com.kigtts.next.state.*
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.theme.ThemeMode
import com.kigtts.next.ui.KigttsApp
import com.kigtts.next.ui.navigation.*
import com.kigtts.next.ui.sketch.SketchState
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
class InkHomeSwipeUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val home get() = compose.onNodeWithTag("home-content")
    private val pill get() = compose.onNodeWithTag("ink-home-swipe")

    private fun show(dark: Boolean = false, exclude: Boolean = false, systemCamera: Boolean = false): AppViewModel {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("polaroid_camera", 0).edit().putBoolean("use-system-camera", systemCamera).commit()
        val model = testAppModel(app)
        // Keep the home scene mounted so the test can inspect the actual navigation request
        // without starting a camera or asking the test activity for permissions.
        val state = AppState().let { it.copy(theme = it.theme.copy(inkScreen = true,
            mode = if (dark) ThemeMode.DARK else ThemeMode.LIGHT)) }
        compose.setContent {
            KigttsTheme(state.theme) {
                PageNavigationHost(rememberPageNavigation(state), state, model, remember { SketchState() },
                    0, {}, {}, IdleReturnProgress, false) {
                    Box(Modifier.fillMaxSize().testTag("home-content").excludeHomeSideSwipes(exclude))
                }
            }
        }
        return model
    }

    private fun drag(dp: Int) = home.performTouchInput {
        down(center)
        moveBy(Offset(dp.dp.toPx(), 0f), 100)
    }

    private fun assertPaper(expected: Color) {
        val file = "build/previews/ink-swipe-${expected.toArgb()}.png"
        pill.captureRoboImage(file)
        val pixels = requireNotNull(BitmapFactory.decodeFile(file))
        try {
            val inset = with(compose.density) { 7.dp.roundToPx() }
            assertEquals(expected.toArgb(), pixels.getPixel(pixels.width - inset, pixels.height / 2))
        } finally { pixels.recycle() }
    }

    @Test fun sketchStaysFixedAndOnlyOpensAfterInversionAndRelease() {
        val model = show()
        val original = home.getUnclippedBoundsInRoot()
        drag(40)
        compose.onNodeWithText("画板").assertIsDisplayed()
        val initial = pill.getUnclippedBoundsInRoot()
        assertTrue(initial.left < 20.dp)
        assertPaper(Color.White)
        home.performTouchInput { moveBy(Offset(70.dp.toPx(), 0f), 100) }
        assertEquals(initial, pill.getUnclippedBoundsInRoot())
        assertEquals(original, home.getUnclippedBoundsInRoot())
        assertPaper(Color.Black)
        assertNull(model.state.value.sidePage)
        home.performTouchInput { up() }
        pill.assertDoesNotExist()
        assertEquals(SidePage.SKETCH, model.state.value.sidePage)
    }

    @Test @Config(qualifiers = "zh-rCN-w852dp-h393dp-land-xxhdpi")
    fun darkLandscapeCameraUsesRightEdgeAndHonorsSystemCameraSetting() {
        val model = show(dark = true, systemCamera = true)
        val original = home.getUnclippedBoundsInRoot()
        drag(-40)
        compose.onNodeWithText("相机").assertIsDisplayed()
        val initial = pill.getUnclippedBoundsInRoot()
        assertTrue(original.right - initial.right < 20.dp)
        assertPaper(Color.Black)
        home.performTouchInput { moveBy(Offset(-70.dp.toPx(), 0f), 100) }
        assertEquals(initial, pill.getUnclippedBoundsInRoot())
        assertEquals(original, home.getUnclippedBoundsInRoot())
        assertPaper(Color.White)
        assertEquals(Destination.Home, model.state.value.destination)
        home.performTouchInput { up() }
        pill.assertDoesNotExist()
        assertTrue((model.state.value.destination as Destination.CardCamera).fullSystemCamera)
    }

    @Test fun reversalRetractCancellationAndSecondFingerDoNotNavigate() {
        val model = show()
        drag(100)
        home.performTouchInput { moveBy(Offset(-140.dp.toPx(), 0f), 50) }
        compose.onNodeWithText("相机").assertIsDisplayed()
        assertPaper(Color.White)
        home.performTouchInput { up() }
        pill.assertDoesNotExist()
        drag(-100)
        home.performTouchInput { moveBy(Offset(60.dp.toPx(), 0f), 80) }
        assertPaper(Color.White)
        home.performTouchInput { up() }
        drag(100)
        home.performTouchInput { cancel() }
        pill.assertDoesNotExist()
        drag(-100)
        home.performTouchInput { down(1, center); up(1); up() }
        pill.assertDoesNotExist()
        assertEquals(Destination.Home, model.state.value.destination)
        assertNull(model.state.value.sidePage)
    }

    @Test fun excludedContentKeepsBothDirections() {
        val model = show(exclude = true)
        for (distance in listOf(100, -100)) {
            drag(distance)
            pill.assertDoesNotExist()
            home.performTouchInput { up() }
        }
        assertEquals(Destination.Home, model.state.value.destination)
        assertNull(model.state.value.sidePage)
    }

    @Test fun realHomeSubtitleAreaShowsBothPillsWithoutMovingThePage() {
        val model = testAppModel(ApplicationProvider.getApplicationContext<Application>())
        compose.setContent { KigttsApp(model) }
        compose.runOnIdle { model.theme(model.state.value.theme.copy(inkScreen = true, mode = ThemeMode.LIGHT)) }
        val layer = compose.onNodeWithTag("page-layer/0/home")
        val bounds = layer.getUnclippedBoundsInRoot()
        for ((dx, label) in listOf(1 to "画板", -1 to "相机")) {
            layer.performTouchInput { down(center); moveBy(Offset(dx * 42.dp.toPx(), 0f), 120) }
            compose.onNodeWithText(label).assertIsDisplayed()
            compose.onRoot().captureRoboImage("build/previews/ink-home-$dx-outline.png")
            layer.performTouchInput { moveBy(Offset(dx * 60.dp.toPx(), 0f), 120) }
            compose.onRoot().captureRoboImage("build/previews/ink-home-$dx-ready.png")
            assertEquals(bounds, layer.getUnclippedBoundsInRoot())
            assertEquals(Destination.Home, model.state.value.destination)
            assertNull(model.state.value.sidePage)
            layer.performTouchInput { cancel() }
            pill.assertDoesNotExist()
        }
    }
}
