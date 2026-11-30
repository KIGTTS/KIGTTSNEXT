package com.kigtts.next.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppearanceFont(val family: FontFamily? = null, val heightScale: Float = 1f, val nativeWeight: Int? = null,
    val baselineCorrection: Float = 0f) {
    fun apply(style: TextStyle): TextStyle {
        if (family == null) return style
        val weight = nativeWeight?.let { FontWeight((it + (style.fontWeight?.weight ?: 400) - 400).coerceIn(1, 1000)) }
            ?: style.fontWeight
        if (family == FontFamily.Default) return style.copy(fontFamily = family, fontWeight = weight)
        return style.copy(fontFamily = family, fontWeight = weight, fontSize = style.fontSize * heightScale,
            baselineShift = if (baselineCorrection == 0f) style.baselineShift
                else BaselineShift((style.baselineShift?.multiplier ?: 0f) + baselineCorrection),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both))
    }
}
val LocalAppearanceFont = staticCompositionLocalOf { AppearanceFont() }
internal val defaultThemeTitleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)

@Composable internal fun rememberAppearanceFont(key: String?, weight: Int = 400): AppearanceFont {
    val context = LocalContext.current
    val resolver = LocalFontFamilyResolver.current
    val revision by fontLibraryRevision.collectAsState()
    val font by produceState(AppearanceFont(), key, weight, resolver, revision) {
        value = withContext(Dispatchers.IO) {
            try {
                loadAppearanceFont(context, key, weight).also { it.family?.let { family -> resolver.preload(family) } }
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: Exception) {
                AppearanceFont()
            }
        }
    }
    return font
}

@Composable internal fun rememberFontWeights(key: String?): FontWeights? {
    val context = LocalContext.current
    val revision by fontLibraryRevision.collectAsState()
    val weights by produceState<Pair<String?, FontWeights?>?>(null, key, revision) {
        value = key to withContext(Dispatchers.IO) { fontWeightChoices(context, key) }
    }
    return weights?.takeIf { it.first == key }?.second
}

internal fun Typography.withFont(font: AppearanceFont) = copy(
    displayLarge = font.apply(displayLarge), displayMedium = font.apply(displayMedium), displaySmall = font.apply(displaySmall),
    headlineLarge = font.apply(headlineLarge), headlineMedium = font.apply(headlineMedium), headlineSmall = font.apply(headlineSmall),
    titleLarge = font.apply(titleLarge), titleMedium = font.apply(titleMedium), titleSmall = font.apply(titleSmall),
    bodyLarge = font.apply(bodyLarge), bodyMedium = font.apply(bodyMedium), bodySmall = font.apply(bodySmall),
    labelLarge = font.apply(labelLarge), labelMedium = font.apply(labelMedium), labelSmall = font.apply(labelSmall))
