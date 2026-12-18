package com.kigtts.next.ui.cards.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kigtts.next.media.color.PhotoEffect
import com.kigtts.next.media.color.PhotoEffects
import com.kigtts.next.theme.LocalInkScreen
import kotlin.math.roundToInt

internal val PhotoEffects.activeCount: Int
    get() = PhotoEffect.entries.count { amount(it) > 0f }

internal fun PhotoFilter.activeAt(strength: Float) = this != PhotoFilter.ORIGINAL && strength > 0f

@Composable
internal fun BoxScope.CameraLookCount(count: Int, tag: String, inset: Boolean = false) {
    if (count == 0) return
    val colors = MaterialTheme.colorScheme
    Box(Modifier.align(Alignment.TopEnd)
        .then(if (inset) Modifier.padding(1.dp) else Modifier.offset(x = 4.dp, y = (-4).dp))
        .testTag(tag).sizeIn(minWidth = 16.dp, minHeight = 16.dp)
        .background(colors.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
        Text(count.toString(), color = colors.onPrimaryContainer, fontSize = 10.sp, lineHeight = 12.sp,
            fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun BoxScope.CameraStrengthBadge(amount: Float, selected: Boolean, tag: String) {
    if (amount <= 0f) return
    val colors = MaterialTheme.colorScheme
    val ink = LocalInkScreen.current
    val background = if (selected) colors.primary else if (ink) Color.Black else Color.Black.copy(alpha = .72f)
    val percent = (amount * 100).roundToInt().coerceIn(1, 100)
    Text("$percent%", Modifier.align(Alignment.TopEnd).padding(5.dp).testTag(tag)
        .background(background, CircleShape).padding(horizontal = 6.dp, vertical = 1.dp),
        color = if (selected) colors.onPrimary else Color.White, fontSize = 10.sp, lineHeight = 14.sp,
        fontWeight = FontWeight.Bold, maxLines = 1)
}
