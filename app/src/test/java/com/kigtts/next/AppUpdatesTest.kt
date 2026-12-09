package com.kigtts.next

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.updates.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdatesTest {
    private fun mirror(version: String) = UpdateResponse(200,
        """{"schema":1,"release":{"version":"$version","notes":"魔搭更新内容"}}""")
    private val github = UpdateResponse(200, """{"tag_name":"v1.2.10","body":"GitHub release notes"}""")

    @Test fun mirrorIsFirstIncludingWhenItAdvertisesTheInstalledBuild() {
        val asked = mutableListOf<String>()
        val source = AppUpdateSource { url -> asked += url; mirror("1.0.0") }
        assertEquals(AppRelease(ReleaseVersion(1, 0, 0), "魔搭更新内容"), source.latest().getOrThrow())
        assertEquals(listOf(MODELSCOPE_UPDATES), asked)
    }

    @Test fun brokenMissingOrUnpublishedMirrorUsesGithubNotes() {
        for (response in listOf(UpdateResponse(503, ""), UpdateResponse(200, "<html>"),
            UpdateResponse(200, """{"schema":1,"release":null}"""), UpdateResponse(404, ""))) {
            val source = AppUpdateSource { if (it == MODELSCOPE_UPDATES) response else github }
            assertEquals(AppRelease(ReleaseVersion(1, 2, 10), "GitHub release notes"), source.latest().getOrThrow())
        }
        assertTrue(ReleaseVersion.parse("v1.2.10")!! > ReleaseVersion.parse("1.2.9")!!)
        assertNull(ReleaseVersion.parse("1.2.10-beta"))
    }

    @Test fun laterKeepsBadgeAndIgnoreSurvivesRestartOnlyForTheChosenVersion() = runBlocking {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("update-test", 0)
        prefs.edit().clear().commit()
        var version = "1.1.0"
        var clock = 50_000_000L
        val source = AppUpdateSource { mirror(version) }
        fun controller() = AppUpdates(prefs, this, ReleaseVersion(1, 0, 0), source) { clock }
        val updates = controller()
        assertTrue(updates.state.value.automatic)
        updates.check()
        withTimeout(5_000) { updates.state.first { it.pending } }
        updates.later()
        assertNotNull(updates.state.value.release)
        updates.check()
        assertFalse(updates.state.value.pending)
        val restarted = controller()
        restarted.check()
        assertTrue(restarted.state.value.pending)
        restarted.ignore()
        assertNull(controller().state.value.release)
        restarted.check(manual = true)
        withTimeout(5_000) { restarted.state.first { it.result == UpdateResult.IGNORED } }
        version = "1.1.1"
        clock += 24 * 60 * 60 * 1000L
        restarted.check()
        assertEquals(ReleaseVersion(1, 1, 1), withTimeout(5_000) { restarted.state.first { it.pending } }.release?.version)
        restarted.automatic(false)
        assertFalse(restarted.state.value.pending)
        assertFalse(controller().state.value.automatic)
        assertNotNull(controller().state.value.release)
    }

    @Test fun coldStartupBypassesPreviousSessionCooldownButReconnectAfterSuccessDoesNot() = runTest {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("startup-update-test", 0)
        val now = 50_000_000L
        prefs.edit().putLong("last-check", now - 1000).commit()
        var calls = 0
        val source = AppUpdateSource { calls++; mirror("1.0.1") }
        val updates = AppUpdates(prefs, this, ReleaseVersion(1, 0, 0), source, StandardTestDispatcher(testScheduler)) { now }
        val network = MutableStateFlow<Long?>(1)
        backgroundScope.launch { updates.monitor(network) }
        runCurrent()
        assertEquals(1, calls)
        assertTrue(updates.state.value.pending)
        updates.later()
        network.value = 2
        runCurrent()
        assertEquals(1, calls)
        assertFalse(updates.state.value.pending)
    }

    @Test fun offlineStartupWaitsForNetworkAndRetriesFailureWithoutAnotherForegroundEvent() = runTest {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("offline-update-test", 0)
        val urls = mutableListOf<String>()
        val source = AppUpdateSource { url ->
            urls += url
            if (urls.size <= 2) UpdateResponse(503, "") else mirror("1.0.1")
        }
        val updates = AppUpdates(prefs, this, ReleaseVersion(1, 0, 0), source, StandardTestDispatcher(testScheduler))
        val network = MutableStateFlow<Long?>(null)
        backgroundScope.launch { updates.monitor(network) }
        runCurrent()
        assertTrue(urls.isEmpty())
        network.value = 1
        runCurrent()
        assertEquals(listOf(MODELSCOPE_UPDATES, GITHUB_UPDATES), urls)
        assertEquals(UpdateResult.FAILED, updates.state.value.result)
        advanceTimeBy(5000)
        runCurrent()
        assertEquals(listOf(MODELSCOPE_UPDATES, GITHUB_UPDATES, MODELSCOPE_UPDATES), urls)
        assertTrue(updates.state.value.pending)
    }

    @Test fun disablingAutomaticUpdatesCancelsPendingRetries() = runTest {
        val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("disabled-update-test", 0)
        var calls = 0
        val source = AppUpdateSource { calls++; UpdateResponse(503, "") }
        val updates = AppUpdates(prefs, this, ReleaseVersion(1, 0, 0), source, StandardTestDispatcher(testScheduler))
        val network = MutableStateFlow<Long?>(1)
        backgroundScope.launch { updates.monitor(network) }
        runCurrent()
        assertEquals(2, calls)
        updates.automatic(false)
        runCurrent()
        advanceTimeBy(60_000)
        runCurrent()
        assertEquals(2, calls)
        assertFalse(updates.state.value.pending)
        updates.automatic(true)
        runCurrent()
        assertEquals(4, calls)
    }
}
