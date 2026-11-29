package com.example.ui.cover

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppEntry
import com.example.data.ConciseNotification
import com.example.data.FlipLiteUiState
import com.example.data.IconScale
import com.example.ui.components.AppIconView
import com.example.ui.components.CompactCoverClockHeader
import com.example.ui.components.CoverPageIndicatorBar
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PAGE_NOTIFICATIONS = 0
private const val PAGE_FAVORITES = 1
private const val PAGE_ALL_APPS = 2

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverScreenLauncher(
    uiState: FlipLiteUiState,
    applySystemInsets: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenNotification: (ConciseNotification) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAllNotifications: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onToggleFavorite: (AppEntry) -> Unit,
    onHideApp: (AppEntry) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onMinimizeToEdge: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(initialPage = PAGE_FAVORITES, pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var selectedActionApp by remember { mutableStateOf<AppEntry?>(null) }

    val rootModifier = if (applySystemInsets) {
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    } else {
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    }

    Column(
        modifier = rootModifier.testTag("cover_screen_root"),
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("cover_horizontal_pager"),
            beyondViewportPageCount = 1,
        ) { page ->
            when (page) {
                PAGE_NOTIFICATIONS -> CoverNotificationsPage(
                    notifications = uiState.notifications,
                    isAccessEnabled = uiState.isNotificationAccessEnabled,
                    loadAppIcon = loadAppIcon,
                    onOpenNotification = onOpenNotification,
                    onDismissNotification = onDismissNotification,
                    onClearAll = onClearAllNotifications,
                    onOpenPermissionSettings = onOpenNotificationSettings,
                )

                PAGE_FAVORITES -> CoverFavoritesPage(
                    favorites = uiState.favoriteApps,
                    isLoading = uiState.isLoadingApps,
                    showLabels = uiState.showAppLabels,
                    showClock = uiState.showCompactClock,
                    iconScale = uiState.iconScale,
                    unreadCount = uiState.notifications.size,
                    loadAppIcon = loadAppIcon,
                    onLaunchApp = { app ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLaunchApp(app)
                    },
                    onLongPressApp = { app ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedActionApp = app
                    },
                    onGoToNotifications = {
                        scope.launch { pagerState.animateScrollToPage(PAGE_NOTIFICATIONS) }
                    },
                    onGoToAllApps = {
                        scope.launch { pagerState.animateScrollToPage(PAGE_ALL_APPS) }
                    },
                )

                else -> CoverAllAppsPage(
                    apps = uiState.filteredAllApps,
                    favoritePackages = uiState.favoritePackageSet,
                    isLoading = uiState.isLoadingApps,
                    searchQuery = uiState.coverSearchQuery,
                    showLabels = uiState.showAppLabels,
                    iconScale = uiState.iconScale,
                    loadAppIcon = loadAppIcon,
                    onSearchQueryChange = onSearchQueryChange,
                    onLaunchApp = { app ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLaunchApp(app)
                    },
                    onLongPressApp = { app ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        selectedActionApp = app
                    },
                )
            }
        }

        HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverPageIndicatorBar(
                currentPage = pagerState.currentPage,
                unreadCount = uiState.notifications.size,
                applyNavBarInsets = applySystemInsets,
                onSelectPage = { target ->
                    scope.launch { pagerState.animateScrollToPage(target) }
                },
                modifier = Modifier.weight(1f),
            )
            if (onMinimizeToEdge != null) {
                IconButton(
                    onClick = onMinimizeToEdge,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .testTag("cover_minimize_overlay_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_minimize_cover_overlay),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    val actionApp = selectedActionApp
    if (actionApp != null) {
        val isFav = actionApp.packageName in uiState.favoritePackageSet
        ModalBottomSheet(
            onDismissRequest = { selectedActionApp = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            AppQuickActionSheet(
                app = actionApp,
                isFavorite = isFav,
                loadAppIcon = loadAppIcon,
                onOpen = {
                    selectedActionApp = null
                    onLaunchApp(actionApp)
                },
                onToggleFavorite = {
                    selectedActionApp = null
                    onToggleFavorite(actionApp)
                },
                onHide = {
                    selectedActionApp = null
                    onHideApp(actionApp)
                },
            )
        }
    }
}

@Composable
private fun CoverFavoritesPage(
    favorites: List<AppEntry>,
    isLoading: Boolean,
    showLabels: Boolean,
    showClock: Boolean,
    iconScale: IconScale,
    unreadCount: Int,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
    onGoToNotifications: () -> Unit,
    onGoToAllApps: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (showClock) {
            CompactCoverClockHeader(
                unreadCount = unreadCount,
                onNotificationsClick = onGoToNotifications,
            )
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            favorites.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.favorites_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.favorites_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onGoToAllApps,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("favorites_empty_go_all_apps_button"),
                    ) {
                        Text(text = stringResource(R.string.favorites_go_all_apps))
                    }
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("cover_favorites_grid"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = favorites, key = { it.packageName }) { app ->
                        CoverAppGridTile(
                            app = app,
                            showLabel = showLabels,
                            showFavoriteDot = false,
                            iconScale = iconScale,
                            loadAppIcon = loadAppIcon,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { onLongPressApp(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverAllAppsPage(
    apps: List<AppEntry>,
    favoritePackages: Set<String>,
    isLoading: Boolean,
    searchQuery: String,
    showLabels: Boolean,
    iconScale: IconScale,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onSearchQueryChange: (String) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onLongPressApp: (AppEntry) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Ultra-compact AMOLED search pill
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.all_apps_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cover_all_apps_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier.testTag("cover_all_apps_clear_search"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.all_apps_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            apps.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(R.string.all_apps_empty_search),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            else -> {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("cover_all_apps_grid"),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items = apps, key = { it.packageName }) { app ->
                        CoverAppGridTile(
                            app = app,
                            showLabel = showLabels,
                            showFavoriteDot = app.packageName in favoritePackages,
                            iconScale = iconScale,
                            loadAppIcon = loadAppIcon,
                            onClick = { onLaunchApp(app) },
                            onLongClick = { onLongPressApp(app) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverAppGridTile(
    app: AppEntry,
    showLabel: Boolean,
    showFavoriteDot: Boolean,
    iconScale: IconScale,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .minimumInteractiveComponentSize()
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("cover_app_tile_${app.packageName}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            AppIconView(
                packageName = app.packageName,
                label = app.label,
                sizeDp = iconScale.iconDp.dp,
                cornerDp = iconScale.tileCornerDp.dp,
                loadIcon = loadAppIcon,
            )
            if (showFavoriteDot) {
                Box(
                    modifier = Modifier
                        .padding(2.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CoverNotificationsPage(
    notifications: List<ConciseNotification>,
    isAccessEnabled: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onOpenNotification: (ConciseNotification) -> Unit,
    onDismissNotification: (String) -> Unit,
    onClearAll: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.notifications_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (isAccessEnabled && notifications.any { it.isClearable }) {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.testTag("cover_notifications_clear_all"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.notifications_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        when {
            !isAccessEnabled -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.notifications_permission_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.notifications_permission_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onOpenPermissionSettings,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.testTag("cover_enable_notification_access_button"),
                    ) {
                        Text(text = stringResource(R.string.notifications_permission_cta))
                    }
                }
            }

            notifications.isEmpty() -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.notifications_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.notifications_empty_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("cover_notifications_list"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(items = notifications, key = { it.key }) { item ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart && item.isClearable) {
                                    onDismissNotification(item.key)
                                    true
                                } else {
                                    false
                                }
                            },
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = item.isClearable,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer)
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            },
                        ) {
                            ConciseNotificationCard(
                                notification = item,
                                loadAppIcon = loadAppIcon,
                                onOpen = { onOpenNotification(item) },
                                onDismiss = { onDismissNotification(item.key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConciseNotificationCard(
    notification: ConciseNotification,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
) {
    val timeLabel = formatRelativeTime(notification.postTimeMillis)
    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cover_notification_card_${notification.packageName}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconView(
                packageName = notification.packageName,
                label = notification.appName,
                sizeDp = 34.dp,
                cornerDp = 10.dp,
                loadIcon = loadAppIcon,
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.senderTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = notification.appName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "• $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            if (notification.isClearable) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cover_notification_dismiss_${notification.key}"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_dismiss_notification),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppQuickActionSheet(
    app: AppEntry,
    isFavorite: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHide: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIconView(
                packageName = app.packageName,
                label = app.label,
                sizeDp = 40.dp,
                cornerDp = 12.dp,
                loadIcon = loadAppIcon,
            )
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        QuickActionRow(
            icon = Icons.Rounded.OpenInNew,
            label = stringResource(R.string.action_open_app),
            tint = MaterialTheme.colorScheme.primary,
            testTag = "quick_action_open",
            onClick = onOpen,
        )
        QuickActionRow(
            icon = if (isFavorite) Icons.Rounded.StarOutline else Icons.Rounded.Star,
            label = stringResource(
                if (isFavorite) R.string.action_unpin_favorite else R.string.action_pin_favorite
            ),
            tint = MaterialTheme.colorScheme.onSurface,
            testTag = "quick_action_toggle_favorite",
            onClick = onToggleFavorite,
        )
        QuickActionRow(
            icon = Icons.Rounded.VisibilityOff,
            label = stringResource(R.string.action_hide_app),
            tint = MaterialTheme.colorScheme.error,
            testTag = "quick_action_hide",
            onClick = onHide,
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun QuickActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = tint,
            )
        }
    }
}

@Composable
private fun formatRelativeTime(postTimeMillis: Long): String {
    val diffMs = (System.currentTimeMillis() - postTimeMillis).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    return when {
        minutes < 1L -> stringResource(R.string.notifications_just_now)
        minutes < 60L -> stringResource(R.string.notifications_minutes_ago, minutes.toInt())
        minutes < 1_440L -> stringResource(R.string.notifications_hours_ago, (minutes / 60L).toInt())
        else -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(postTimeMillis))
    }
}
