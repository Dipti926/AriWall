package com.dipti.ariwall.ui.preview

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.ui.glass.GlassSheet
import com.dipti.ariwall.ui.glass.frosted
import com.dipti.ariwall.ui.glass.springPress

@Composable
fun SetWallpaperSheet(
    isApplying: Boolean,
    applyingTarget: WallpaperTarget?,
    onSelectTarget: (WallpaperTarget) -> Unit,
    onUseAnotherApp: () -> Unit,
    onDismiss: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current

    GlassSheet(onDismiss = { if (!isApplying) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Set as wallpaper",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Choose where to apply this full-resolution wallpaper.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))

            TargetOptionRow(
                title = WallpaperTarget.HOME.label,
                subtitle = WallpaperTarget.HOME.subtitle,
                icon = Icons.Rounded.Home,
                isLoading = isApplying && applyingTarget == WallpaperTarget.HOME,
                enabled = !isApplying,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSelectTarget(WallpaperTarget.HOME)
                },
            )
            TargetOptionRow(
                title = WallpaperTarget.LOCK.label,
                subtitle = WallpaperTarget.LOCK.subtitle,
                icon = Icons.Rounded.Lock,
                isLoading = isApplying && applyingTarget == WallpaperTarget.LOCK,
                enabled = !isApplying,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSelectTarget(WallpaperTarget.LOCK)
                },
            )
            TargetOptionRow(
                title = WallpaperTarget.BOTH.label,
                subtitle = WallpaperTarget.BOTH.subtitle,
                icon = Icons.Rounded.Layers,
                isLoading = isApplying && applyingTarget == WallpaperTarget.BOTH,
                enabled = !isApplying,
                highlighted = true,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSelectTarget(WallpaperTarget.BOTH)
                },
            )
            TargetOptionRow(
                title = "Use another app",
                subtitle = "Open in your gallery, launcher or wallpaper app",
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                isLoading = false,
                enabled = !isApplying,
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                    onUseAnotherApp()
                },
            )
        }
    }
}

@Composable
private fun TargetOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isLoading: Boolean,
    enabled: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .springPress(interactionSource, pressedScale = 0.97f)
            .frosted(
                shape = RoundedCornerShape(24.dp),
                tint = if (highlighted) accent else Color.White,
                strength = if (highlighted) 2.6f else 1f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (highlighted) accent else Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            val iconTint = if (highlighted) MaterialTheme.colorScheme.onPrimary else accent
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = iconTint)
            } else {
                Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
