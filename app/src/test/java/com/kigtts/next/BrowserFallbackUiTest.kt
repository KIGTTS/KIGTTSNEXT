package com.kigtts.next

import android.app.Application
import android.content.ClipboardManager
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.links.*
import com.kigtts.next.state.QuickPhraseStore
import com.kigtts.next.theme.KigttsTheme
import com.kigtts.next.theme.ThemeSettings
import com.kigtts.next.updates.OFFICIAL_WEBSITE
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "zh-rCN-w393dp-h852dp-xxhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class BrowserFallbackUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun openingTheWebsiteNeedsNoQuickTextGroups() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        QuickPhraseStore(app).save(emptyList(), emptyList())
        val model = testAppModel(app)
        val link = ExternalLink(url = OFFICIAL_WEBSITE, mode = WebOpenMode.CUSTOM_TAB)
        assertTrue(model.externalLinks.offer(link))
        model.externalLinks.perform(link)
        assertTrue(model.categories.value.isEmpty())
        assertTrue(model.phrases.value.isEmpty())
    }

    @Test fun deniedWebsiteCanBeCopiedAndTheNextUntrustedLinkStillNeedsConfirmation() {
        val model = testAppModel(ApplicationProvider.getApplicationContext<Application>())
        val denied = object : ContextWrapper(compose.activity) {
            override fun startActivity(intent: Intent) { throw SecurityException("Permission Denial") }
            override fun startActivity(intent: Intent, options: Bundle?) = startActivity(intent)
        }
        val next = ExternalLink(url = "https://github.com/KIGTTS/KIGTTSNEXT", mode = WebOpenMode.CUSTOM_TAB)
        model.externalLinks.offer(ExternalLink(url = OFFICIAL_WEBSITE, mode = WebOpenMode.CUSTOM_TAB))
        model.externalLinks.offer(next)
        compose.setContent {
            KigttsTheme(ThemeSettings()) {
                CompositionLocalProvider(LocalContext provides denied) { ExternalLinkHost(model) }
            }
        }
        compose.onNodeWithText("无法打开浏览器").assertIsDisplayed()
        compose.onNodeWithText(OFFICIAL_WEBSITE).assertIsDisplayed()
        compose.onNodeWithText("复制").performClick()
        compose.onNodeWithText("即将打开第三方网站").assertIsDisplayed()
        assertEquals(next, model.externalLinks.pending.value)
        assertEquals(OFFICIAL_WEBSITE, denied.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.text)
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { assertNull(model.externalLinks.pending.value) }
    }
}
