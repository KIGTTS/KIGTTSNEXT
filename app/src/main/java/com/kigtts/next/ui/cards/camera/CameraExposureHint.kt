package com.kigtts.next.ui.cards.camera

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kigtts.next.theme.LocalInkScreen
import com.kigtts.next.ui.components.feedbackClick
import com.kigtts.next.ui.navigation.excludeCameraPull

@Composable
internal fun CameraExposureHint(exposure: CameraExposureCompensation, enabled: Boolean,
    reset: () -> Unit, modifier: Modifier = Modifier) {
    val local = exposure.focusOffset != 0
    val index = if (local) exposure.focusOffset else exposure.baseline
    if (index == 0 || exposure.step <= 0f) return
    val ink = LocalInkScreen.current
    val color = if (ink) Color.White else Color(0xFFFFD54F)
    val value = cameraEvLabel(index, exposure.step)
    val copy = rememberCameraCopy()
    // The slim visual pill has a full-height hit target. Keep taps away from tap-to-focus.
    Box(modifier.heightIn(min = 48.dp).testTag("camera-ae-reset").excludeCameraPull()
        .clip(CircleShape).clickable(enabled = enabled, onClickLabel = copy.text("camera.reset_ev"),
            role = Role.Button, onClick = feedbackClick(reset)),
        contentAlignment = Alignment.Center) {
        Row(Modifier.background(if (ink) Color.Black else Color.Black.copy(alpha = .62f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(Icons.Default.LightMode, null, Modifier.size(14.dp), tint = color)
            Text("AE $value", color = color, fontSize = 12.sp, lineHeight = 16.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
            Icon(Icons.Default.Close, null, Modifier.size(14.dp), tint = color)
        }
    }
}
