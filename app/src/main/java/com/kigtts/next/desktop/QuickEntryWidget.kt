package com.kigtts.next.desktop

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.*
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import com.kigtts.next.R
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.theme.CornerLevel

internal object QuickEntryWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val revision = DesktopUpdates.revision.value
        val initial = QuickEntryData.load(context)
        provideContent { QuickEntries(desktopWidgetData(initial, revision) { QuickEntryData.load(context) }) }
    }
}

private data class QuickEntryData(val appearance: DesktopAppearance, val labels: Map<DesktopEntry, String>) {
    companion object {
        fun load(context: Context) = QuickEntryData(DesktopAppearance.load(context),
            DesktopEntry.quick.associateWith { context.uiCopy(it.label) })
    }
}

@Composable
private fun QuickEntries(data: QuickEntryData) {
    val size = LocalSize.current
    val width = size.width.value
    val height = size.height.value
    val colors = data.appearance.colors
    val entries = DesktopEntry.quick
    val stacked = width < 250f && height >= 150f
    val edge = if (stacked) (height - 16f) / entries.size else minOf((width - 16f) / entries.size, height - 8f)
    val glyph = (edge * .55f).toInt().coerceIn(18, 36)
    val palette = listOf(colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer, colors.tertiaryContainer to colors.onTertiaryContainer)
    val outer = GlanceModifier.fillMaxSize().appWidgetBackground()
        .desktopSurface(desktopContainerShape(data.appearance.corner), colors.surfaceContainer).padding(4.dp)
    val shapes = entries.indices.map { index ->
        if (data.appearance.corner == CornerLevel.SMALL) R.drawable.widget_join_middle
        else desktopJoinedShape(index, entries.size, vertical = stacked)
    }
    if (stacked) {
        Column(outer) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) Spacer(GlanceModifier.height(4.dp))
                val (fill, ink) = palette[index]
                QuickEntry(entry, data.labels.getValue(entry), GlanceModifier.fillMaxWidth().defaultWeight(),
                    fill, ink, shapes[index], glyph)
            }
        }
    } else {
        Row(outer) {
            entries.forEachIndexed { index, entry ->
                if (index > 0) Spacer(GlanceModifier.width(4.dp))
                val (fill, ink) = palette[index]
                QuickEntry(entry, data.labels.getValue(entry), GlanceModifier.defaultWeight().fillMaxHeight(),
                    fill, ink, shapes[index], glyph)
            }
        }
    }
}

@Composable
private fun QuickEntry(entry: DesktopEntry, label: String, modifier: GlanceModifier,
    fill: Color, ink: Color, shape: Int, glyph: Int) {
    val context = LocalContext.current
    Box(modifier.desktopSurface(shape, fill)
        .semantics { contentDescription = label }
        .clickable(actionStartActivity(entry.intent(context))), contentAlignment = Alignment.Center) {
        DesktopGlyph(entry.icon, ink, glyph)
    }
}
