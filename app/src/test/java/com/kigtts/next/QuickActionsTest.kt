package com.kigtts.next

import android.app.Application
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Looper
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.input.TextFieldValue
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.quickactions.*
import com.kigtts.next.state.AppViewModel
import com.kigtts.next.state.AppState
import com.kigtts.next.state.Destination
import com.kigtts.next.state.SidePage
import com.kigtts.next.ui.onboarding.FirstRunStore
import com.kigtts.next.ui.settings.lockScreenHelpVendor
import com.kigtts.plugin.api.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.AudioDeviceInfoBuilder
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class QuickActionsTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun lockScreenNotificationDoesNotContainPersonalContentAndCanBeDisabled() {
        val prefs = QuickActionPreferences(app)
        prefs.lockScreenShortcut = true
        LockScreenShortcut.sync(app)
        val manager = app.getSystemService(NotificationManager::class.java)
        val notification = manager.activeNotifications.single().notification
        assertEquals(Notification.VISIBILITY_PUBLIC, notification.visibility)
        assertEquals(R.drawable.ic_live_shortcut_notification, notification.smallIcon.resId)
        assertNotNull(notification.getLargeIcon())
        assertEquals("KIGTTS", notification.extras.getCharSequence(Notification.EXTRA_TITLE))
        assertEquals(app.packageName, notification.contentIntent.creatorPackage)
        assertTrue(notification.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertNotNull(notification.extras.getCharSequence(Notification.EXTRA_TITLE))
        prefs.lockScreenShortcut = false
        LockScreenShortcut.sync(app)
        assertTrue(manager.activeNotifications.isEmpty())
    }

    @Test fun notificationRowHasFourDistinctActionsAndCloseDisablesTheShortcut() {
        val prefs = QuickActionPreferences(app)
        prefs.lockScreenShortcut = true
        LockScreenShortcut.sync(app)
        val buttons = lockScreenNotificationButtons(app)
        val row = lockScreenButtonRow(app, buttons).apply(app, FrameLayout(app)) as ViewGroup
        assertEquals(4, row.childCount)
        for (index in buttons.indices) {
            val child = row.getChildAt(index)
            assertTrue(child.hasOnClickListeners())
            assertEquals(buttons[index].label, child.contentDescription)
            assertEquals(buttons[index].label, child.findViewById<TextView>(R.id.lock_shortcut_label).text)
        }
        assertEquals(listOf(LockScreenTarget.HOME, LockScreenTarget.SKETCH, LockScreenTarget.CAMERA),
            buttons.take(3).map { LockScreenShortcut.shortcutTarget(shadowOf(it.intent).savedIntent) })
        assertTrue(buttons.take(3).all { shadowOf(it.intent).savedIntent.component?.className == KeyguardMainActivity::class.java.name })
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, LockScreenShortcut.notificationSettings(app).action)
        Settings.Secure.putInt(app.contentResolver, "lock_screen_show_notifications", 0)
        assertFalse(LockScreenShortcut.systemAllowsLockScreenNotifications(app))
        assertEquals(Settings.ACTION_SETTINGS, LockScreenShortcut.notificationSettings(app).action)
        LockScreenShortcutBootReceiver().onReceive(app, shadowOf(buttons.last().intent).savedIntent)
        assertFalse(prefs.lockScreenShortcut)
        assertTrue(app.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
    }

    @Test fun resolvesHelpForKnownBrandsWithoutTreatingHonorAsHuawei() {
        assertEquals("honor", lockScreenHelpVendor("HONOR", "HUAWEI"))
        assertEquals("huawei", lockScreenHelpVendor("HUAWEI", "HUAWEI"))
        assertEquals("xiaomi", lockScreenHelpVendor("Redmi", "Xiaomi"))
        assertEquals("oppo", lockScreenHelpVendor("OnePlus", "Oplus"))
        assertEquals("vivo", lockScreenHelpVendor("iQOO", "vivo"))
        assertEquals("android", lockScreenHelpVendor("Google", "Google"))
    }

    @Test fun bluetoothTitleCollapsesNewlinesAndKeepsUnicodeCharactersIntact() {
        assertEquals("字幕 한글 日本語", bluetoothSubtitleTitle(" \n字幕\t한글\u3000日本語 "))
        assertEquals("🚀".repeat(63) + "…", bluetoothSubtitleTitle("🚀".repeat(70)))
        assertEquals("", bluetoothSubtitleTitle("\n\t  "))
    }

    @Test fun bluetoothTracksVisibleSubtitleWhileEditingOrPlayingAnAttachedSound() {
        val editor = AppState(editing = true, editorValue = TextFieldValue("正在输入"))
        assertEquals("正在输入", editor.bluetoothSubtitleText())
        assertEquals("正在输入", editor.copy(audioId = "audio").bluetoothSubtitleText())
        assertEquals("", editor.copy(mediaId = "page").bluetoothSubtitleText())
    }

    @Test fun bluetoothPublishesDuringContinuousEditsAndClearsImmediately() {
        val speaker = AudioDeviceInfoBuilder.newBuilder().setType(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).build()
        shadowOf(app.getSystemService(AudioManager::class.java)).setOutputDevices(listOf(speaker))
        val output = BluetoothSubtitleOutput(app)
        val looper = shadowOf(Looper.getMainLooper())
        val session: () -> MediaSession? = { ReflectionHelpers.getField(output, "session") }
        try {
            output.setEnabled(true)
            looper.idle()
            output.update("第一段")
            looper.idleFor(75L, TimeUnit.MILLISECONDS)
            output.update("正在输入")
            looper.idleFor(46L, TimeUnit.MILLISECONDS)
            assertNotNull(session())
            assertEquals("正在输入", ReflectionHelpers.getField<String>(output, "published"))
            output.update("")
            assertNull(session())
            assertTrue(app.getSystemService(NotificationManager::class.java).activeNotifications.isEmpty())
        } finally {
            output.setEnabled(false)
        }
    }

    // The Robolectric system service does not relay session updates to MediaController.
    // Observe the values sent to the framework at the publishing boundary.
    @Implements(MediaSession::class)
    class RecordingSession {
        var state: PlaybackState? = null
        var track: MediaMetadata? = null
        var items: List<MediaSession.QueueItem>? = null
        @Implementation fun setPlaybackState(value: PlaybackState?) { state = value }
        @Implementation fun setMetadata(value: MediaMetadata?) { track = value }
        @Implementation fun setQueue(value: List<MediaSession.QueueItem>?) { items = value }
    }

    @Test @Config(shadows = [RecordingSession::class], sdk = [33, 35])
    fun mediaOnlyDisplaysReceiveChangingTitlesWithNoBluetoothAudioOutput() {
        shadowOf(app.getSystemService(AudioManager::class.java)).setOutputDevices(emptyList())
        val output = BluetoothSubtitleOutput(app)
        val notifications = app.getSystemService(NotificationManager::class.java)
        val looper = shadowOf(Looper.getMainLooper())
        fun posted() = notifications.activeNotifications.single().notification
        try {
            output.update("第一句")
            assertTrue(notifications.activeNotifications.isEmpty())
            output.setEnabled(true)
            val session = ReflectionHelpers.getField<MediaSession>(output, "session")
            val firstId = notifications.activeNotifications.single().id
            assertEquals(Notification.CATEGORY_TRANSPORT, posted().category)
            assertEquals(Notification.VISIBILITY_PRIVATE, posted().visibility)
            assertEquals("第一句", posted().extras.getCharSequence(Notification.EXTRA_TITLE))
            assertEquals(session.sessionToken, posted().extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java))
            assertTrue(session.isActive)
            val recorded = Shadow.extract<RecordingSession>(session)
            val first = requireNotNull(recorded.state)
            val firstMediaId = requireNotNull(recorded.track?.description?.mediaId)
            assertEquals(PlaybackState.STATE_PLAYING, first.state)
            assertEquals(1f, first.playbackSpeed, 0f)
            output.update("第二句")
            looper.idleFor(300L, TimeUnit.MILLISECONDS)
            assertEquals(firstId, notifications.activeNotifications.single().id)
            assertEquals("第二句", posted().extras.getCharSequence(Notification.EXTRA_TITLE))
            val current = requireNotNull(recorded.state)
            assertEquals(PlaybackState.STATE_PLAYING, current.state)
            assertNotEquals(first.activeQueueItemId, current.activeQueueItemId)
            assertEquals(current.activeQueueItemId, recorded.items!!.single().queueId)
            assertNotEquals(firstMediaId, recorded.track?.description?.mediaId)
            assertEquals("第二句", recorded.track?.description?.title)
            output.update("不应发送")
            output.setEnabled(false)
            looper.idleFor(300L, TimeUnit.MILLISECONDS)
            assertTrue(notifications.activeNotifications.isEmpty())
            assertEquals(PlaybackState.STATE_STOPPED, recorded.state?.state)
            assertNull(recorded.track)
            assertNull(recorded.items)
            assertNull(ReflectionHelpers.getField<MediaSession?>(output, "session"))
        } finally { output.setEnabled(false) }
    }

    @Test fun lockScreenRouteWaitsUntilTheDeviceIsUnlocked() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val model = AppViewModel(app, listOf(FolderPlugin()))
            val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
            keyguard.setIsDeviceSecure(true)
            keyguard.setIsDeviceLocked(true)
            LockScreenShortcut.deliver(app, LockScreenShortcut.mainIntent(app, LockScreenTarget.ALBUM), model)
            assertEquals(Destination.Home, model.state.value.destination)
            keyguard.setIsDeviceLocked(false)
            LockScreenShortcut.deliver(app, LockScreenShortcut.mainIntent(app, LockScreenTarget.ALBUM), model)
            assertEquals(Destination.Cards, model.state.value.destination)
            LockScreenShortcut.deliver(app, LockScreenShortcut.mainIntent(app, LockScreenTarget.SETTINGS), model)
            assertEquals(Destination.Settings, model.state.value.destination)
            LockScreenShortcut.deliver(app, LockScreenShortcut.mainIntent(app, LockScreenTarget.SKETCH), model)
            assertEquals(SidePage.SKETCH, model.state.value.sidePage)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test fun lockScreenWithoutAPasswordDoesNotWaitForAuthentication() {
        assertFalse(requiresKeyguardAuthentication(secure = false, locked = true))
        assertFalse(requiresKeyguardAuthentication(secure = true, locked = false))
        assertTrue(requiresKeyguardAuthentication(secure = true, locked = true))
    }

    @Test fun notificationForwardsToTheRequestedMainPageWithoutWaitingForAnInsecureLockScreen() {
        FirstRunStore(app, existingInstall = true)
        QuickActionPreferences(app).lockScreenShortcut = true
        val keyguard = shadowOf(app.getSystemService(KeyguardManager::class.java))
        keyguard.setKeyguardLocked(true)
        keyguard.setIsDeviceSecure(false)
        keyguard.setIsDeviceLocked(true)
        val intent = shadowOf(LockScreenShortcut.shortcutIntent(app, LockScreenTarget.CAMERA)).savedIntent
        val controller = Robolectric.buildActivity(KeyguardMainActivity::class.java, intent).setup()
        try {
            val forward = shadowOf(controller.get()).nextStartedActivity
            assertEquals(MainActivity::class.java.name, forward.component?.className)
            assertEquals(LockScreenTarget.CAMERA, LockScreenShortcut.shortcutTarget(forward))
        } finally {
            controller.pause().stop().destroy()
        }
    }

    @Test fun lockScreenCameraAlbumOnlyReceivesPhotosFromTheCurrentSession() {
        val album = KeyguardCameraAlbum()
        val earlier = album.capture()
        album.begin()
        val current = album.capture()
        val allowed = Uri.parse("content://media/external/images/media/2")
        earlier(Uri.parse("content://media/external/images/media/1"))
        current(allowed)
        current(allowed)
        assertEquals(listOf(allowed), album.items)
        album.begin()
        assertTrue(album.items.isEmpty())
    }

    @Test fun gestureTemplatesMatchStrokesAndRejectSwipes() {
        for (gesture in SubtitleGesture.entries) {
            val points = gesture.vertices.zipWithNext().flatMap { (start, end) ->
                (0..7).map { step -> (start + (end - start) * (step / 7f)) * 180f + Offset(13f, 20f) }
            }
            assertEquals(gesture, matchSubtitleGesture(points, 22f))
        }
        assertNull(matchSubtitleGesture(List(20) { Offset(5f * it, 22f) }, 22f))
        assertNull(matchSubtitleGesture(List(20) { Offset(5f * it, 5f * it) }, 22f))
    }

    @Test fun folderActionsRefreshTheCurrentPluginPageWithoutPushingItOntoTheStack() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val plugin = FolderPlugin()
            val model = AppViewModel(app, listOf(plugin))
            val destination = Destination.PluginPage(plugin.descriptor.id, "files")
            model.navigate(destination)
            val history = model.state.value.navigationStack
            var revision = model.state.value.pluginRevision
            model.invoke(plugin.descriptor.id, "create", mapOf("value" to "docs"))
            assertTrue(model.state.value.pluginRevision > revision)
            assertEquals(listOf("docs"), (model.pluginPage(plugin.descriptor.id, "files")?.blocks?.single() as PageBlock.Files).items.map { it.path })
            revision = model.state.value.pluginRevision
            model.invoke(plugin.descriptor.id, "open", mapOf("path" to "docs"))
            assertTrue(model.state.value.pluginRevision > revision)
            assertEquals("docs", (model.pluginPage(plugin.descriptor.id, "files")?.blocks?.single() as PageBlock.Files).directory)
            assertEquals(destination, model.state.value.destination)
            assertEquals(history, model.state.value.navigationStack)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class FolderPlugin : KigPlugin {
        override val descriptor = PluginDescriptor("test.folder", "Files", "Editor snapshot fixture")
        private var directory = ""
        private val folders = mutableListOf<PluginFileItem>()

        override suspend fun execute(actionId: String, context: PluginContext): PluginOutcome {
            when (actionId) {
                "create" -> requireNotNull(context.inputs["value"]).let { folders += PluginFileItem(it, it, true) }
                "open" -> directory = requireNotNull(context.inputs["path"])
            }
            return PluginOutcome.OpenPage("files")
        }

        override fun page(pageId: String, context: PluginContext) = PluginPage(pageId, "Files",
            listOf(PageBlock.Files("Files", if (directory.isEmpty()) folders.toList() else emptyList(), directory, "open", "operate")))
    }
}
