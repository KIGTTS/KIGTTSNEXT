package com.kigtts.next.links

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

/** A browser can advertise a Custom Tabs service but deny its VIEW activity on some ROMs. */
internal fun openBrowser(
    context: Context,
    url: String,
    toolbarColor: Int,
    customTabsPackage: () -> String? = { CustomTabsClient.getPackageName(context, null) },
): Boolean {
    val uri = Uri.parse(TrustedWebsite.validate(url))
    val provider = try { customTabsPackage() } catch (_: RuntimeException) { null }
    if (!provider.isNullOrBlank() && provider != context.packageName) {
        val tab = CustomTabsIntent.Builder().setShowTitle(true)
            .setDefaultColorSchemeParams(CustomTabColorSchemeParams.Builder().setToolbarColor(toolbarColor).build())
            .build()
        if (tryLaunch { tab.intent.setPackage(provider); tab.launchUrl(context, uri) }) return true
    }

    // Build a fresh intent. A failed tab may still have a package, session and browser-specific extras.
    fun view(target: Uri) = Intent(Intent.ACTION_VIEW, target).addCategory(Intent.CATEGORY_BROWSABLE)
    if (!ExternalLinkParser.isAppLink(uri) && tryLaunch { context.startActivity(view(uri)) }) return true

    // A different installed browser can still work if the default is blocked. Probe a neutral
    // domain so a site-specific handler (including KIGTTS itself) cannot reopen the same link.
    val browsers = try {
        context.packageManager.queryIntentActivities(view(Uri.parse("https://example.org/")), PackageManager.MATCH_DEFAULT_ONLY)
    } catch (_: RuntimeException) { return false }
    return browsers.asSequence().mapNotNull { it.activityInfo }
        .filter { it.exported && it.enabled && it.applicationInfo.enabled && it.packageName != context.packageName }
        .filter { it.permission.isNullOrEmpty() || context.checkSelfPermission(it.permission) == PackageManager.PERMISSION_GRANTED }
        .map { it.packageName }.distinct()
        .any { pkg -> tryLaunch { context.startActivity(view(uri).setPackage(pkg)) } }
}

private inline fun tryLaunch(launch: () -> Unit): Boolean = try {
    launch()
    true
} catch (_: SecurityException) {
    false
} catch (_: android.content.ActivityNotFoundException) {
    false
} catch (_: IllegalArgumentException) {
    false
}
