package com.kigtts.next.desktop

import android.content.Intent
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.kigtts.next.R
import com.kigtts.next.i18n.uiCopy
import com.kigtts.next.identity.IdentityCard
import com.kigtts.next.identity.socialPlatform

private val bannerButtonFill = Color.Black.copy(alpha = .36f)

@Composable
internal fun ProfileWidgetActions(card: IdentityCard) {
    val context = LocalContext.current
    val width = LocalSize.current.width.value
    val compact = width < 230f
    val slots = ((width - if (compact) 56f else 112f) / 36f).toInt().coerceIn(1, 6)
    val needsMore = card.contacts.size > minOf(slots, 5)
    val contacts = card.contacts.take(if (needsMore) minOf(slots - 1, 5) else slots)
    val count = contacts.size + if (needsMore) 1 else 0
    val qr = DesktopEntry.PROFILE_QR
    Row(GlanceModifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically) {
        contacts.forEachIndexed { index, contact ->
            val label = context.uiCopy("profile.contact_qr", "name" to contact.label.ifBlank { context.uiCopy("profile.link_label") })
            val intent = qr.intent(context).apply {
                data = Uri.parse("kigtts://desktop/contact/$index")
                putExtra(DESKTOP_CONTACT_INDEX, index)
            }
            ContactAction(label, socialPlatform(contact).icon, intent, desktopJoinedShape(index, count))
            if (index < count - 1) Spacer(GlanceModifier.width(4.dp))
        }
        if (needsMore) {
            ContactAction(context.uiCopy("profile.saved_contacts"), R.drawable.ic_desktop_more,
                DesktopEntry.PROFILE.intent(context), desktopJoinedShape(count - 1, count))
        } else if (count == 0 && desktopProfileQr(card) != null) {
            ContactAction(context.uiCopy(qr.label), qr.icon, qr.intent(context), R.drawable.widget_pill)
        }
        Spacer(GlanceModifier.defaultWeight())
        ShareAction(compact)
    }
}

@Composable
private fun ContactAction(label: String, @DrawableRes icon: Int, intent: Intent, @DrawableRes shape: Int) {
    Box(GlanceModifier.size(32.dp).desktopSurface(shape, bannerButtonFill)
        .semantics { contentDescription = label }.clickable(actionStartActivity(intent)),
        contentAlignment = Alignment.Center) {
        DesktopGlyph(icon, Color.White, 22)
    }
}

@Composable
private fun ShareAction(compact: Boolean) {
    val context = LocalContext.current
    val entry = DesktopEntry.PROFILE_SHARE
    val label = context.uiCopy(entry.label)
    Row(GlanceModifier.height(36.dp).desktopSurface(R.drawable.widget_pill, bannerButtonFill)
        .semantics { contentDescription = label }.clickable(actionStartActivity(entry.intent(context)))
        .padding(horizontal = 10.dp), verticalAlignment = Alignment.Vertical.CenterVertically) {
        DesktopGlyph(entry.icon, Color.White, 18)
        if (!compact) {
            Spacer(GlanceModifier.width(6.dp))
            Text(label, style = TextStyle(color = ColorProvider(Color.White), fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        }
    }
}
