package com.kigtts.next.desktop

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.util.TypedValue
import android.widget.FrameLayout
import android.widget.TextView
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.R
import com.kigtts.next.MainActivity
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.identity.ContactLink
import com.kigtts.next.identity.IdentityCard
import com.kigtts.next.identity.IdentityRepository
import com.kigtts.next.identity.ProfileTile
import com.kigtts.next.identity.ProfileTileKind
import com.kigtts.next.manager.HostPluginRuntime
import com.kigtts.next.theme.CornerLevel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DesktopWidgetSmokeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun eachShortcutUsesTheMainActivityAndItsOwnAction() {
        val routes = DesktopEntry.entries.map { it.intent(context) }
        assertTrue(routes.all { it.component?.className == MainActivity::class.java.name })
        assertEquals(DesktopEntry.entries.size, routes.map { it.action }.distinct().size)
        assertEquals(DesktopEntry.entries, routes.map(DesktopEntry::from))
    }

    @Test fun profileWidgetPrefersARealQrTileAndKeepsAnImportedContactCode() {
        val qr = ProfileTile(kind = ProfileTileKind.QR, title = "现场", text = "https://example.org/")
        val card = IdentityCard(designId = "design", contacts = listOf(ContactLink("QQ", "account", "二维码")), tiles = listOf(qr))
        assertEquals(qr, desktopProfileQr(card))
        assertEquals("二维码", desktopProfileQr(card.copy(tiles = emptyList()))?.text)
    }

    @Test fun quickWidgetProducesClickableGlanceContentInWideAndTallSizes() = runBlocking {
        withTimeout(20_000) {
            for (size in listOf(DpSize(290.dp, 54.dp), DpSize(202.dp, 154.dp))) {
                val content = QuickEntryWidget.compose(context, size = size)
                val view = content.apply(context, FrameLayout(context))
                assertNull(view.findContent("KIGTTS"))
                assertNull(view.findViewById<View>(android.R.id.background))
                for (entry in DesktopEntry.quick) {
                    val target = requireNotNull(view.findContent(context.uiCopy(entry.label))) {
                        "Missing label for ${entry.id} at $size"
                    }
                    val clickable = generateSequence(target) { it.parent as? View }.any { it.hasOnClickListeners() }
                    assertTrue("Missing action for ${entry.id} at $size", clickable)
                }
            }
        }
    }

    @Test fun personalCardWidgetShowsTheSavedProfileAndQrAndShareActions() = runBlocking {
        withTimeout(20_000) {
            val runtime = HostPluginRuntime.get(context.applicationContext as Application)
            val repo = IdentityRepository(context, runtime.cards)
            val saved = repo.create().copy(nickname = "Preview card", bio = "Widget smoke test", tiles =
                listOf(ProfileTile(kind = ProfileTileKind.QR, text = "https://example.org/")))
            repo.save(saved)
            for (size in listOf(DpSize(280.dp, 112.dp), DpSize(174.dp, 104.dp), DpSize(190.dp, 210.dp))) {
                val card = ProfileCardWidget.compose(context, size = size).apply(context, FrameLayout(context))
                val nickname = card.findContent(saved.nickname) as TextView
                val bio = card.findContent(saved.bio) as TextView
                val compact = size.height < 140.dp
                val metrics = context.resources.displayMetrics
                assertEquals(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, if (compact) 20f else 24f, metrics),
                    nickname.textSize, 0.01f)
                assertEquals(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, if (compact) 14f else 16f, metrics),
                    bio.textSize, 0.01f)
                assertNotNull(card.findContent(context.uiCopy(DesktopEntry.PROFILE_QR.label)))
                assertNotNull(card.findContent(context.uiCopy(DesktopEntry.PROFILE_SHARE.label)))
                assertNotNull(card.findViewById<View>(android.R.id.background))
            }
        }
    }

    @Test fun cardWithContactsShowsEachSocialButtonAndDedicatedShareAction() = runBlocking {
        withTimeout(20_000) {
            val runtime = HostPluginRuntime.get(context.applicationContext as Application)
            val repo = IdentityRepository(context, runtime.cards)
            repo.save(repo.create().copy(contacts = listOf(ContactLink("QQ", "123"), ContactLink("GitHub", "example"))))
            val card = ProfileCardWidget.compose(context, size = DpSize(280.dp, 180.dp))
                .apply(context, FrameLayout(context))
            for (label in listOf("QQ", "GitHub")) {
                val title = context.uiCopy("profile.contact_qr", "name" to label)
                val action = requireNotNull(card.findContent(title))
                assertTrue(generateSequence(action) { it.parent as? View }.any { it.hasOnClickListeners() })
            }
            assertNotNull(card.findContent(context.uiCopy(DesktopEntry.PROFILE_SHARE.label)))
        }
    }

    @Test fun nativeWidgetOutlineKeepsItsRadiusAcrossAspectRatios() {
        val shape = ContextCompat.getDrawable(context, desktopContainerShape(CornerLevel.LARGE)) as GradientDrawable
        val wide = Outline().also { shape.setBounds(0, 0, 320, 64); shape.getOutline(it) }
        val tall = Outline().also { shape.setBounds(0, 0, 180, 200); shape.getOutline(it) }
        assertTrue(wide.canClip())
        assertEquals(wide.radius, tall.radius, 0f)
        assertTrue(wide.radius > 0)
    }

    @Test fun widgetPickerUsesTheRequestedSizesAndIncludesBothPreviews() {
        fun checkProvider(id: Int, columns: Int, rows: Int, preview: Int) {
            context.resources.getXml(id).use { parser ->
                while (parser.next() != XmlPullParser.START_TAG) Unit
                val attrs = Xml.asAttributeSet(parser)
                val android = "http://schemas.android.com/apk/res/android"
                assertEquals(columns, attrs.getAttributeIntValue(android, "targetCellWidth", 0))
                assertEquals(rows, attrs.getAttributeIntValue(android, "targetCellHeight", 0))
                assertEquals(preview, attrs.getAttributeResourceValue(android, "previewImage", 0))
            }
            assertNotNull(ContextCompat.getDrawable(context, preview))
        }
        checkProvider(R.xml.widget_quick_entry_info, 3, 1, R.drawable.widget_quick_entry_preview)
        checkProvider(R.xml.widget_quick_card_info, 4, 2, R.drawable.widget_quick_card_preview)
    }

    @Test fun connectedButtonDrawsTheSameCornerAtDifferentSizes() {
        val shape = requireNotNull(ContextCompat.getDrawable(context, R.drawable.widget_join_left))
        fun topLeft(width: Int, height: Int): List<Int> {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            shape.setBounds(0, 0, width, height)
            shape.draw(Canvas(bitmap))
            return List(16 * 16) { index -> bitmap.getPixel(index % 16, index / 16) }
        }
        val wide = topLeft(140, 50)
        assertEquals(Color.TRANSPARENT, wide.first())
        assertEquals(wide, topLeft(70, 110))
    }

    @Test fun legacyPhotoFillsBothSizesAndMasksOnlyTheCorners() {
        val photo = Bitmap.createBitmap(300, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
        for (size in listOf(DpSize(280.dp, 155.dp), DpSize(175.dp, 220.dp))) {
            val cover = profileCoverForLegacyLauncher(photo, size, 2f, 24f)
            assertEquals(Color.TRANSPARENT, cover.getPixel(0, 0))
            assertEquals(Color.MAGENTA, cover.getPixel(0, cover.height / 2))
            assertEquals(Color.MAGENTA, cover.getPixel(cover.width / 2, cover.height - 1))
        }
    }

    @Test fun shortcutIconHasEvenCircularEdges() {
        val background = 0xFF145D61.toInt()
        val shortcut = roundShortcutIcon(context, DesktopEntry.CAPTIONS.icon, background, Color.WHITE, 108)
        assertEquals(Color.TRANSPARENT, shortcut.getPixel(8, 8))
        val sides = listOf(shortcut.getPixel(7, 54), shortcut.getPixel(100, 54),
            shortcut.getPixel(54, 7), shortcut.getPixel(54, 100))
        assertTrue(sides.all { it == background })
    }

    private fun View.findContent(label: String): View? {
        if (contentDescription?.toString() == label || this is TextView && text?.toString() == label) return this
        return (this as? ViewGroup)?.let { group ->
            (0 until group.childCount).firstNotNullOfOrNull { group.getChildAt(it).findContent(label) }
        }
    }
}
