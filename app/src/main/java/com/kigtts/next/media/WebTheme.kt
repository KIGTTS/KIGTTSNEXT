package com.kigtts.next.media

import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.webkit.ScriptHandler
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.kigtts.next.R
import com.kigtts.next.theme.DEFAULT_THEME_SEED
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

private val defaultWebPrimary = "#%06x".format(Locale.ROOT, DEFAULT_THEME_SEED and 0xFFFFFF)
private val inkScreenCss = """
    :root[data-kigtts-ink-screen], [data-kigtts-ink-screen] body {
      background-color: var(--md-sys-color-surface); color: var(--md-sys-color-on-surface);
    }
    [data-kigtts-ink-screen] *, [data-kigtts-ink-screen] ::before, [data-kigtts-ink-screen] ::after {
      animation: none !important; transition: none !important; scroll-behavior: auto !important;
    }
    [data-kigtts-ink-screen] :is(button, input, textarea, select, [role=button], .m3e-card) {
      background-color: var(--md-sys-color-surface) !important; color: var(--md-sys-color-on-surface) !important;
      border: 1px solid var(--md-sys-color-on-surface) !important; border-radius: var(--kigtts-corner) !important;
      opacity: 1 !important; box-shadow: none !important; transform: none !important;
    }
    [data-kigtts-ink-screen] :is([aria-pressed=true], [aria-selected=true], :focus-visible) {
      outline: 1px solid var(--md-sys-color-on-surface);
    }
""".trimIndent()

/** Theme tokens only; no user text, cookies or host settings are exposed to page scripts. */
data class WebTheme(val dark: Boolean = false, val colors: Map<String, String> = mapOf("primary" to defaultWebPrimary, "on-primary" to "#ffffff", "surface" to "#f4fafb", "on-surface" to "#171d1e"), val corner: Int = 24, val inkScreen: Boolean = false) {
    fun json() = JSONObject().put("dark", dark).put("colors", JSONObject(colors)).put("corner", corner).put("inkScreen", inkScreen)
    fun css() = ":root{color-scheme:${if (dark) "dark" else "light"};" + colors.entries.joinToString("") { "--md-sys-color-${it.key}:${it.value};" } +
        "--kigtts-primary:var(--md-sys-color-primary);--kigtts-surface:var(--md-sys-color-surface);--kigtts-on-surface:var(--md-sys-color-on-surface);--kigtts-corner:${corner}px;}"
    fun script() = """(()=>{if(window!==window.top)return;const t=${json()};Object.freeze(t.colors);window.KigttsTheme=Object.freeze(t);
      const apply=()=>{const r=document.documentElement;if(!r)return false;
        r.dataset.kigttsTheme=t.dark?'dark':'light';r.style.colorScheme=t.dark?'dark':'light';
        let inkStyle=r.querySelector('style[data-kigtts-ink-style]');
        if(t.inkScreen){r.setAttribute('data-kigtts-ink-screen','');if(!inkStyle){
          inkStyle=document.createElement('style');inkStyle.setAttribute('data-kigtts-ink-style','');
          inkStyle.textContent=${JSONObject.quote(inkScreenCss)};r.appendChild(inkStyle);}}
        else{r.removeAttribute('data-kigtts-ink-screen');if(inkStyle)inkStyle.remove();}
        for(const [role,value] of Object.entries(t.colors))r.style.setProperty('--md-sys-color-'+role,value);
        for(const role of ['primary','surface','on-surface'])r.style.setProperty('--kigtts-'+role,'var(--md-sys-color-'+role+')');
        r.style.setProperty('--kigtts-corner',t.corner+'px');return true;};
      if(!apply()){const o=new MutationObserver(()=>{if(apply())o.disconnect()});o.observe(document,{childList:true,subtree:true});}
      window.dispatchEvent(new CustomEvent('kigtts-theme-change',{detail:t}));})()""".trimIndent()
}
object WebThemeState {
    private val mutable = MutableStateFlow(WebTheme())
    val themes = mutable.asStateFlow()
    var current: WebTheme
        get() = mutable.value
        set(value) { mutable.value = value }
}
object WebUiResources {
    fun response(url: String, open: (String) -> java.io.InputStream): WebResourceResponse? {
        if (!WebContentPolicy.internal(url)) return null
        val resourcePath = java.net.URI(url).rawPath.orEmpty()
        if (!resourcePath.startsWith("/kigtts/")) return null
        val path = resourcePath.removePrefix("/kigtts/")
        return when (path) {
            "theme.css" -> WebResourceResponse("text/css", "UTF-8", ByteArrayInputStream(WebThemeState.current.css().toByteArray()))
            "m3e.css", "components.js" -> WebResourceResponse(if (path.endsWith("css")) "text/css" else "application/javascript", "UTF-8", open("kigtts/$path"))
            else -> WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(byteArrayOf()))
        }
    }
}
private data class WebThemeScript(val theme: WebTheme, val handler: ScriptHandler)

internal fun WebView.installKigttsThemeAtDocumentStart(theme: WebTheme = WebThemeState.current) {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
        val previous = getTag(R.id.kigtts_web_theme_script) as? WebThemeScript
        if (previous?.theme == theme) return
        previous?.handler?.remove()
        val handler = WebViewCompat.addDocumentStartJavaScript(this, theme.script(), setOf("*"))
        setTag(R.id.kigtts_web_theme_script, WebThemeScript(theme, handler))
    }
}

fun WebView.applyKigttsTheme() {
    val theme = WebThemeState.current
    installKigttsThemeAtDocumentStart(theme)
    evaluateJavascript(theme.script(), null)
}
