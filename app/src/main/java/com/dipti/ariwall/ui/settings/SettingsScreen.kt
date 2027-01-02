package com.dipti.ariwall.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dipti.ariwall.BuildConfig
import com.dipti.ariwall.data.remote.AppReleaseInfo
import com.dipti.ariwall.domain.model.AutoRotateSource
import com.dipti.ariwall.domain.model.RotationSchedule
import com.dipti.ariwall.domain.model.UserSettings
import com.dipti.ariwall.domain.model.WallpaperAlbum
import com.dipti.ariwall.domain.model.WallpaperCategory
import com.dipti.ariwall.domain.model.WallpaperSource
import com.dipti.ariwall.domain.model.WallpaperTarget
import com.dipti.ariwall.ui.components.ExpressiveTopBar
import com.dipti.ariwall.ui.glass.FrostedPanel
import com.dipti.ariwall.ui.glass.GlassChip
import com.dipti.ariwall.ui.glass.GlassDialog
import com.dipti.ariwall.ui.theme.toggle
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onRefreshAllAlbums: () -> Unit,
    onToggleAlbumEnabled: (String, Boolean) -> Unit,
    onAddAlbum: (String, String) -> Unit,
    onEditAlbum: (String, String, String) -> Unit,
    onRemoveAlbum: (String) -> Unit,
    onForegroundSyncIntervalChange: (Int) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onToggleTrueOledDark: (Boolean) -> Unit,
    onToggleDoh: (Boolean) -> Unit,
    onToggleSourceEnabled: (WallpaperSource, Boolean) -> Unit,
    onSaveApiKeys: (String, String, String, String) -> Unit,
    onToggleAutoRotate: (Boolean) -> Unit,
    onAutoRotateIntervalChange: (Int) -> Unit,
    onAutoRotateTargetChange: (WallpaperTarget) -> Unit,
    onAutoRotateSourceChange: (AutoRotateSource, String?) -> Unit,
    onToggleAutoRotateAllowMetered: (Boolean) -> Unit,
    onRotateNowClick: () -> Unit,
    onCheckForUpdatesClick: () -> Unit,
    onDismissUpdateDialog: () -> Unit,
    onInstallUpdateClick: (AppReleaseInfo) -> Unit,
    onClearCacheClick: () -> Unit,
    onScreenVisible: () -> Unit,
    onToggleLearnTaste: (Boolean) -> Unit,
    onResetTaste: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val backdrop = rememberHazeState()
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var showAddDialog by remember { mutableStateOf(false) }
    var editingAlbum by remember { mutableStateOf<WallpaperAlbum?>(null) }
    var showCustomHoursDialog by remember { mutableStateOf(false) }

    // Also runs when coming back from the system's battery settings.
    LifecycleResumeEffect(Unit) {
        onScreenVisible()
        onPauseOrDispose { }
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveTopBar(
                title = "Settings",
                countLabel = "v${BuildConfig.VERSION_NAME}",
                scrollBehavior = scrollBehavior,
                backdrop = backdrop,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(backdrop),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = 120.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Sources & API Keys Section
            item(key = "sources-api-keys-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Hub,
                    title = "Sources & API Keys",
                    subtitle = "${uiState.enabledSourceIds.size}/${WallpaperSource.entries.size} sources enabled • API keys encrypted with Android Keystore",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WallpaperSource.entries.forEach { source ->
                            val isEnabled = source.id in uiState.enabledSourceIds
                            val hasRequiredKey = when (source) {
                                WallpaperSource.UNSPLASH -> uiState.unsplashAccessKey.isNotBlank()
                                WallpaperSource.PEXELS -> uiState.pexelsApiKey.isNotBlank()
                                else -> true
                            }
                            val statusLabel = when {
                                !isEnabled -> "Disabled"
                                source.requiresApiKey && !hasRequiredKey -> "Needs API Key"
                                else -> "Active"
                            }
                            val statusColor = when {
                                !isEnabled -> MaterialTheme.colorScheme.onSurfaceVariant
                                source.requiresApiKey && !hasRequiredKey -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.secondary
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = Color.White.copy(alpha = 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                ),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = source.shortLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = statusColor,
                                        )
                                    }
                                    Switch(
                                        checked = isEnabled,
                                        onCheckedChange = { enabled ->
                                            haptics.toggle(enabled)
                                            onToggleSourceEnabled(source, enabled)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    var unsplashInput by remember(uiState.unsplashAccessKey) { mutableStateOf(uiState.unsplashAccessKey) }
                    var pexelsInput by remember(uiState.pexelsApiKey) { mutableStateOf(uiState.pexelsApiKey) }
                    var wallhavenInput by remember(uiState.wallhavenApiKey) { mutableStateOf(uiState.wallhavenApiKey) }
                    var githubInput by remember(uiState.githubToken) { mutableStateOf(uiState.githubToken) }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = unsplashInput,
                            onValueChange = { unsplashInput = it },
                            label = { Text("Unsplash Access Key") },
                            placeholder = { Text("Required for Unsplash") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = pexelsInput,
                            onValueChange = { pexelsInput = it },
                            label = { Text("Pexels API Key") },
                            placeholder = { Text("Required for Pexels") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = wallhavenInput,
                            onValueChange = { wallhavenInput = it },
                            label = { Text("Wallhaven API Key (Optional)") },
                            placeholder = { Text("Works without a key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = githubInput,
                            onValueChange = { githubInput = it },
                            label = { Text("GitHub Token (Optional)") },
                            placeholder = { Text("Raises API rate limits") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSaveApiKeys(unsplashInput, pexelsInput, wallhavenInput, githubInput)
                            },
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Save API Keys Securely")
                        }
                    }
                }
            }

            // Albums Manager Section
            item(key = "albums-manager-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Collections,
                    title = "Albums Manager",
                    subtitle = "${uiState.albums.count { it.isEnabled }} active • ${uiState.totalWallpapers} unique wallpapers",
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.albums.forEach { album ->
                            AlbumRowCard(
                                album = album,
                                onToggleEnabled = { enabled ->
                                    haptics.toggle(enabled)
                                    onToggleAlbumEnabled(album.id, enabled)
                                },
                                onEditClick = { editingAlbum = album },
                                onRemoveClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRemoveAlbum(album.id)
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRefreshAllAlbums()
                            },
                            enabled = !uiState.isSyncing && uiState.albums.any { it.isEnabled },
                            shape = RoundedCornerShape(28.dp),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            if (uiState.isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                text = if (uiState.isSyncing) "Refreshing..." else "Refresh All Albums",
                                maxLines = 1,
                            )
                        }

                        FilledTonalButton(
                            onClick = { showAddDialog = true },
                            enabled = !uiState.isAddingAlbum,
                            shape = RoundedCornerShape(28.dp),
                        ) {
                            if (uiState.isAddingAlbum) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(4.dp))
                            Text(text = "Add")
                        }
                    }

                    AnimatedVisibility(visible = !uiState.statusMessage.isNullOrBlank()) {
                        uiState.statusMessage?.let { status ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (uiState.isStatusError) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (uiState.isStatusError) {
                                            Icons.Rounded.ErrorOutline
                                        } else {
                                            Icons.Rounded.CheckCircle
                                        },
                                        contentDescription = null,
                                        tint = if (uiState.isStatusError) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = status,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (uiState.isStatusError) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Foreground Auto-Sync Section
            item(key = "foreground-sync-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Schedule,
                    title = "Foreground Auto-Sync",
                    subtitle = "Checks enabled albums for new wallpapers while AriWall is open. Pauses immediately in the background.",
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserSettings.SYNC_INTERVAL_OPTIONS_MINUTES.forEach { minutes ->
                            val selected = uiState.foregroundSyncIntervalMinutes == minutes
                            val label = if (minutes == 0) "Off" else "${minutes}m"
                            GlassChip(
                                label = label,
                                selected = selected,
                                onClick = { onForegroundSyncIntervalChange(minutes) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (uiState.foregroundSyncIntervalMinutes <= 0) {
                            "Manual refresh only (pull down or tap Refresh All Albums)"
                        } else {
                            "Active • checks every ${uiState.foregroundSyncIntervalMinutes} min while in foreground"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uiState.foregroundSyncIntervalMinutes <= 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                }
            }

            // Appearance Section
            item(key = "appearance-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Palette,
                    title = "Appearance",
                    subtitle = if (supportsDynamicColor) {
                        "Choose between Material You accents and AriWall Dark Expressive"
                    } else {
                        "Dynamic Color requires Android 12 or newer"
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = "Dynamic Color (Material You)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.dynamicColorEnabled && supportsDynamicColor) {
                                    "Adapting accent colors to your system wallpaper"
                                } else {
                                    "Using default obsidian Dark Expressive palette"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.dynamicColorEnabled && supportsDynamicColor,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleDynamicColor(enabled)
                            },
                            enabled = supportsDynamicColor,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = "True OLED Dark Mode",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.trueOledDarkEnabled) {
                                    "Pure #000000 black background to save OLED battery"
                                } else {
                                    "Soft #0C0C0F obsidian charcoal background"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.trueOledDarkEnabled,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleTrueOledDark(enabled)
                            },
                        )
                    }
                }
            }

            // Downloads Section
            item(key = "download-folder-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Folder,
                    title = "Gallery Download Folder",
                    subtitle = "Original quality images save without re-compression",
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.05f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        ),
                    ) {
                        Text(
                            text = uiState.galleryFolderName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            // Auto-Rotate Wallpaper Section (WorkManager, battery-friendly)
            item(key = "auto-rotate-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.AutoMode,
                    title = "Auto-Rotate Wallpaper",
                    subtitle = "Changes on schedule, even offline: the next wallpapers are downloaded ahead of time",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Enable Auto-Rotate",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.autoRotateEnabled) {
                                    "Every ${RotationSchedule.formatInterval(uiState.autoRotateIntervalMinutes)} • ${uiState.autoRotateTarget.label}"
                                } else {
                                    "Off • manual wallpaper changes only"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.autoRotateEnabled,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleAutoRotate(enabled)
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Interval",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        UserSettings.AUTO_ROTATE_INTERVAL_OPTIONS_MINUTES.forEach { minutes ->
                            GlassChip(
                                label = RotationSchedule.formatInterval(minutes),
                                selected = uiState.autoRotateIntervalMinutes == minutes,
                                onClick = { onAutoRotateIntervalChange(minutes) },
                            )
                        }
                        val isCustom =
                            uiState.autoRotateIntervalMinutes !in UserSettings.AUTO_ROTATE_INTERVAL_OPTIONS_MINUTES
                        GlassChip(
                            label = if (isCustom) {
                                "${RotationSchedule.formatInterval(uiState.autoRotateIntervalMinutes)} (Custom)"
                            } else {
                                "Custom"
                            },
                            selected = isCustom,
                            onClick = { showCustomHoursDialog = true },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Target Screen",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WallpaperTarget.entries.forEach { target ->
                            GlassChip(
                                label = target.label,
                                selected = uiState.autoRotateTarget == target,
                                onClick = {
                                    onAutoRotateTargetChange(target)
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Source",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AutoRotateSource.entries.forEach { source ->
                            val selected = uiState.autoRotateSource == source
                            GlassChip(
                                label = source.label,
                                selected = selected,
                                onClick = {
                                    val defaultId = when (source) {
                                        AutoRotateSource.ALBUM -> uiState.albums.firstOrNull()?.id
                                        AutoRotateSource.CATEGORY -> WallpaperCategory.AMOLED_DARK.id
                                        else -> null
                                    }
                                    onAutoRotateSourceChange(source, defaultId)
                                },
                            )
                        }
                    }

                    if (uiState.autoRotateSource == AutoRotateSource.ALBUM && uiState.albums.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.albums.forEach { album ->
                                GlassChip(
                                    label = album.name,
                                    selected = uiState.autoRotateSourceId == album.id,
                                    onClick = { onAutoRotateSourceChange(AutoRotateSource.ALBUM, album.id) },
                                )
                            }
                        }
                    }

                    if (uiState.autoRotateSource == AutoRotateSource.CATEGORY) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            WallpaperCategory.entries.forEach { category ->
                                GlassChip(
                                    label = category.title,
                                    selected = uiState.autoRotateSourceId == category.id,
                                    onClick = { onAutoRotateSourceChange(AutoRotateSource.CATEGORY, category.id) },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Allow Mobile Data",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.autoRotateAllowMetered) {
                                    "Can rotate on Wi-Fi or mobile data"
                                } else {
                                    "Wi-Fi only (recommended for battery & data)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.autoRotateAllowMetered,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleAutoRotateAllowMetered(enabled)
                            },
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Learn My Taste",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when {
                                    !uiState.learnTasteEnabled -> "Off • wallpapers are picked at random"
                                    uiState.learnedLikes.isNotEmpty() ->
                                        "You seem to like: ${uiState.learnedLikes.joinToString(", ")}"
                                    else -> "Learns from what you set, favorite, save and skip. Stays on this phone."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.learnTasteEnabled,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleLearnTaste(enabled)
                            },
                        )
                    }
                    AnimatedVisibility(visible = uiState.hasLearnedTaste) {
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onResetTaste()
                            },
                        ) {
                            Text("Forget what was learned")
                        }
                    }

                    AnimatedVisibility(visible = uiState.autoRotateEnabled && !uiState.isBatteryUnrestricted) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = "Android is limiting AriWall in the background, which can delay changes. " +
                                    "For the best timing, allow unrestricted battery use.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            GlassChip(
                                label = "Open battery settings",
                                selected = false,
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                        )
                                    }
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val lastLabel = remember(
                            uiState.autoRotateLastRotatedAtMs,
                            uiState.autoRotateNextDueAtMs,
                            uiState.autoRotateEnabled,
                        ) {
                            val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                            val last = uiState.autoRotateLastRotatedAtMs
                                ?.let { "Last change: ${fmt.format(Date(it))}" }
                                ?: "Not changed yet"
                            val next = uiState.autoRotateNextDueAtMs
                                ?.takeIf { uiState.autoRotateEnabled }
                                ?.let { "\nNext: around ${fmt.format(Date(it))}" }
                                .orEmpty()
                            last + next
                        }
                        Text(
                            text = lastLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRotateNowClick()
                            },
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Rotate Now")
                        }
                    }
                }
            }

            // Network Resilience (DoH) Section
            item(key = "network-doh-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.Dns,
                    title = "Network Resilience",
                    subtitle = "DNS-over-HTTPS for restrictive networks",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        ) {
                            Text(
                                text = "Use 1.1.1.1 / 8.8.8.8 DoH",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (uiState.dohEnabled) {
                                    "Enabled • Cloudflare DoH with Google & system fallback"
                                } else {
                                    "Off • using device system DNS"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.dohEnabled,
                            onCheckedChange = { enabled ->
                                haptics.toggle(enabled)
                                onToggleDoh(enabled)
                            },
                        )
                    }
                }
            }

            // Updates & About Section
            item(key = "updates-about-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.SystemUpdate,
                    title = "Updates & About",
                    subtitle = "AriWall v${BuildConfig.VERSION_NAME} • GitHub Releases updater",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = uiState.updateStatusMessage ?: "Check GitHub for the latest APK release.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                        )
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                                onCheckForUpdatesClick()
                            },
                            enabled = !uiState.isCheckingUpdate,
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            if (uiState.isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(if (uiState.isCheckingUpdate) "Checking..." else "Check for Updates")
                        }
                    }
                }
            }

            // Cache Section
            item(key = "cache-card") {
                SettingsGroupCard(
                    icon = Icons.Rounded.CleaningServices,
                    title = "Storage & Cache",
                    subtitle = "Separate disk caches for fast thumbnails and full-res previews",
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = "Disk cache used",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = uiState.cacheSizeLabel,
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onClearCacheClick()
                            },
                            enabled = !uiState.isClearingCache,
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) {
                            if (uiState.isClearingCache) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(text = "Clear Cache")
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlbumEditorDialog(
            dialogTitle = "Add Google Photos Album",
            confirmLabel = "Add & Sync",
            initialName = "",
            initialUrl = "",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, url ->
                showAddDialog = false
                onAddAlbum(name, url)
            },
        )
    }

    editingAlbum?.let { target ->
        AlbumEditorDialog(
            dialogTitle = "Edit Album",
            confirmLabel = "Save",
            initialName = target.name,
            initialUrl = target.url,
            onDismiss = { editingAlbum = null },
            onConfirm = { newName, newUrl ->
                editingAlbum = null
                onEditAlbum(target.id, newName, newUrl)
            },
        )
    }

    if (showCustomHoursDialog) {
        var input by remember { mutableStateOf((uiState.autoRotateIntervalMinutes / 60).coerceAtLeast(1).toString()) }
        GlassDialog(
            onDismiss = { showCustomHoursDialog = false },
            title = "Custom Rotation Interval",
            text = {
                OutlinedTextField(
                    value = input,
                    onValueChange = { raw -> input = raw.filter { it.isDigit() }.take(3) },
                    label = { Text("Hours (1–168)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = input.toIntOrNull()?.coerceIn(1, 168) ?: 24
                        onAutoRotateIntervalChange(parsed * 60)
                        showCustomHoursDialog = false
                    },
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomHoursDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    uiState.availableUpdate?.let { release ->
        GlassDialog(
            onDismiss = onDismissUpdateDialog,
            title = "Update Available • ${release.tagName}",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = release.releaseNotes.ifBlank { "A new version of AriWall is available on GitHub." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 12,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { onInstallUpdateClick(release) },
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Text("Download & Install APK")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissUpdateDialog) {
                    Text("Later")
                }
            },
        )
    }
}

@Composable
private fun AlbumRowCard(
    album: WallpaperAlbum,
    onToggleEnabled: (Boolean) -> Unit,
    onEditClick: () -> Unit,
    onRemoveClick: () -> Unit,
) {
    val syncMeta = remember(album.lastSyncedAtMs, album.itemCount, album.lastError) {
        when {
            !album.lastError.isNullOrBlank() -> "Error: ${album.lastError}"
            album.lastSyncedAtMs != null -> {
                val fmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                "${album.itemCount} walls • ${fmt.format(Date(album.lastSyncedAtMs))}"
            }
            else -> "Not synced yet"
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = Color.White.copy(alpha = 0.05f),
        border = BorderStroke(
            width = 1.dp,
            color = if (!album.lastError.isNullOrBlank()) {
                MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            },
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (album.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = album.url,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Switch(
                    checked = album.isEnabled,
                    onCheckedChange = onToggleEnabled,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = syncMeta,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!album.lastError.isNullOrBlank()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit album",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    if (!album.isDefault) {
                        IconButton(
                            onClick = onRemoveClick,
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove album",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumEditorDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialName: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var url by remember { mutableStateOf(initialUrl) }

    GlassDialog(
        onDismiss = onDismiss,
        title = dialogTitle,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Album Name (optional)") },
                    placeholder = { Text("e.g. Minimal Dark") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Shared Google Photos URL") },
                    placeholder = { Text("https://photos.app.goo.gl/...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, url) },
                enabled = url.isNotBlank(),
                shape = RoundedCornerShape(28.dp),
            ) {
                Text(text = confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun SettingsGroupCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    FrostedPanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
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
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}
