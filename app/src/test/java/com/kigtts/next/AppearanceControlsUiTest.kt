package com.kigtts.next

import android.graphics.Bitmap
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import com.github.takahirom.roborazzi.captureRoboImage
import com.kigtts.next.theme.*
import com.kigtts.next.ui.settings.*
import com.kigtts.next.ui.components.MotionIconButton
import com.kigtts.next.ui.components.TonalActionIconButton
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

@RunWith(RobolectricTestRunner::class) @Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE) @LooperMode(LooperMode.Mode.PAUSED)
class AppearanceControlsUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Test fun inkOutlinesRespectTheButtonShapeAndLeavePlainToolbarIconsBare() {
        compose.setContent {
            KigttsTheme(ThemeSettings(inkScreen = true, mode = ThemeMode.LIGHT)) {
                Row(Modifier.background(ComposeColor.White)) {
                    TonalActionIconButton({}, Modifier.size(48.dp).testTag("round"), shape = CircleShape) {}
                    TonalActionIconButton({}, Modifier.size(48.dp).testTag("joined"),
                        shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp, topEnd = 4.dp, bottomEnd = 4.dp)) {}
                    MotionIconButton({}, Modifier.size(48.dp).testTag("plain")) {}
                }
            }
        }
        fun hasStroke(tag: String, from: Float, until: Float): Boolean {
            val path = "build/previews/ink-control-$tag.png"
            compose.onNodeWithTag(tag).captureRoboImage(path)
            val image = android.graphics.BitmapFactory.decodeFile(path)
            return try {
                ((image.width * from).toInt() until (image.width * until).toInt()).any { x ->
                    (0 until image.height / 12).any { y ->
                        val pixel = image.getPixel(x, y)
                        Color.alpha(pixel) > 128 && Color.red(pixel) < 128
                    }
                }
            } finally {
                image.recycle()
            }
        }
        assertTrue(hasStroke("round", .45f, .55f))
        assertFalse(hasStroke("round", .86f, .91f))
        assertFalse(hasStroke("joined", .09f, .14f))
        assertTrue(hasStroke("joined", .86f, .91f))
        assertFalse(hasStroke("plain", 0f, 1f))
    }

    @Test fun inkModeCanBeToggledAndLeavesPicturesInColor() {
        var settings by mutableStateOf(ThemeSettings(mode = ThemeMode.LIGHT, seed = 0xffff4488))
        val source = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLUE) }
        compose.setContent {
            KigttsTheme(settings) {
                Column {
                    com.kigtts.next.ui.settings.AppearanceDisplaySettings(settings) { settings = it }
                    Box(Modifier.size(64.dp).background(MaterialTheme.colorScheme.background).testTag("ink-sample")) {
                        androidx.compose.foundation.Image(source.asImageBitmap(), null, Modifier.size(32.dp))
                    }
                }
            }
        }
        compose.onNodeWithContentDescription("墨水屏模式").assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("对比度").assertDoesNotExist()
        val png = "build/previews/ink-picture-and-background.png"
        compose.onNodeWithTag("ink-sample").captureRoboImage(png)
        val bitmap = android.graphics.BitmapFactory.decodeFile(png)
        assertEquals(Color.BLUE, bitmap.getPixel(8, 8))
        assertEquals(Color.WHITE, bitmap.getPixel(bitmap.width - 4, bitmap.height - 4))
        compose.onNodeWithContentDescription("墨水屏模式").performClick().assertIsOff()
        compose.onNodeWithText("对比度").assertExists()
        assertEquals(0xffff4488, settings.seed)
    }
    @Test fun outerSettingsCardDrawsIntermediateCornersWhenTheRadiusDecreases() {
        var settings by mutableStateOf(ThemeSettings(cornerLevel = CornerLevel.LARGE))
        compose.setContent {
            KigttsTheme(settings) {
                Box(Modifier.size(120.dp).background(ComposeColor.Black).testTag("corner-sample")) {
                    AppearanceCardSurface(Modifier.fillMaxSize(), color = ComposeColor.Red) {}
                }
            }
        }
        fun filledCorner(stage: String): Int {
            val path = "build/previews/outer-card-corner-$stage.png"
            compose.onNodeWithTag("corner-sample").captureRoboImage(path)
            val bitmap = android.graphics.BitmapFactory.decodeFile(path)
            val extent = minOf(bitmap.width, bitmap.height) / 4
            return (0 until extent).sumOf { y -> (0 until extent).count { x -> Color.red(bitmap.getPixel(x, y)) > 127 } }
        }
        val large = filledCorner("large")
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { settings = settings.copy(cornerLevel = CornerLevel.SMALL) }
        val intermediate = List(4) {
            compose.mainClock.advanceTimeBy(48)
            filledCorner("intermediate")
        }
        compose.mainClock.advanceTimeBy(400)
        val small = filledCorner("small")
        assertTrue("Expected animated corner coverage: $large, $intermediate, $small", intermediate.any { it in (large + 1) until small })
        compose.mainClock.autoAdvance = true
    }

    @Test fun customColorRowFadesAndResizesBeforeLeavingTheGroup() {
        var settings by mutableStateOf(ThemeSettings(background = "a".repeat(64) + ".jpg", backgroundSeed = 0xff00696e))
        compose.setContent { KigttsTheme(settings) { Surface { ThemeColorSettings(settings) { settings = it } } } }
        val full = compose.onNodeWithTag("custom-theme-color").getUnclippedBoundsInRoot().let { it.bottom - it.top }
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("取色：背景图").performClick()
        compose.waitForIdle(); compose.mainClock.advanceTimeByFrame(); compose.mainClock.advanceTimeBy(90); compose.waitForIdle()
        compose.onNodeWithTag("custom-theme-color").assertIsDisplayed()
        val partial = compose.onNodeWithTag("custom-theme-color").getBoundsInRoot().let { it.bottom - it.top }
        assertTrue("退出时收缩，不能直接移除条目", partial > androidx.compose.ui.unit.Dp(0f) && partial < full)
        compose.mainClock.advanceTimeBy(250); compose.waitForIdle()
        compose.onNodeWithTag("custom-theme-color").assertDoesNotExist()
        compose.onNodeWithContentDescription("取色：自定义").performClick()
        compose.waitForIdle(); compose.mainClock.advanceTimeByFrame(); compose.mainClock.advanceTimeBy(90); compose.waitForIdle()
        compose.onNodeWithTag("custom-theme-color").assertIsDisplayed()
        assertTrue(compose.onNodeWithTag("custom-theme-color").getBoundsInRoot().let { it.bottom - it.top } < full)
        compose.mainClock.autoAdvance = true
    }
    @Test fun themeSourcesAreExclusiveAndBackgroundChoiceKeepsCustomSeed() {
        var state = ThemeSettings(background = "a".repeat(64) + ".jpg", backgroundSeed = 0xff4a8c42)
        compose.setContent { var settings by remember { mutableStateOf(state) }
            KigttsTheme(settings) { Surface { ThemeColorSettings(settings) { settings = it; state = it } } }
        }
        compose.onNodeWithContentDescription("取色：背景图").performClick()
        compose.waitForIdle(); assertEquals(ThemeColorSource.BACKGROUND, state.colorSource)
        compose.onNodeWithText("主题色", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithContentDescription("取色：自定义").performClick()
        compose.waitForIdle(); assertEquals(com.kigtts.next.theme.DEFAULT_THEME_SEED, state.seed)
        compose.onNodeWithText("主题色").assertExists()
    }
    @Test fun colorPromptCanRetainColorAndRememberDontAsk() {
        var result: Pair<Boolean, Boolean>? = null
        compose.setContent { KigttsTheme(ThemeSettings()) { BackgroundThemePrompt { change, remind -> result = change to remind } } }
        compose.onNodeWithText("下次不再提醒").performClick()
        compose.onNodeWithText("保留当前配色").performClick()
        compose.waitUntil(5000) { result != null }
        assertEquals(false to false, result)
    }
    @Test fun backgroundCropShowsSquareAndCommitsOnlyWhenConfirmed() {
        val assets = AppearanceAssets(compose.activity)
        val input = Bitmap.createBitmap(360, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GREEN) }
        val key = assets.saveBackground(input)
        var result: String? = null
        compose.setContent { KigttsTheme(ThemeSettings()) { BackgroundCropScreen(key, {}, { saved, _ -> result = saved }) } }
        compose.waitUntil(5000) { compose.onAllNodesWithTag("background-crop-square").fetchSemanticsNodes().isNotEmpty() }
        assertNull(result)
        compose.onRoot().captureRoboImage("build/previews/background-cross-crop.png")
        compose.onNodeWithTag("background-crop-save").performClick()
        compose.waitForIdle()
        compose.waitUntil(10000) { result != null || compose.onAllNodesWithText("背景未能保存，请重试").fetchSemanticsNodes().isNotEmpty() }
        assertNotNull(org.robolectric.shadows.ShadowLog.getLogs().joinToString { it.msg + it.throwable?.stackTraceToString() }, result)
        val bitmap = android.graphics.BitmapFactory.decodeFile(assets.file(result)!!.path)
        assertEquals(bitmap.width, bitmap.height)
    }
}
