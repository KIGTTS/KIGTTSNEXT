package com.kigtts.next

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.kigtts.next.media.AlbumMedia
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.ui.album.AlbumPreview
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AlbumPreviewUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun externalPreviewKeepsItsRequestedPhotoWhileAlbumFirstLoads() {
        val requested = AlbumMedia(Uri.parse("content://media/external/images/media/1"), "指定相片", "image/png", 1L, 20, 20)
        val other = requested.copy(uri = Uri.parse("content://media/external/images/media/2"), name = "另一张照片")
        val photos = mutableStateOf<List<AlbumMedia>>(emptyList())
        var openedForEdit: Uri? = null
        compose.setContent { KigttsTheme(ThemeSettings()) {
            AlbumPreview(photos.value, requested.uri, {}, { openedForEdit = it }, {}, {})
        } }
        compose.onNodeWithText("1 / 1").assertExists()
        compose.runOnIdle { photos.value = listOf(other, requested) }
        compose.onNodeWithText("1 / 2").assertExists()
        compose.onNodeWithContentDescription("编辑图片").performClick()
        compose.runOnIdle { assertEquals(requested.uri, openedForEdit) }
    }
}
