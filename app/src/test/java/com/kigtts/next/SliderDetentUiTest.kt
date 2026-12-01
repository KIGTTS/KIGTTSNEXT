package com.kigtts.next

import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.kigtts.engines.speechservice.SPEECH_RATE_SLIDER_ACTION
import com.kigtts.next.ui.components.DetentTrack
import com.kigtts.next.ui.plugins.PluginSliderSetting
import com.kigtts.plugin.api.PluginControl
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
@OptIn(ExperimentalMaterial3Api::class)
class SliderDetentUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val images = TemporaryFolder()

    @Test fun readingRateSnapsNearOneAndRemainsContinuousElsewhere() {
        var committed = 0f
        compose.setContent { MaterialTheme {
            PluginSliderSetting(PluginControl.Slider("Speed", SPEECH_RATE_SLIDER_ACTION, 1.5f, .25f, 4f, suffix = "×"),
                continuous = false) { committed = it.toFloat() }
        } }
        val slider = compose.onNodeWithContentDescription("Speed")
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(1.04f) }
        compose.runOnIdle { assertEquals(1f, committed, 0f) }
        slider.performSemanticsAction(SemanticsActions.SetProgress) { it(1.33f) }
        compose.runOnIdle { assertEquals(1.33f, committed, .001f) }
    }

    @Test fun detentDrawsInsideTrackAndDisappearsUnderThumb() {
        var value by mutableFloatStateOf(.2f)
        compose.setContent { MaterialTheme {
            val colors = SliderDefaults.colors(activeTickColor = Color.Magenta, inactiveTickColor = Color.Magenta)
            Slider(value, { value = it }, Modifier.width(220.dp), colors = colors,
                track = { DetentTrack(it, .6f, Modifier.testTag("detent-track"), colors = colors) })
        } }
        val track = compose.onNodeWithTag("detent-track", useUnmergedTree = true)
        fun markerPixel(name: String): Int {
            val file = images.root.resolve("$name.png")
            track.captureRoboImage(file.path)
            val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path))
            return bitmap.getPixel((bitmap.width * .6f).toInt(), bitmap.height / 2).also { bitmap.recycle() }
        }
        assertEquals(Color.Magenta.toArgb(), markerPixel("away"))
        compose.runOnIdle { value = .6f }
        assertNotEquals(Color.Magenta.toArgb(), markerPixel("snapped"))
    }
}
