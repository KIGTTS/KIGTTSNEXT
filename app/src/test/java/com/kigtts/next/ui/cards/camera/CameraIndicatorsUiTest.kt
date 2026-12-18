package com.kigtts.next.ui.cards.camera

import androidx.activity.ComponentActivity
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.takahirom.roborazzi.captureRoboImage
import com.kigtts.next.media.color.PhotoEffects
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.plugin.api.PolaroidFormat
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-rCN-w852dp-h852dp-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class CameraIndicatorsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun indicators(vertical: Boolean) {
        var strength by mutableFloatStateOf(.35f)
        var effects by mutableStateOf(PhotoEffects.NONE)
        compose.setContent {
            KigttsTheme(ThemeSettings()) {
                Box(Modifier.size(if (vertical) 650.dp else 404.dp, if (vertical) 414.dp else 620.dp)) {
                    CameraOverlayControls(PolaroidFormat.SQUARE, listOf(PolaroidFormat.SQUARE), PhotoFilter.BW,
                        true, vertical, true, {}, {}, {}, {}, strength = strength, changeStrength = { strength = it },
                        effects = effects, changeEffects = { effects = it })
                }
            }
        }
        fun count(tag: String, value: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
            .onChild().assertTextEquals(value)
        fun percent(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true)
        count("camera-look-count", "1")
        percent("camera-filter-percent/BW").assertTextEquals("35%")
        percent("camera-filter-percent/ORIGINAL").assertDoesNotExist()
        compose.onNodeWithTag("camera-effects-badge").assertDoesNotExist()
        compose.onNodeWithContentDescription("特效").performClick()
        compose.onNodeWithTag("camera-effect/VIGNETTE").performClick()
        compose.onNodeWithTag("camera-effect/GRAIN").performClick()
        count("camera-look-count", "3")
        count("camera-effects-badge", "2")
        percent("camera-effect-percent/VIGNETTE").assertTextEquals("60%")
        percent("camera-effect-percent/GRAIN").assertTextEquals("60%")
        compose.onNodeWithTag("camera-effect-strength").performSemanticsAction(SemanticsActions.SetProgress) { it(.753f) }
        percent("camera-effect-percent/GRAIN").assertTextEquals("75%")
        compose.onNodeWithTag("camera-filters").captureRoboImage("build/previews/effect-badges-$vertical.png")
        compose.onNodeWithTag("camera-effect-strength").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        count("camera-effects-badge", "1")
        percent("camera-effect-percent/GRAIN").assertDoesNotExist()
        compose.onNodeWithTag("camera-effect/NONE").performClick()
        compose.onNodeWithTag("camera-effects-badge").assertDoesNotExist()
        compose.onAllNodesWithContentDescription("滤镜").filterToOne(hasAnyAncestor(hasTestTag("camera-filters"))).performClick()
        compose.onNodeWithTag("camera-filter-strength").performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        compose.onNodeWithTag("camera-look-count").assertDoesNotExist()
        percent("camera-filter-percent/BW").assertDoesNotExist()
    }

    @Test fun portraitIndicatesActiveLooks() = indicators(false)
    @Test fun landscapeIndicatesActiveLooks() = indicators(true)

    @Test fun resettingSpotExposurePreservesGlobalEvAndZeroHidesHint() {
        val state = CameraExposureCompensation().apply {
            attach(-9..9, 1f / 3f)
            chooseBaseline(3)
            chooseFocusOffset(-2)
        }
        compose.setContent {
            KigttsTheme(ThemeSettings()) { CameraExposureHint(state, true, state::resetIndicatedExposure) }
        }
        compose.onNodeWithText("AE -0.7").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(3, state.index) }
        compose.onNodeWithText("AE +1.0").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(0, state.index) }
        compose.onNodeWithTag("camera-ae-reset").assertDoesNotExist()
    }

    @Test fun spotExposureOutlivesRingAndStaysBelowFullFrameToolbar() {
        lateinit var session: PolaroidCameraSession
        var guides by mutableStateOf(true)
        compose.setContent {
            KigttsTheme(ThemeSettings()) {
                val context = LocalContext.current
                val owner = LocalLifecycleOwner.current
                val scope = rememberCoroutineScope()
                val view = remember { PreviewView(context) }
                session = remember {
                    PolaroidCameraSession(context, owner, scope, {}).apply {
                        exposure.attach(-6..6, 1f / 3f)
                        exposure.chooseFocusOffset(-2)
                        dismissFocus()
                    }
                }
                CameraPaperPreview(view, PolaroidFormat.SQUARE, PhotoFilter.ORIGINAL, session, {},
                    Modifier.size(360.dp, 540.dp), headerOverlay = true, fullFrame = true,
                    displayReady = true, showGuides = guides, aspectRatio = 360f / 540f)
            }
        }
        val hint = compose.onNodeWithTag("camera-ae-reset").assertIsDisplayed()
        assertTrue(hint.getUnclippedBoundsInRoot().top >= CAMERA_HEADER_CLEARANCE.dp)
        compose.onNodeWithText("AE -0.7").assertIsDisplayed()
        hint.captureRoboImage("build/previews/ae-reset.png")
        compose.runOnIdle { guides = false }
        hint.assertDoesNotExist()
        compose.runOnIdle { session.close() }
        assertEquals(0, session.exposure.index)
    }
}
