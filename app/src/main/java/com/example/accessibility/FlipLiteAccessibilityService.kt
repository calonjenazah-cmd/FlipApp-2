package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.R
import com.example.data.AppEntry
import com.example.data.FlipLiteUiState
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherPrefs
import com.example.data.LauncherPrefsStore
import com.example.notifications.NotificationRepository
import com.example.ui.cover.CoverScreenLauncher
import com.example.ui.theme.FlipLiteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlipLiteAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var displayManager: DisplayManager
    private lateinit var appsRepo: InstalledAppsRepository
    private lateinit var prefsStore: LauncherPrefsStore

    private val installedAppsFlow = MutableStateFlow<List<AppEntry>>(emptyList())
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val searchQueryFlow = MutableStateFlow("")
    private val isExpandedFlow = MutableStateFlow(false)
    private val latestPrefsFlow = MutableStateFlow(LauncherPrefs())

    private lateinit var overlayUiState: StateFlow<FlipLiteUiState>

    private var overlayWindowManager: WindowManager? = null
    private var overlayComposeView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var attachedDisplayId: Int = Display.INVALID_DISPLAY
    private var lastDisplayWasOn: Boolean = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = syncCoverDisplayOverlay()
        override fun onDisplayRemoved(displayId: Int) = syncCoverDisplayOverlay()
        override fun onDisplayChanged(displayId: Int) = syncCoverDisplayOverlay()
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadApps()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        displayManager = getSystemService(DisplayManager::class.java)
        appsRepo = InstalledAppsRepository(applicationContext)
        prefsStore = LauncherPrefsStore(applicationContext)

        overlayUiState = combine(
            installedAppsFlow,
            isLoadingAppsFlow,
            prefsStore.prefsFlow,
            NotificationRepository.notifications,
            searchQueryFlow,
        ) { installed, loading, prefs, notifications, query ->
            val byPackage = installed.associateBy { it.packageName }
            val hidden = prefs.hiddenPackages
            val favorites = prefs.favoritePackages
                .mapNotNull { byPackage[it] }
                .filterNot { it.packageName in hidden }
            val visibleAll = installed.filterNot { it.packageName in hidden }
            val trimmed = query.trim()
            val filtered = if (trimmed.isEmpty()) {
                visibleAll
            } else {
                visibleAll.filter { it.label.contains(trimmed, ignoreCase = true) }
            }

            FlipLiteUiState(
                isLoadingApps = loading,
                allInstalledApps = installed,
                visibleAllApps = visibleAll,
                filteredAllApps = filtered,
                favoriteApps = favorites,
                hiddenPackages = hidden,
                favoritePackageSet = favorites.mapTo(HashSet()) { it.packageName },
                notifications = notifications,
                isNotificationAccessEnabled = appsRepo.isNotificationAccessEnabled(),
                isNotificationServiceConnected = NotificationRepository.isConnected.value,
                isAccessibilityEnabled = true,
                isAccessibilityServiceRunning = true,
                coverOverlayEnabled = prefs.coverOverlayEnabled,
                autoExpandOnWake = prefs.autoExpandOnWake,
                edgeHandleOnRight = prefs.edgeHandleOnRight,
                showAppLabels = prefs.showAppLabels,
                showCompactClock = prefs.showCompactClock,
                iconScale = prefs.iconScale,
                coverSearchQuery = query,
            )
        }.stateIn(
            scope = serviceScope,
            started = SharingStarted.Eagerly,
            initialValue = FlipLiteUiState(),
        )

        CoverServiceState.setRunning(true)
        displayManager.registerDisplayListener(displayListener, mainHandler)
        registerPackageBroadcasts()
        loadApps()

        // React to preference changes (enable/disable overlay, edge side, etc.)
        serviceScope.launch {
            prefsStore.prefsFlow.collect { prefs ->
                val sideChanged = latestPrefsFlow.value.edgeHandleOnRight != prefs.edgeHandleOnRight
                val enabledChanged = latestPrefsFlow.value.coverOverlayEnabled != prefs.coverOverlayEnabled
                latestPrefsFlow.value = prefs
                if (enabledChanged || sideChanged) {
                    syncCoverDisplayOverlay()
                }
            }
        }

        // React to expand/collapse transitions
        serviceScope.launch {
            isExpandedFlow.collect {
                updateAttachedWindowLayout()
            }
        }

        syncCoverDisplayOverlay()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Lightweight reaction: if user switched to another app on cover screen while expanded,
        // keep overlay collapsed so the target app is never obstructed.
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            if (isExpandedFlow.value &&
                pkg != packageName &&
                !pkg.startsWith("com.android.systemui") &&
                !pkg.startsWith("com.oplus.subdisplay") &&
                !pkg.startsWith("com.android.launcher") &&
                !pkg.startsWith("com.oppo.launcher")
            ) {
                isExpandedFlow.value = false
            }
        }
    }

    override fun onInterrupt() {
        // No-op: zero continuous audio/feedback resources held
    }

    override fun onDestroy() {
        CoverServiceState.setRunning(false)
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
        runCatching { unregisterReceiver(packageReceiver) }
        detachOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun loadApps() {
        serviceScope.launch {
            isLoadingAppsFlow.value = true
            val loaded = appsRepo.loadLaunchableApps()
            installedAppsFlow.value = loaded
            val prefs = prefsStore.prefsFlow.first()
            if (!prefs.hasInitializedDefaults && loaded.isNotEmpty()) {
                prefsStore.initializeDefaultFavoritesIfNeeded(
                    appsRepo.pickInitialDefaultFavorites(loaded)
                )
            }
            isLoadingAppsFlow.value = false
        }
    }

    private fun syncCoverDisplayOverlay() {
        val prefs = latestPrefsFlow.value
        if (!prefs.coverOverlayEnabled) {
            CoverServiceState.updateDisplaySummary(null)
            detachOverlay()
            lastDisplayWasOn = false
            return
        }

        val coverDisplay = findActiveCoverDisplay()
        if (coverDisplay == null) {
            CoverServiceState.updateDisplaySummary(null)
            detachOverlay()
            lastDisplayWasOn = false
            return
        }

        val displayCtx = createDisplayContext(coverDisplay)
        val dm = displayCtx.resources.displayMetrics
        CoverServiceState.updateDisplaySummary(
            "Display #${coverDisplay.displayId} • ${dm.widthPixels}×${dm.heightPixels}"
        )

        val displayIsOn = coverDisplay.state == Display.STATE_ON
        val justWokeUp = displayIsOn && !lastDisplayWasOn
        lastDisplayWasOn = displayIsOn

        if (attachedDisplayId != coverDisplay.displayId || overlayComposeView == null) {
            detachOverlay()
            if (justWokeUp && prefs.autoExpandOnWake) {
                isExpandedFlow.value = true
            } else if (!displayIsOn) {
                isExpandedFlow.value = false
            }
            attachOverlay(coverDisplay)
        } else {
            if (justWokeUp && prefs.autoExpandOnWake) {
                isExpandedFlow.value = true
            } else if (!displayIsOn) {
                isExpandedFlow.value = false
            }
            updateAttachedWindowLayout()
        }
    }

    private fun findActiveCoverDisplay(): Display? {
        val displays = runCatching { displayManager.displays }.getOrNull() ?: return null

        // 1. Primary path for Oppo Find N3 Flip: non-default built-in cover display currently active
        val secondaryDisplay = displays.firstOrNull { d ->
            d.displayId != Display.DEFAULT_DISPLAY &&
                d.state != Display.STATE_OFF &&
                (d.flags and Display.FLAG_PRESENTATION) == 0
        }
        if (secondaryDisplay != null) return secondaryDisplay

        // 2. Fallback path: ColorOS builds where folded cover screen reconfigures DEFAULT_DISPLAY
        val defaultDisplay = displays.firstOrNull { it.displayId == Display.DEFAULT_DISPLAY }
        if (defaultDisplay != null && defaultDisplay.state != Display.STATE_OFF) {
            val metrics = createDisplayContext(defaultDisplay).resources.displayMetrics
            if (metrics.density > 0f) {
                val widthDp = metrics.widthPixels / metrics.density
                val heightDp = metrics.heightPixels / metrics.density
                val minSide = minOf(widthDp, heightDp)
                val maxSide = maxOf(widthDp, heightDp)
                if (minSide <= 340f && maxSide <= 680f) {
                    return defaultDisplay
                }
            }
        }
        return null
    }

    private fun attachOverlay(coverDisplay: Display) {
        val windowContext: Context = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                createWindowContext(
                    coverDisplay,
                    WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    null,
                )
            } else {
                createDisplayContext(coverDisplay)
            }
        }.getOrElse {
            createDisplayContext(coverDisplay)
        }

        val wm = windowContext.getSystemService(WindowManager::class.java) ?: return
        val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
        val targetDisplayId = coverDisplay.displayId

        val composeView = ComposeView(windowContext).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)

            setContent {
                FlipLiteTheme {
                    val uiState by overlayUiState.collectAsStateWithLifecycle()
                    val expanded by isExpandedFlow.collectAsStateWithLifecycle()

                    if (expanded) {
                        CoverScreenLauncher(
                            uiState = uiState,
                            applySystemInsets = true,
                            loadAppIcon = appsRepo::loadAppIcon,
                            onLaunchApp = { app ->
                                isExpandedFlow.value = false
                                searchQueryFlow.value = ""
                                appsRepo.launchApp(
                                    context = windowContext,
                                    packageName = app.packageName,
                                    targetDisplayId = targetDisplayId,
                                    activityName = app.activityName,
                                )
                            },
                            onOpenNotification = { notif ->
                                isExpandedFlow.value = false
                                appsRepo.openNotificationIntent(
                                    context = windowContext,
                                    notification = notif,
                                    targetDisplayId = targetDisplayId,
                                )
                            },
                            onDismissNotification = NotificationRepository::dismiss,
                            onClearAllNotifications = NotificationRepository::clearAll,
                            onOpenNotificationSettings = {
                                isExpandedFlow.value = false
                                appsRepo.openNotificationListenerSettings(windowContext)
                            },
                            onToggleFavorite = { app ->
                                serviceScope.launch { prefsStore.toggleFavorite(app.packageName) }
                            },
                            onHideApp = { app ->
                                serviceScope.launch { prefsStore.toggleHidden(app.packageName) }
                            },
                            onSearchQueryChange = { query -> searchQueryFlow.value = query },
                            onMinimizeToEdge = {
                                searchQueryFlow.value = ""
                                isExpandedFlow.value = false
                            },
                        )
                    } else {
                        CoverEdgeHandlePill(
                            onRightEdge = uiState.edgeHandleOnRight,
                            hasNotifications = uiState.notifications.isNotEmpty(),
                            onExpand = { isExpandedFlow.value = true },
                        )
                    }
                }
            }
        }

        val params = buildLayoutParams(
            expanded = isExpandedFlow.value,
            onRightEdge = latestPrefsFlow.value.edgeHandleOnRight,
            density = windowContext.resources.displayMetrics.density,
        )

        val added = runCatching {
            wm.addView(composeView, params)
            true
        }.getOrDefault(false)

        if (added) {
            overlayWindowManager = wm
            overlayComposeView = composeView
            overlayLifecycleOwner = lifecycleOwner
            attachedDisplayId = targetDisplayId
        } else {
            lifecycleOwner.onDestroy()
        }
    }

    private fun updateAttachedWindowLayout() {
        val wm = overlayWindowManager ?: return
        val view = overlayComposeView ?: return
        val density = view.resources.displayMetrics.density
        val params = buildLayoutParams(
            expanded = isExpandedFlow.value,
            onRightEdge = latestPrefsFlow.value.edgeHandleOnRight,
            density = density,
        )
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun buildLayoutParams(
        expanded: Boolean,
        onRightEdge: Boolean,
        density: Float,
    ): WindowManager.LayoutParams {
        val type = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        return if (expanded) {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                type,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        } else {
            val widthPx = (24f * density).toInt().coerceAtLeast(36)
            val heightPx = (88f * density).toInt().coerceAtLeast(120)
            WindowManager.LayoutParams(
                widthPx,
                heightPx,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = (if (onRightEdge) Gravity.END else Gravity.START) or Gravity.CENTER_VERTICAL
            }
        }
    }

    private fun detachOverlay() {
        val wm = overlayWindowManager
        val view = overlayComposeView
        if (wm != null && view != null) {
            runCatching { wm.removeViewImmediate(view) }
        }
        overlayLifecycleOwner?.onDestroy()
        overlayWindowManager = null
        overlayComposeView = null
        overlayLifecycleOwner = null
        attachedDisplayId = Display.INVALID_DISPLAY
    }

    private fun registerPackageBroadcasts() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageReceiver, filter)
        }
    }
}

@Composable
private fun CoverEdgeHandlePill(
    onRightEdge: Boolean,
    hasNotifications: Boolean,
    onExpand: () -> Unit,
) {
    val openCd = stringResource(R.string.cd_open_cover_overlay)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .semantics { contentDescription = openCd }
            .pointerInput(onRightEdge) {
                var accumulated = 0f
                detectHorizontalDragGestures(
                    onDragStart = { accumulated = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        accumulated += dragAmount
                        val triggered = if (onRightEdge) accumulated < -18f else accumulated > 18f
                        if (triggered) {
                            onExpand()
                            accumulated = 0f
                        }
                    },
                )
            }
            .clickable(onClick = onExpand)
            .padding(horizontal = 3.dp),
        contentAlignment = if (onRightEdge) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(64.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (hasNotifications) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.92f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.58f)
                    }
                ),
        )
    }
}
