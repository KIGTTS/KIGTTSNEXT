package com.kigtts.next.desktop

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kigtts.next.identity.*
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.manager.HostPluginRuntime
import com.kigtts.next.media.MediaBitmapDecoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object ProfileCardWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val revision = DesktopUpdates.revision.value
        val data = withContext(Dispatchers.IO) { ProfileWidgetData.load(context) }
        provideContent {
            ProfileWidgetContent(desktopWidgetData(data, revision) { ProfileWidgetData.load(context) })
        }
    }
}

internal fun desktopProfileQr(card: IdentityCard): ProfileTile? =
    card.tiles.firstOrNull { it.kind == ProfileTileKind.QR && validQrText(it.text) }
        ?: card.contacts.firstOrNull { validQrText(contactPayload(it)) }?.let {
            ProfileTile(kind = ProfileTileKind.QR, title = it.label, text = contactPayload(it))
        }

private fun validQrText(text: String) = text.isNotBlank() && text.toByteArray(Charsets.UTF_8).size <= PROFILE_QR_MAX_BYTES

private data class ProfileWidgetData(
    val appearance: DesktopAppearance,
    val card: IdentityCard?,
    val cover: Bitmap?,
    val avatar: Bitmap?,
    val ink: Color,
    val createLabel: String,
    val defaultName: String,
) {
    companion object {
        suspend fun load(context: Context): ProfileWidgetData {
            val appearance = DesktopAppearance.load(context)
            val identity = IdentityRepository.storedCard(context)
            var cover: Bitmap? = null
            var avatar: Bitmap? = null
            var ink = appearance.colors.onPrimaryContainer
            if (identity != null) {
                try {
                    val stickers = HostPluginRuntime.get(context.applicationContext as Application).stickers
                    val design = stickers.identityDesigns.get(identity.designId)
                    if (design != null) {
                        val background = stickers.identityBackgrounds.load(design, identity, 320)
                        cover = renderIdentityCover(identity, stickers, background, 320)
                        ink = Color(identityInk(background))
                    }
                    avatar = identity.avatar?.let(stickers::imageFile)?.let { MediaBitmapDecoder.decode(it, PROFILE_WIDGET_AVATAR_PIXELS) }
                        ?.let { source ->
                            try { desktopAvatar(source, identity.avatarFrame) }
                            finally { source.recycle() }
                        }
                } catch (cancelled: kotlin.coroutines.cancellation.CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    android.util.Log.w("KigttsDesktop", "Could not render the profile widget artwork", failure)
                }
            }
            return ProfileWidgetData(appearance, identity, cover, avatar, ink,
                context.uiCopy("profile.create"), context.uiCopy("profile.my_card"))
        }
    }
}

@Composable
private fun ProfileWidgetContent(data: ProfileWidgetData) {
    val context = LocalContext.current
    val colors = data.appearance.colors
    val open = actionStartActivity(DesktopEntry.PROFILE.intent(context))
    val card = data.card
    val level = data.appearance.corner
    val radius = desktopContainerRadius(level)
    val fill = if (card == null) colors.surfaceContainer else colors.primaryContainer
    val surface = GlanceModifier.fillMaxSize().appWidgetBackground().desktopSurface(desktopContainerShape(level), fill)
        .clickable(open)
    val nativeClip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val root = if (nativeClip) surface.cornerRadius(radius.dp) else surface
    if (card == null) {
        Column(root, verticalAlignment = Alignment.Vertical.CenterVertically,
            horizontalAlignment = Alignment.Horizontal.CenterHorizontally) {
            DesktopGlyph(DesktopEntry.PROFILE.icon, colors.primary, 40)
            Spacer(GlanceModifier.height(10.dp))
            Text(data.createLabel, style = TextStyle(color = ColorProvider(colors.onSurface), fontSize = 15.sp), maxLines = 2)
        }
    } else {
        val ink = if (data.cover == null) colors.onPrimaryContainer else data.ink
        Box(root) {
            data.cover?.let { cover ->
                val size = LocalSize.current
                val density = context.resources.displayMetrics.density
                // Android 10–11 cannot clip RemoteViews content to its outline.
                val picture = if (nativeClip) cover else remember(cover, size, density, radius) {
                    profileCoverForLegacyLauncher(cover, size, density, radius)
                }
                Image(ImageProvider(picture), null, GlanceModifier.fillMaxSize(), ContentScale.Crop)
            }
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomStart) {
                ProfileWidgetIdentity(data, card, ink)
            }
            ProfileWidgetActions(card)
        }
    }
}

@Composable
private fun ProfileWidgetIdentity(data: ProfileWidgetData, card: IdentityCard, ink: Color) {
    val compact = LocalSize.current.height < 140.dp
    val spacing = if (compact) 8.dp else 12.dp
    val avatarSize = if (compact) 48 else 60
    Row(GlanceModifier.fillMaxWidth().padding(spacing), verticalAlignment = Alignment.Vertical.CenterVertically) {
        if (data.avatar != null) Image(ImageProvider(data.avatar), null, GlanceModifier.size(avatarSize.dp))
        else DesktopGlyph(DesktopEntry.PROFILE.icon, ink, avatarSize)
        Spacer(GlanceModifier.width(spacing))
        Column(GlanceModifier.defaultWeight()) {
            Text(card.nickname.ifBlank { data.defaultName },
                style = TextStyle(color = ColorProvider(ink), fontSize = if (compact) 20.sp else 24.sp,
                    fontWeight = FontWeight.Bold), maxLines = 1)
            if (card.bio.isNotBlank()) Text(card.bio,
                style = TextStyle(color = ColorProvider(ink.copy(alpha = .86f)), fontSize = if (compact) 14.sp else 16.sp),
                maxLines = if (compact) 1 else 2)
        }
    }
}
