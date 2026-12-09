package com.kigtts.next

import android.webkit.CookieManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.kigtts.next.media.WebCookies
import com.kigtts.next.ui.settings.SettingsScreen
import com.kigtts.plugin.runtime.PluginPaths
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [35])
@OptIn(ExperimentalCoroutinesApi::class)
class WebCookieSettingsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @Before fun useTestMainDispatcher() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @After fun restoreMainDispatcher() { Dispatchers.resetMain() }
    @Test fun nativeStoreSharesJsAndNetworkCookiesAndSettingsClearRequiresConfirmation() {
        val manager = CookieManager.getInstance(); manager.removeAllCookie(); WebCookies.enable()
        WebCookies.receive("https://site.example/", listOf("session=network; Path=/", "preferences=dark; Path=/"))
        manager.setCookie("https://site.example/", "javascript=shared; Path=/")
        assertTrue(WebCookies.header("https://site.example/page")!!.contains("session=network"))
        assertTrue(WebCookies.header("https://site.example/page")!!.contains("javascript=shared"))
        assertNull(WebCookies.header("https://other.example/"))
        val media = File(requireNotNull(compose.activity.getExternalFilesDir(null)), "appdata/Kigtts/media")
        val imported = File(media, "html/project/index.html").apply { parentFile!!.mkdirs(); writeText("keep") }
        val cache = File(media, "web-cache/project/cache").apply { parentFile!!.mkdirs(); writeText("discard") }
        val plugin = PluginPaths(compose.activity).storage("test.web")
        val pluginCache = plugin.file("cache/browser/page/cache").apply { parentFile!!.mkdirs(); writeText("discard") }
        val pluginSettings = plugin.file("config/settings.json").apply { parentFile!!.mkdirs(); writeText("keep") }
        compose.setContent { MaterialTheme { SettingsScreen(open = { error("Clearing data should open its confirmation directly") }) } }
        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("clear-web-data"))
        compose.onNodeWithTag("clear-web-data").performClick()
        compose.onNodeWithTag("cancel-clear-web-data").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.onNodeWithTag("cancel-clear-web-data").assertDoesNotExist()
        assertTrue(manager.hasCookies())
        assertTrue(cache.exists())
        compose.onNodeWithTag("clear-web-data").performClick()
        compose.onNodeWithTag("confirm-clear-web-data").performClick()
        compose.mainClock.advanceTimeBy(500)
        compose.waitUntil(12_000) {
            val errors = ShadowLog.getLogsForTag("KigttsWebData")
            if (errors.isNotEmpty()) throw AssertionError(errors.last().msg, errors.last().throwable)
            !manager.hasCookies() && !cache.exists() && !pluginCache.exists()
        }
        assertNull(WebCookies.header("https://site.example/"))
        assertEquals("keep", imported.readText())
        assertEquals("keep", pluginSettings.readText())
    }
}
