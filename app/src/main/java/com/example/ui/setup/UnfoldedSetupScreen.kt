package com.example.ui.setup

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppEntry
import com.example.data.ConciseNotification
import com.example.data.FlipLiteUiState
import com.example.data.IconScale
import com.example.ui.components.AppIconView
import com.example.ui.cover.CoverScreenLauncher

@Composable
fun UnfoldedSetupScreen(
    uiState: FlipLiteUiState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenNotification: (ConciseNotification) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlayPermissionSettings: () -> Unit,
    onOpenAppDetailsSettings: () -> Unit,
    onOpenOppoMiniAppsSettings: () -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onMoveFavorite: (String, Int) -> Unit,
    onToggleHidden: (AppEntry) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetShowCompactClock: (Boolean) -> Unit,
    onSetIconScale: (IconScale) -> Unit,
    onSetCoverOverlayEnabled: (Boolean) -> Unit,
    onSetAutoExpandOnWake: (Boolean) -> Unit,
    onSetEdgeHandleOnRight: (Boolean) -> Unit,
    onCoverSearchChange: (String) -> Unit,
    onSetupSearchChange: (String) -> Unit,
    onSetCoverPreviewMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.isCoverPreviewMode) {
        CoverPreviewModal(
            uiState = uiState,
            loadAppIcon = loadAppIcon,
            onLaunchApp = onLaunchApp,
            onOpenNotification = onOpenNotification,
            onDismissNotification = onDismissNotification,
            onClearAllNotifications = onClearAllNotifications,
            onOpenNotificationSettings = onOpenNotificationSettings,
            onToggleFavorite = onToggleFavorite,
            onHideApp = onToggleHidden,
            onSearchQueryChange = onCoverSearchChange,
            onExitPreview = { onSetCoverPreviewMode(false) },
            modifier = modifier,
        )
        return
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var a11yGuideExpanded by rememberSaveable { mutableStateOf(!uiState.isAccessibilityEnabled) }
    var oppoGuideExpanded by rememberSaveable { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("unfolded_setup_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                SetupHeroBanner(
                    onOpenPreview = { onSetCoverPreviewMode(true) },
                )
            }

            item(key = "integrations") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccessibilityCoverCard(
                        isEnabled = uiState.isAccessibilityEnabled,
                        canDrawOverlays = uiState.canDrawOverlays,
                        displaySummary = uiState.detectedCoverDisplaySummary,
                        lastAttachStatus = uiState.lastCoverAttachStatus,
                        displaysSnapshot = uiState.displaysSnapshot,
                        hingeAngle = uiState.lastHingeAngle,
                        expanded = a11yGuideExpanded,
                        onToggleExpanded = { a11yGuideExpanded = !a11yGuideExpanded },
                        onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                        onOpenOverlayPermissionSettings = onOpenOverlayPermissionSettings,
                        onOpenAppInfoSettings = onOpenAppDetailsSettings,
                    )
                    NotificationIntegrationCard(
                        isEnabled = uiState.isNotificationAccessEnabled,
                        onOpenSettings = onOpenNotificationSettings,
                    )
                    OppoMiniAppsCard(
                        expanded = oppoGuideExpanded,
                        onToggleExpanded = { oppoGuideExpanded = !oppoGuideExpanded },
                        onOpenSettings = onOpenOppoMiniAppsSettings,
                    )
                }
            }

            item(key = "tabs") {
                SetupSegmentedTabs(
                    selectedTab = selectedTab,
                    favoritesCount = uiState.favoriteApps.size,
                    allAppsCount = uiState.allInstalledApps.size,
                    onSelectTab = { selectedTab = it },
                )
            }

            when (selectedTab) {
                0 -> {
                    item(key = "fav_hint") {
                        Text(
                            text = stringResource(R.string.setup_favorites_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    if (uiState.favoriteApps.isEmpty()) {
                        item(key = "fav_empty") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = stringResource(R.string.setup_favorites_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp),
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = uiState.favoriteApps,
                            key = { _, app -> "fav_${app.packageName}" },
                        ) { index, app ->
                            FavoriteOrderRow(
                                app = app,
                                position = index + 1,
                                canMoveUp = index > 0,
                                canMoveDown = index < uiState.favoriteApps.lastIndex,
                                loadAppIcon = loadAppIcon,
                                onMoveUp = { onMoveFavorite(app.packageName, -1) },
                                onMoveDown = { onMoveFavorite(app.packageName, +1) },
                                onRemove = { onToggleFavorite(app) },
                                onLaunch = { onLaunchApp(app) },
                            )
                        }
                    }
                }

                1 -> {
                    item(key = "apps_search") {
                        OutlinedTextField(
                            value = uiState.setupSearchQuery,
                            onValueChange = onSetupSearchChange,
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.setup_apps_search),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (uiState.setupSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onSetupSearchChange("") },
                                        modifier = Modifier.testTag("setup_apps_clear_search"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.cd_clear_search),
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_apps_search_input"),
                        )
                    }

                    itemsIndexed(
                        items = uiState.setupFilteredApps,
                        key = { _, app -> "all_${app.packageName}" },
                    ) { _, app ->
                        val isFav = app.packageName in uiState.favoritePackageSet
                        val isHidden = app.packageName in uiState.hiddenPackages
                        InstalledAppManageRow(
                            app = app,
                            isFavorite = isFav,
                            isHidden = isHidden,
                            loadAppIcon = loadAppIcon,
                            onToggleFavorite = { onToggleFavorite(app) },
                            onToggleHidden = { onToggleHidden(app) },
                        )
                    }
                }

                else -> {
                    item(key = "display_prefs") {
                        DisplayPreferencesSection(
                            coverOverlayEnabled = uiState.coverOverlayEnabled,
                            autoExpandOnWake = uiState.autoExpandOnWake,
                            edgeHandleOnRight = uiState.edgeHandleOnRight,
                            showAppLabels = uiState.showAppLabels,
                            showCompactClock = uiState.showCompactClock,
                            iconScale = uiState.iconScale,
                            onSetCoverOverlayEnabled = onSetCoverOverlayEnabled,
                            onSetAutoExpandOnWake = onSetAutoExpandOnWake,
                            onSetEdgeHandleOnRight = onSetEdgeHandleOnRight,
                            onSetShowAppLabels = onSetShowAppLabels,
                            onSetShowCompactClock = onSetShowCompactClock,
                            onSetIconScale = onSetIconScale,
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SetupHeroBanner(
    onOpenPreview: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_flip_hero_1795955900980),
                contentDescription = stringResource(R.string.cd_hero_art),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xCC000000),
                                Color(0x88000000),
                                Color(0xF2000000),
                            )
                        )
                    ),
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = stringResource(R.string.setup_hero_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.setup_hero_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(R.string.setup_hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f),
                    )
                    Button(
                        onClick = onOpenPreview,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .testTag("setup_open_cover_preview_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.setup_preview_cta),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessibilityCoverCard(
    isEnabled: Boolean,
    canDrawOverlays: Boolean,
    displaySummary: String?,
    lastAttachStatus: String?,
    displaysSnapshot: String?,
    hingeAngle: Float?,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenOverlayPermissionSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
) {
    val allReady = isEnabled && canDrawOverlays
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (allReady) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (allReady) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.errorContainer
                    },
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = if (allReady) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.integration_a11y_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(
                                stringResource(
                                    if (isEnabled) R.string.integration_a11y_active
                                    else R.string.integration_a11y_inactive
                                )
                            )
                            append(" • ")
                            append(
                                stringResource(
                                    if (canDrawOverlays) R.string.integration_overlay_granted
                                    else R.string.integration_overlay_needed
                                )
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allReady) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(R.string.integration_a11y_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary ColorOS 17 overlay permission button (critical for secondary cover display)
            Button(
                onClick = onOpenOverlayPermissionSettings,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (canDrawOverlays) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    contentColor = if (canDrawOverlays) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("setup_open_overlay_permission_button"),
            ) {
                Text(
                    text = stringResource(
                        if (canDrawOverlays) R.string.integration_overlay_granted
                        else R.string.integration_overlay_button
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isEnabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.outline,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("setup_open_accessibility_button"),
                ) {
                    Text(
                        text = stringResource(R.string.integration_a11y_button),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                OutlinedButton(
                    onClick = onOpenAppInfoSettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("setup_open_app_info_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = stringResource(R.string.integration_a11y_app_info_button),
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (!displaysSnapshot.isNullOrBlank() || !lastAttachStatus.isNullOrBlank() || hingeAngle != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(R.string.integration_diag_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!displaySummary.isNullOrBlank()) {
                        Text(
                            text = "Cover: $displaySummary",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (!lastAttachStatus.isNullOrBlank()) {
                        Text(
                            text = "Status: $lastAttachStatus",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    if (!displaysSnapshot.isNullOrBlank()) {
                        Text(
                            text = "Layar: $displaysSnapshot",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hingeAngle != null) {
                        Text(
                            text = "Engsel: ${hingeAngle.toInt()}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            TextButton(
                onClick = onToggleExpanded,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                modifier = Modifier.testTag("setup_a11y_guide_toggle"),
            ) {
                Text(
                    text = stringResource(R.string.integration_a11y_guide_toggle),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.integration_a11y_step_1),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.integration_a11y_step_2),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.integration_a11y_step_3),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationIntegrationCard(
    isEnabled: Boolean,
    onOpenSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isEnabled) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
            },
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = if (isEnabled) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (isEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.integration_notif_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(
                            if (isEnabled) R.string.integration_notif_active
                            else R.string.integration_notif_inactive
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEnabled) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        },
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.integration_notif_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedButton(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.testTag("setup_notification_settings_button"),
            ) {
                Text(
                    text = stringResource(R.string.integration_notif_button),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

@Composable
private fun OppoMiniAppsCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.size(42.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.integration_oppo_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.integration_oppo_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.integration_oppo_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onToggleExpanded,
                    modifier = Modifier.testTag("setup_oppo_guide_toggle"),
                ) {
                    Text(
                        text = stringResource(R.string.integration_oppo_guide_toggle),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp),
                    )
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("setup_open_oppo_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.integration_oppo_open_settings),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.integration_oppo_step_1),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.integration_oppo_step_2),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.integration_oppo_step_3),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupSegmentedTabs(
    selectedTab: Int,
    favoritesCount: Int,
    allAppsCount: Int,
    onSelectTab: (Int) -> Unit,
) {
    val titles = listOf(
        stringResource(R.string.tab_favorites, favoritesCount),
        stringResource(R.string.tab_apps, allAppsCount),
        stringResource(R.string.tab_display),
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            titles.forEachIndexed { index, title ->
                val selected = index == selectedTab
                Surface(
                    onClick = { onSelectTab(index) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        Color.Transparent
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("setup_tab_$index"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteOrderRow(
    app: AppEntry,
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onLaunch: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onLaunch)
            .testTag("setup_favorite_row_${app.packageName}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.width(22.dp),
            )
            AppIconView(
                packageName = app.packageName,
                label = app.label,
                sizeDp = 38.dp,
                cornerDp = 11.dp,
                loadIcon = loadAppIcon,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onMoveUp,
                enabled = canMoveUp,
                modifier = Modifier.testTag("fav_move_up_${app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_move_up),
                    tint = if (canMoveUp) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                )
            }
            IconButton(
                onClick = onMoveDown,
                enabled = canMoveDown,
                modifier = Modifier.testTag("fav_move_down_${app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_move_down),
                    tint = if (canMoveDown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                )
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.testTag("fav_remove_${app.packageName}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_remove_favorite),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun InstalledAppManageRow(
    app: AppEntry,
    isFavorite: Boolean,
    isHidden: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onToggleFavorite: () -> Unit,
    onToggleHidden: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("setup_app_row_${app.packageName}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconView(
                packageName = app.packageName,
                label = app.label,
                sizeDp = 38.dp,
                cornerDp = 11.dp,
                loadIcon = loadAppIcon,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isHidden) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (isHidden || isFavorite) {
                    Text(
                        text = stringResource(
                            if (isHidden) R.string.setup_apps_hidden_label
                            else R.string.setup_apps_favorite_label
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isHidden) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            }

            IconButton(
                onClick = onToggleFavorite,
                enabled = !isHidden,
                modifier = Modifier.testTag("setup_toggle_fav_${app.packageName}"),
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = stringResource(R.string.cd_toggle_favorite),
                    tint = when {
                        isHidden -> MaterialTheme.colorScheme.outline
                        isFavorite -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(
                onClick = onToggleHidden,
                modifier = Modifier.testTag("setup_toggle_hide_${app.packageName}"),
            ) {
                Icon(
                    imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = stringResource(R.string.cd_toggle_hidden),
                    tint = if (isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DisplayPreferencesSection(
    coverOverlayEnabled: Boolean,
    autoExpandOnWake: Boolean,
    edgeHandleOnRight: Boolean,
    showAppLabels: Boolean,
    showCompactClock: Boolean,
    iconScale: IconScale,
    onSetCoverOverlayEnabled: (Boolean) -> Unit,
    onSetAutoExpandOnWake: (Boolean) -> Unit,
    onSetEdgeHandleOnRight: (Boolean) -> Unit,
    onSetShowAppLabels: (Boolean) -> Unit,
    onSetShowCompactClock: (Boolean) -> Unit,
    onSetIconScale: (IconScale) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PreferenceToggleCard(
            title = stringResource(R.string.pref_cover_overlay_title),
            subtitle = stringResource(R.string.pref_cover_overlay_desc),
            checked = coverOverlayEnabled,
            testTag = "pref_toggle_cover_overlay",
            onCheckedChange = onSetCoverOverlayEnabled,
        )
        PreferenceToggleCard(
            title = stringResource(R.string.pref_auto_expand_title),
            subtitle = stringResource(R.string.pref_auto_expand_desc),
            checked = autoExpandOnWake,
            testTag = "pref_toggle_auto_expand",
            onCheckedChange = onSetAutoExpandOnWake,
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.pref_edge_side_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val edgeOptions = listOf(
                        false to stringResource(R.string.pref_edge_left),
                        true to stringResource(R.string.pref_edge_right),
                    )
                    edgeOptions.forEach { (isRight, label) ->
                        val selected = isRight == edgeHandleOnRight
                        Surface(
                            onClick = { onSetEdgeHandleOnRight(isRight) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag(if (isRight) "pref_edge_right" else "pref_edge_left"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        PreferenceToggleCard(
            title = stringResource(R.string.pref_show_labels_title),
            subtitle = stringResource(R.string.pref_show_labels_desc),
            checked = showAppLabels,
            testTag = "pref_toggle_app_labels",
            onCheckedChange = onSetShowAppLabels,
        )
        PreferenceToggleCard(
            title = stringResource(R.string.pref_show_clock_title),
            subtitle = stringResource(R.string.pref_show_clock_desc),
            checked = showCompactClock,
            testTag = "pref_toggle_compact_clock",
            onCheckedChange = onSetShowCompactClock,
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.pref_icon_scale_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val options = listOf(
                        IconScale.COMPACT to stringResource(R.string.pref_icon_compact),
                        IconScale.STANDARD to stringResource(R.string.pref_icon_standard),
                        IconScale.LARGE to stringResource(R.string.pref_icon_large),
                    )
                    options.forEach { (scale, label) ->
                        val selected = scale == iconScale
                        Surface(
                            onClick = { onSetIconScale(scale) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("pref_icon_scale_${scale.name.lowercase()}"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Swipe,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.pref_gesture_summary_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.pref_gesture_summary_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier.testTag(testTag),
            )
        }
    }
}

@Composable
private fun CoverPreviewModal(
    uiState: FlipLiteUiState,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenNotification: (ConciseNotification) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onExitPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onExitPreview)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF050709))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onExitPreview,
                    modifier = Modifier.testTag("cover_preview_exit_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_close_preview),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = stringResource(R.string.setup_preview_banner),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            TextButton(
                onClick = onExitPreview,
                modifier = Modifier.testTag("cover_preview_close_text_button"),
            ) {
                Text(
                    text = stringResource(R.string.setup_preview_exit),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Authentic 9:17 vertical Oppo Find N3 Flip AMOLED cover display frame
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 285.dp)
                    .aspectRatio(9f / 17f)
                    .testTag("cover_preview_frame"),
            ) {
                CoverScreenLauncher(
                    uiState = uiState,
                    applySystemInsets = false,
                    loadAppIcon = loadAppIcon,
                    onLaunchApp = onLaunchApp,
                    onOpenNotification = onOpenNotification,
                    onDismissNotification = onDismissNotification,
                    onClearAllNotifications = onClearAllNotifications,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onToggleFavorite = onToggleFavorite,
                    onHideApp = onHideApp,
                    onSearchQueryChange = onSearchQueryChange,
                )
            }
        }
    }
}
