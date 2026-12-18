package com.kigtts.next

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import androidx.test.core.app.ApplicationProvider
import com.kigtts.next.links.openBrowser
import com.kigtts.next.updates.OFFICIAL_WEBSITE
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33, 35])
class BrowserLauncherTest {
    private val attempts = mutableListOf<Intent>()
    private fun browser(launch: (Intent) -> Unit) =
        object : ContextWrapper(ApplicationProvider.getApplicationContext<Context>()) {
            override fun startActivity(intent: Intent) {
                attempts.add(intent)
                launch(intent)
            }
            override fun startActivity(intent: Intent, options: Bundle?) = startActivity(intent)
        }

    @Test fun successfulTabOpensOnlyOnce() {
        assertTrue(openBrowser(browser {}, OFFICIAL_WEBSITE, 0) { "test.browser" })
        assertEquals("test.browser", attempts.single().`package`)
        assertTrue(attempts.single().hasExtra(CustomTabsIntent.EXTRA_SESSION))
    }

    @Test fun deniedCustomTabUsesCleanSystemBrowserIntent() {
        val context = browser { if (it.`package` != null) throw SecurityException("Permission Denial: starting Intent") }
        assertTrue(openBrowser(context, OFFICIAL_WEBSITE, 0) { "test.denied" })
        assertEquals(2, attempts.size)
        val fallback = attempts.last()
        assertEquals(Intent.ACTION_VIEW, fallback.action)
        assertEquals(OFFICIAL_WEBSITE, fallback.dataString)
        assertTrue(fallback.hasCategory(Intent.CATEGORY_BROWSABLE))
        assertNull(fallback.component)
        assertNull(fallback.`package`)
        assertNull(fallback.extras)
    }

    @Test fun providerLookupDeniedDoesNotBlockNormalBrowsing() {
        val url = "https://github.com/KIGTTS/KIGTTSNEXT/issues?q=a%26b#comments"
        assertTrue(openBrowser(browser {}, url, 0) { throw SecurityException() })
        assertEquals(url, attempts.single().dataString)
    }

    @Test fun appLinksNeverReenterKigttsOrLaunchPrivateActivities() {
        val context = browser { if (it.`package` != "test.allowed") throw SecurityException() }
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.org/")).addCategory(Intent.CATEGORY_BROWSABLE)
        for (pkg in listOf(context.packageName, "test.private", "test.restricted", "test.allowed")) {
            shadowOf(context.packageManager).addResolveInfoForIntent(probe, ResolveInfo().apply {
                isDefault = true
                activityInfo = ActivityInfo().apply {
                    packageName = pkg
                    name = "Browser"
                    exported = pkg != "test.private"
                    if (pkg == "test.restricted") permission = "test.permission.INTERNAL"
                    applicationInfo = ApplicationInfo().apply { packageName = pkg }
                }
            })
        }
        val url = "https://app.kigtts.lhtstudio.com/kigtts/open?text=hello"
        assertTrue(openBrowser(context, url, 0) { context.packageName })
        assertEquals("test.allowed", attempts.single().`package`)
        assertEquals(url, attempts.single().dataString)
    }

    @Test fun noAccessibleBrowserReturnsFailureWithoutLeakingException() {
        val context = browser { throw ActivityNotFoundException() }
        assertFalse(openBrowser(context, OFFICIAL_WEBSITE, 0) { null })
        assertThrows(IllegalArgumentException::class.java) { openBrowser(context, "file:///tmp/test", 0) }
        assertEquals(1, attempts.size)
    }
}
