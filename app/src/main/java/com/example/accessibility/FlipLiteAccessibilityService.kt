package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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

class FlipLiteAccessibilityService : AccessibilityService(), SensorEventListener {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var displayManager: DisplayManager
    private lateinit var appsRepo: InstalledAppsRepository
    private lateinit var prefsStore: LauncherPrefsStore
    private var sensorManager: SensorManager? = null
    private var hingeSensor: Sensor? = null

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
    private var attachedWindowType: Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
    private var lastDisplayWasOn: Boolean = false
    private var isHingeClosed: Boolean = false

    private val delayedSyncRunnable = Runnable { syncCoverDisplayOverlay(forceExpandIfWake = true) }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = scheduleSyncWithRetries()
        override fun onDisplayRemoved(displayId: Int) = syncCoverDisplayOverlay()
        override fun onDisplayChanged(displayId: Int) = syncCoverDisplayOverlay()
    }

    private val systemEventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_PACKAGE_ADDED,
                Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_REPLACED -> loadApps()

                Intent.ACTION_SCREEN_ON,
                Intent.ACTION_USER_PRESENT -> scheduleSyncWithRetries()

                Intent.ACTION_SCREEN_OFF -> {
                    lastDisplayWasOn = false
                    syncCoverDisplayOverlay()
                }
            }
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
                canDrawOverlays = Settings.canDrawOverlays(applicationContext),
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
        registerHingeSensor()
        registerSystemBroadcasts()
        loadApps()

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

        serviceScope.launch {
            isExpandedFlow.collect {
                updateAttachedWindowLayout()
            }
        }

        // Post slightly after onServiceConnected so Android window tokens are settled
        mainHandler.postDelayed({ syncCoverDisplayOverlay() }, 250L)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Keep event path ultra-lightweight. Re-check display when window changes while folded
        // (ColorOS may not emit onDisplayChanged on every cover wake).
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (isHingeClosed && overlayComposeView == null) {
                syncCoverDisplayOverlay(forceExpandIfWake = true)
            }
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val angle = event?.values?.firstOrNull() ?: return
        CoverServiceState.updateHingeAngle(angle)
        val nowClosed = angle <= HINGE_CLOSED_DEGREES
        val nowOpened = angle >= HINGE_OPEN_DEGREES

        if (nowClosed && !isHingeClosed) {
            isHingeClosed = true
            scheduleSyncWithRetries()
        } else if (nowOpened && isHingeClosed) {
            isHingeClosed = false
            lastDisplayWasOn = false
            syncCoverDisplayOverlay()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        CoverServiceState.setRunning(false)
        runCatching { displayManager.unregisterDisplayListener(displayListener) }
        runCatching { sensorManager?.unregisterListener(this) }
        runCatching { unregisterReceiver(systemEventReceiver) }
        detachOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun registerHingeSensor() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = getSystemService(SensorManager::class.java)
            val sensor = sm?.getDefaultSensor(Sensor.TYPE_HINGE_ANGLE)
            if (sm != null && sensor != null) {
                sensorManager = sm
                hingeSensor = sensor
                sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
    }

    private fun scheduleSyncWithRetries() {
        syncCoverDisplayOverlay(forceExpandIfWake = true)
        mainHandler.removeCallbacks(delayedSyncRunnable)
        // ColorOS takes ~300-850ms after hinge snaps shut to power up the cover display
        mainHandler.postDelayed(delayedSyncRunnable, 350L)
        mainHandler.postDelayed(delayedSyncRunnable, 900L)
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

    private fun queryAllCandidateDisplays(): List<Display> {
        val map = LinkedHashMap<Int, Display>()
        // 1. Include disabled/cover displays on ColorOS / foldables
        runCatching {
            displayManager.getDisplays(DISPLAY_CATEGORY_ALL_INCLUDING_DISABLED)
        }.getOrNull()?.forEach { map[it.displayId] = it }

        // 2. Standard active displays
        runCatching {
            displayManager.displays
        }.getOrNull()?.forEach { map[it.displayId] = it }

        // 3. Explicit probe for Display #1 (common cover display ID on Oppo Find N3 Flip)
        runCatching {
            displayManager.getDisplay(1)
        }.getOrNull()?.let { map[it.displayId] = it }

        return map.values.toList()
    }

    private fun findActiveCoverDisplay(allDisplays: List<Display>): Display? {
        // Priority 1: Non-default built-in cover display (do NOT exclude FLAG_PRESENTATION!)
        val secondaryCandidates = allDisplays.filter { d ->
            d.displayId != Display.DEFAULT_DISPLAY &&
                !isExternalCastDisplay(d)
        }
        val activeSecondary = secondaryCandidates.firstOrNull { d ->
            d.state == Display.STATE_ON ||
                d.state == Display.STATE_DOZE ||
                d.state == Display.STATE_DOZE_SUSPEND ||
                (isHingeClosed && d.state != Display.STATE_OFF)
        }
        if (activeSecondary != null) return activeSecondary

        // If hinge is physically closed and we have a secondary display even while transitioning
        if (isHingeClosed && secondaryCandidates.isNotEmpty()) {
            val defaultOff = allDisplays.firstOrNull { it.displayId == Display.DEFAULT_DISPLAY }
                ?.state == Display.STATE_OFF
            if (defaultOff) return secondaryCandidates.first()
        }

        // Priority 2: ColorOS 17 builds that reconfigure DEFAULT_DISPLAY to cover dimensions when folded
        val defaultDisplay = allDisplays.firstOrNull { it.displayId == Display.DEFAULT_DISPLAY }
        if (defaultDisplay != null && defaultDisplay.state != Display.STATE_OFF) {
            val metrics = createDisplayContext(defaultDisplay).resources.displayMetrics
            if (metrics.density > 0f) {
                val widthDp = metrics.widthPixels / metrics.density
                val heightDp = metrics.heightPixels / metrics.density
                val minSide = minOf(widthDp, heightDp)
                val maxSide = maxOf(widthDp, heightDp)
                if (minSide <= 360f && maxSide <= 720f) {
                    return defaultDisplay
                }
            }
            // If hinge sensor explicitly confirms phone is closed while DEFAULT_DISPLAY is ON
            if (isHingeClosed && secondaryCandidates.isEmpty()) {
                return defaultDisplay
            }
        }
        return null
    }

    private fun isExternalCastDisplay(display: Display): Boolean {
        val nameLower = display.name?.lowercase().orEmpty()
        return nameLower.contains("wifi") ||
            nameLower.contains("cast") ||
            nameLower.contains("virtual") ||
            nameLower.contains("hdmi") ||
            nameLower.contains("scrcpy")
    }

    private fun formatDisplaysSnapshot(displays: List<Display>): String {
        if (displays.isEmpty()) return "Tidak ada display terdeteksi"
        return displays.joinToString(" | ") { d ->
            val dm = runCatching { createDisplayContext(d).resources.displayMetrics }.getOrNull()
            val dims = if (dm != null) "${dm.widthPixels}×${dm.heightPixels}" else "?"
            val stateName = when (d.state) {
                Display.STATE_ON -> "ON"
                Display.STATE_OFF -> "OFF"
                Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> "DOZE"
                else -> "S${d.state}"
            }
            "D#${d.displayId}($dims,$stateName)"
        }
    }

    private fun syncCoverDisplayOverlay(forceExpandIfWake: Boolean = false) {
        val allDisplays = queryAllCandidateDisplays()
        val snapshot = formatDisplaysSnapshot(allDisplays)

        val prefs = latestPrefsFlow.value
        if (!prefs.coverOverlayEnabled) {
            CoverServiceState.updateDisplaySnapshot(null, snapshot)
            CoverServiceState.updateAttachStatus("Dinonaktifkan di pengaturan")
            detachOverlay()
            lastDisplayWasOn = false
            return
        }

        val coverDisplay = findActiveCoverDisplay(allDisplays)
        if (coverDisplay == null) {
            CoverServiceState.updateDisplaySnapshot(null, snapshot)
            detachOverlay()
            lastDisplayWasOn = false
            return
        }

        val dm = runCatching { createDisplayContext(coverDisplay).resources.displayMetrics }.getOrNull()
        val summary = if (dm != null) {
            "Display #${coverDisplay.displayId} • ${dm.widthPixels}×${dm.heightPixels}"
        } else {
            "Display #${coverDisplay.displayId}"
        }
        CoverServiceState.updateDisplaySnapshot(summary, snapshot)

        val displayIsOn = coverDisplay.state == Display.STATE_ON ||
            (isHingeClosed && coverDisplay.state != Display.STATE_OFF)
        val justWokeUp = displayIsOn && (!lastDisplayWasOn || forceExpandIfWake)
        lastDisplayWasOn = displayIsOn

        if (attachedDisplayId != coverDisplay.displayId || overlayComposeView == null) {
            detachOverlay()
            isExpandedFlow.value = displayIsOn && prefs.autoExpandOnWake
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

    private fun attachOverlay(coverDisplay: Display) {
        val targetDisplayId = coverDisplay.displayId
        val canDraw = Settings.canDrawOverlays(applicationContext)

        // Build ordered attach strategies:
        // 1. TYPE_APPLICATION_OVERLAY (most reliable on Android 14-17 / ColorOS 17 secondary displays!)
        // 2. TYPE_ACCESSIBILITY_OVERLAY via createDisplayContext
        // 3. TYPE_ACCESSIBILITY_OVERLAY via createWindowContext
        val strategies = buildList {
            if (canDraw) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    add(
                        AttachStrategy(
                            label = "OverlayWindowCtx",
                            windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            contextProvider = {
                                createWindowContext(
                                    coverDisplay,
                                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                                    null,
                                )
                            },
                        )
                    )
                }
                add(
                    AttachStrategy(
                        label = "OverlayDisplayCtx",
                        windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        contextProvider = { createDisplayContext(coverDisplay) },
                    )
                )
            }
            add(
                AttachStrategy(
                    label = "A11yDisplayCtx",
                    windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                    contextProvider = { createDisplayContext(coverDisplay) },
                )
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(
                    AttachStrategy(
                        label = "A11yWindowCtx",
                        windowType = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                        contextProvider = {
                            createWindowContext(
                                coverDisplay,
                                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                                null,
                            )
                        },
                    )
                )
            }
        }

        val errors = mutableListOf<String>()

        for (strategy in strategies) {
            val ctx = runCatching { strategy.contextProvider() }.getOrElse { e ->
                errors.add("${strategy.label}:ctx=${e.javaClass.simpleName}")
                continue
            }
            val wm = ctx.getSystemService(WindowManager::class.java)
            if (wm == null) {
                errors.add("${strategy.label}:wm=null")
                continue
            }

            val lifecycleOwner = OverlayLifecycleOwner().apply { onCreate() }
            val composeView = createOverlayComposeView(ctx, lifecycleOwner, targetDisplayId)
            val params = buildLayoutParams(
                windowType = strategy.windowType,
                expanded = isExpandedFlow.value,
                onRightEdge = latestPrefsFlow.value.edgeHandleOnRight,
                density = ctx.resources.displayMetrics.density,
            )

            val result = runCatching { wm.addView(composeView, params) }
            if (result.isSuccess) {
                overlayWindowManager = wm
                overlayComposeView = composeView
                overlayLifecycleOwner = lifecycleOwner
                attachedDisplayId = targetDisplayId
                attachedWindowType = strategy.windowType
                CoverServiceState.updateAttachStatus(
                    "Aktif di Display #$targetDisplayId (${strategy.label})"
                )
                return
            } else {
                lifecycleOwner.onDestroy()
                val err = result.exceptionOrNull()
                errors.add("${strategy.label}:${err?.javaClass?.simpleName}")
            }
        }

        val hint = if (!canDraw) " (Aktifkan Izin Tampil di Atas App)" else ""
        CoverServiceState.updateAttachStatus(
            "Gagal pasang D#$targetDisplayId$hint: ${errors.joinToString(", ")}"
        )
    }

    private fun createOverlayComposeView(
        windowContext: Context,
        lifecycleOwner: OverlayLifecycleOwner,
        targetDisplayId: Int,
    ): ComposeView {
        return ComposeView(windowContext).apply {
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
    }

    private fun updateAttachedWindowLayout() {
        val wm = overlayWindowManager ?: return
        val view = overlayComposeView ?: return
        val density = view.resources.displayMetrics.density
        val params = buildLayoutParams(
            windowType = attachedWindowType,
            expanded = isExpandedFlow.value,
            onRightEdge = latestPrefsFlow.value.edgeHandleOnRight,
            density = density,
        )
        runCatching { wm.updateViewLayout(view, params) }
    }

    @Suppress("DEPRECATION")
    private fun buildLayoutParams(
        windowType: Int,
        expanded: Boolean,
        onRightEdge: Boolean,
        density: Float,
    ): WindowManager.LayoutParams {
        val baseFlags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED

        return if (expanded) {
            WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowType,
                baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT,
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        } else {
            val widthPx = (28f * density).toInt().coerceAtLeast(44)
            val heightPx = (96f * density).toInt().coerceAtLeast(136)
            WindowManager.LayoutParams(
                widthPx,
                heightPx,
                windowType,
                baseFlags or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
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

    private fun registerSystemBroadcasts() {
        val pkgFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val screenFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(systemEventReceiver, pkgFilter, RECEIVER_NOT_EXPORTED)
            registerReceiver(systemEventReceiver, screenFilter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(systemEventReceiver, pkgFilter)
            registerReceiver(systemEventReceiver, screenFilter)
        }
    }

    private data class AttachStrategy(
        val label: String,
        val windowType: Int,
        val contextProvider: () -> Context,
    )

    companion object {
        private const val DISPLAY_CATEGORY_ALL_INCLUDING_DISABLED =
            "android.hardware.display.category.ALL_INCLUDING_DISABLED"
        private const val HINGE_CLOSED_DEGREES = 22f
        private const val HINGE_OPEN_DEGREES = 40f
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
                        val triggered = if (onRightEdge) accumulated < -16f else accumulated > 16f
                        if (triggered) {
                            onExpand()
                            accumulated = 0f
                        }
                    },
                )
            }
            .clickable(onClick = onExpand)
            .padding(horizontal = 4.dp),
        contentAlignment = if (onRightEdge) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(72.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (hasNotifications) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.95f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                    }
                ),
        )
    }
}
