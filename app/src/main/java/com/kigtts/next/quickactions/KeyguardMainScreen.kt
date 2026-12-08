package com.kigtts.next.quickactions

import com.kigtts.next.ui.components.TonalActionButton

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kigtts.next.i18n.LocalUiLocale
import com.kigtts.next.i18n.uiText
import com.kigtts.next.media.AlbumMedia
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.ui.album.AlbumImage
import com.kigtts.next.ui.cards.camera.CardCameraScreen
import com.kigtts.next.ui.components.feedbackClick
import com.kigtts.next.ui.components.MaterialSymbols
import com.kigtts.next.ui.home.KeyguardSubtitleCard
import com.kigtts.next.ui.navigation.MainHeaderFrame
import com.kigtts.next.ui.navigation.SafeModeBrand
import com.kigtts.next.ui.sketch.SketchCanvas
import com.kigtts.next.ui.sketch.SketchToolbar

@Composable
internal fun KeyguardMainScreen(session: KeyguardMainSession, theme: ThemeSettings, locale: String,
    reading: Boolean, read: () -> Unit, unlock: () -> Unit, close: () -> Unit, message: (String) -> Unit) {
    var gallery by remember(session.visit) { mutableStateOf(false) }
    val backToHome = { session.target = LockScreenTarget.HOME }
    BackHandler(session.target != LockScreenTarget.HOME) {
        if (gallery) gallery = false else backToHome()
    }
    CompositionLocalProvider(LocalUiLocale provides locale) {
        KigttsTheme(theme) {
            Surface(Modifier.fillMaxSize()) {
                when (session.target) {
                    LockScreenTarget.CAMERA -> if (gallery) {
                        KeyguardPhotoGallery(session.album.items, { gallery = false }, unlock)
                    } else {
                        val saving by session.cameraSaves.count.collectAsStateWithLifecycle()
                        CardCameraScreen(session.visit, onCapture = session::capture, onCancel = backToHome,
                            message = message, onGallery = { gallery = true }, galleryPreview = session.album.items.firstOrNull(),
                            gallerySaving = saving > 0, unlock = unlock)
                    }
                    LockScreenTarget.SKETCH -> {
                        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                            KeyguardHeader(uiText("quick_actions.lock_sketch"), backToHome, unlock)
                            val background = MaterialTheme.colorScheme.surfaceContainerLowest
                            Box(Modifier.weight(1f).fillMaxWidth().background(background)) {
                                SketchCanvas(session.drawing, enabled = true, initialize = true,
                                    background = background.toArgb().toLong() and 0xFFFFFFFFL)
                                SketchToolbar(session.drawing, save = null, clear = session.drawing::clear,
                                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                            }
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                            KeyguardHeader(null, close, unlock)
                            KeyguardSubtitleCard(session.text, { session.text = it }, theme, reading, read,
                                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp))
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TonalActionButton(feedbackClick { session.target = LockScreenTarget.SKETCH }, Modifier.weight(1f)) {
                                    Icon(MaterialSymbols.vector("draw") ?: Icons.Default.Edit, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(uiText("quick_actions.lock_sketch"))
                                }
                                TonalActionButton(feedbackClick { session.target = LockScreenTarget.CAMERA }, Modifier.weight(1f)) {
                                    Icon(Icons.Default.PhotoCamera, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(uiText("nav.camera"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyguardPhotoGallery(photos: List<Uri>, back: () -> Unit, unlock: () -> Unit) {
    var selected by remember { mutableStateOf<Uri?>(null) }
    val title = uiText("quick_actions.lock_session_photos")
    BackHandler(selected != null) { selected = null }
    Column(Modifier.fillMaxSize().safeDrawingPadding().testTag("keyguard-camera-photos")) {
        KeyguardHeader(title, { if (selected != null) selected = null else back() }, unlock)
        val preview = selected?.takeIf { it in photos }
        when {
            preview != null -> AlbumImage(preview.asAlbumPhoto(title), Modifier.fillMaxSize(), full = true)
            photos.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(uiText("quick_actions.lock_session_empty"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyVerticalGrid(GridCells.Adaptive(120.dp), contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(photos, key = { it.toString() }) { uri ->
                    AlbumImage(uri.asAlbumPhoto(title), Modifier.fillMaxWidth().aspectRatio(1f)
                        .clip(MaterialTheme.shapes.small).clickable(onClick = feedbackClick { selected = uri }))
                }
            }
        }
    }
}

private fun Uri.asAlbumPhoto(label: String) = AlbumMedia(this, label, "image/jpeg", 0, 0, 0, own = true)

@Composable
private fun KeyguardHeader(title: String?, back: () -> Unit, unlock: () -> Unit) {
    MainHeaderFrame(center = {
        if (title == null) SafeModeBrand(false) else Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }, start = {
        IconButton(feedbackClick(back)) { Icon(Icons.AutoMirrored.Filled.ArrowBack, uiText("action.back")) }
    }, end = {
        IconButton(feedbackClick(unlock), Modifier.testTag("keyguard-unlock")) {
            Icon(Icons.Default.LockOpen, uiText("quick_actions.lock_unlock"))
        }
    })
}
