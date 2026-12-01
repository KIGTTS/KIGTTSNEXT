package com.kigtts.next.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.kigtts.next.text.defaultRichTextEmphasis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AppearanceFont(val family: FontFamily? = null, val heightScale: Float = 1f, val nativeWeight: Int? = null,
    val baselineCorrection: Float = 0f, val fallbackBold: Boolean = false, val systemMetrics: Boolean = false,
    val richEmphasis: SpanStyle = defaultRichTextEmphasis) {
    fun apply(style: TextStyle): TextStyle {
        if (family == null) return style
        val requested = (nativeWeight ?: 400) + (style.fontWeight?.weight ?: 400) - 400
        val weight = when {
            fallbackBold -> FontWeight((requested + 300).coerceIn(600, 1000))
            nativeWeight != null -> FontWeight(requested.coerceIn(1, 1000))
            else -> style.fontWeight
        }
        if (systemMetrics || family == FontFamily.Default) return style.copy(fontFamily = family, fontWeight = weight)
        return style.copy(fontFamily = family, fontWeight = weight,
            fontSize = if (style.fontSize.isSpecified) style.fontSize * heightScale else style.fontSize,
            baselineShift = if (baselineCorrection == 0f) style.baselineShift
                else BaselineShift((style.baselineShift?.multiplier ?: 0f) + baselineCorrection),
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both))
    }
}
val LocalAppearanceFont = staticCompositionLocalOf { AppearanceFont() }
internal val defaultThemeTitleMedium = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)

@Composable internal fun rememberAppearanceFont(key: String?, weight: Int = 400, bold: Boolean = false,
    includeRichText: Boolean = false): AppearanceFont {
    val context = LocalContext.current
    val resolver = LocalFontFamilyResolver.current
    val revision by fontLibraryRevision.collectAsState()
    val font by produceState(AppearanceFont(), key, weight, bold, includeRichText, resolver, revision) {
        value = withContext(Dispatchers.IO) {
            try {
                loadAppearanceFont(context, key, weight, bold, includeRichText).also {
                    it.family?.let { family -> resolver.preload(family) }
                    it.richEmphasis.fontFamily?.let { family -> resolver.preload(family) }
                }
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
