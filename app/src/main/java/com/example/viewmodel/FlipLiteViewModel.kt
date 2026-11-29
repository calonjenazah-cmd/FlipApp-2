package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.accessibility.CoverDiagnostics
import com.example.accessibility.CoverServiceState
import com.example.data.AppEntry
import com.example.data.ConciseNotification
import com.example.data.FlipLiteUiState
import com.example.data.IconScale
import com.example.data.InstalledAppsRepository
import com.example.data.LauncherPrefs
import com.example.data.LauncherPrefsStore
import com.example.notifications.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FlipLiteViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    private val appsRepo = InstalledAppsRepository(appContext)
    private val prefsStore = LauncherPrefsStore(appContext)

    private val installedAppsFlow = MutableStateFlow<List<AppEntry>>(emptyList())
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val coverSearchQueryFlow = MutableStateFlow("")
    private val setupSearchQueryFlow = MutableStateFlow("")
    private val coverPreviewModeFlow = MutableStateFlow(false)
    private val notificationAccessEnabledFlow = MutableStateFlow(appsRepo.isNotificationAccessEnabled())
    private val accessibilityEnabledFlow = MutableStateFlow(appsRepo.isAccessibilityServiceEnabled())
    private val canDrawOverlaysFlow = MutableStateFlow(appsRepo.canDrawOverlays())
    private val feedbackMessageFlow = MutableStateFlow<String?>(null)

    private val baseDataFlow = combine(
        installedAppsFlow,
        isLoadingAppsFlow,
        prefsStore.prefsFlow,
        NotificationRepository.notifications,
        NotificationRepository.isConnected,
    ) { installed, loading, prefs, notifications, connected ->
        BaseSnapshot(installed, loading, prefs, notifications, connected)
    }

    private val interactionFlow = combine(
        coverSearchQueryFlow,
        setupSearchQueryFlow,
        coverPreviewModeFlow,
        notificationAccessEnabledFlow,
        feedbackMessageFlow,
    ) { coverQuery, setupQuery, previewMode, notifAccess, feedback ->
        InteractionSnapshot(coverQuery, setupQuery, previewMode, notifAccess, feedback)
    }

    private val accessibilityFlow = combine(
        accessibilityEnabledFlow,
        canDrawOverlaysFlow,
        CoverServiceState.diagnostics,
    ) { enabled, canDraw, diagnostics ->
        AccessibilitySnapshot(enabled, canDraw, diagnostics)
    }

    val uiState: StateFlow<FlipLiteUiState> = combine(
        baseDataFlow,
        interactionFlow,
        accessibilityFlow,
    ) { base, ui, a11y ->
        val byPackage = base.installed.associateBy { it.packageName }
        val hiddenSet = base.prefs.hiddenPackages

        val favoriteApps = base.prefs.favoritePackages
            .mapNotNull { pkg -> byPackage[pkg] }
            .filterNot { it.packageName in hiddenSet }

        val visibleAll = base.installed.filterNot { it.packageName in hiddenSet }

        val trimmedCoverQuery = ui.coverQuery.trim()
        val filteredAll = if (trimmedCoverQuery.isEmpty()) {
            visibleAll
        } else {
            visibleAll.filter {
                it.label.contains(trimmedCoverQuery, ignoreCase = true)
            }
        }

        val trimmedSetupQuery = ui.setupQuery.trim()
        val setupFiltered = if (trimmedSetupQuery.isEmpty()) {
            base.installed
        } else {
            base.installed.filter {
                it.label.contains(trimmedSetupQuery, ignoreCase = true) ||
                    it.packageName.contains(trimmedSetupQuery, ignoreCase = true)
            }
        }

        FlipLiteUiState(
            isLoadingApps = base.loading,
            allInstalledApps = base.installed,
            visibleAllApps = visibleAll,
            filteredAllApps = filteredAll,
            favoriteApps = favoriteApps,
            setupFilteredApps = setupFiltered,
            hiddenPackages = hiddenSet,
            favoritePackageSet = favoriteApps.mapTo(HashSet()) { it.packageName },
            notifications = base.notifications,
            isNotificationAccessEnabled = ui.notifAccess,
            isNotificationServiceConnected = base.connected,
            isAccessibilityEnabled = a11y.enabled || a11y.diagnostics.isRunning,
            isAccessibilityServiceRunning = a11y.diagnostics.isRunning,
            canDrawOverlays = a11y.canDrawOverlays,
            detectedCoverDisplaySummary = a11y.diagnostics.detectedDisplaySummary,
            lastCoverAttachStatus = a11y.diagnostics.lastAttachStatus,
            displaysSnapshot = a11y.diagnostics.displaysSnapshot,
            lastHingeAngle = a11y.diagnostics.hingeAngle,
            coverOverlayEnabled = base.prefs.coverOverlayEnabled,
            autoExpandOnWake = base.prefs.autoExpandOnWake,
            edgeHandleOnRight = base.prefs.edgeHandleOnRight,
            showAppLabels = base.prefs.showAppLabels,
            showCompactClock = base.prefs.showCompactClock,
            iconScale = base.prefs.iconScale,
            coverSearchQuery = ui.coverQuery,
            setupSearchQuery = ui.setupQuery,
            isCoverPreviewMode = ui.previewMode,
            feedbackMessage = ui.feedback,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FlipLiteUiState(),
    )

    init {
        refreshInstalledApps()
    }

    fun refreshInstalledApps() {
        viewModelScope.launch {
            isLoadingAppsFlow.value = true
            val loaded = appsRepo.loadLaunchableApps()
            installedAppsFlow.value = loaded

            val currentPrefs = prefsStore.prefsFlow.first()
            if (!currentPrefs.hasInitializedDefaults && loaded.isNotEmpty()) {
                val defaults = appsRepo.pickInitialDefaultFavorites(loaded)
                prefsStore.initializeDefaultFavoritesIfNeeded(defaults)
            }
            isLoadingAppsFlow.value = false
        }
    }

    fun refreshSystemPermissions() {
        notificationAccessEnabledFlow.value = appsRepo.isNotificationAccessEnabled()
        accessibilityEnabledFlow.value = appsRepo.isAccessibilityServiceEnabled()
        canDrawOverlaysFlow.value = appsRepo.canDrawOverlays()
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? = appsRepo.loadAppIcon(packageName)

    fun launchApp(context: Context, app: AppEntry, targetDisplayId: Int) {
        val launched = appsRepo.launchApp(
            context = context,
            packageName = app.packageName,
            targetDisplayId = targetDisplayId,
            activityName = app.activityName,
        )
        if (!launched) {
            feedbackMessageFlow.value = appContext.getString(R.string.msg_launch_failed, app.label)
        }
    }

    fun openNotification(context: Context, notification: ConciseNotification, targetDisplayId: Int) {
        val opened = appsRepo.openNotificationIntent(context, notification, targetDisplayId)
        if (!opened) {
            feedbackMessageFlow.value =
                appContext.getString(R.string.msg_launch_failed, notification.appName)
        }
    }

    fun dismissNotification(key: String) {
        NotificationRepository.dismiss(key)
    }

    fun clearAllNotifications() {
        NotificationRepository.clearAll()
    }

    fun toggleFavorite(app: AppEntry, showFeedback: Boolean = false) {
        viewModelScope.launch {
            val currentlyFav = uiState.value.favoritePackageSet.contains(app.packageName)
            prefsStore.toggleFavorite(app.packageName)
            if (showFeedback) {
                feedbackMessageFlow.value = if (currentlyFav) {
                    appContext.getString(R.string.msg_unpinned_favorite, app.label)
                } else {
                    appContext.getString(R.string.msg_pinned_favorite, app.label)
                }
            }
        }
    }

    fun moveFavorite(packageName: String, delta: Int) {
        viewModelScope.launch {
            prefsStore.moveFavorite(packageName, delta)
        }
    }

    fun toggleHidden(app: AppEntry, showFeedback: Boolean = false) {
        viewModelScope.launch {
            val willHide = !uiState.value.hiddenPackages.contains(app.packageName)
            prefsStore.toggleHidden(app.packageName)
            if (showFeedback && willHide) {
                feedbackMessageFlow.value = appContext.getString(R.string.msg_app_hidden, app.label)
            }
        }
    }

    fun setShowAppLabels(show: Boolean) {
        viewModelScope.launch { prefsStore.setShowAppLabels(show) }
    }

    fun setShowCompactClock(show: Boolean) {
        viewModelScope.launch { prefsStore.setShowCompactClock(show) }
    }

    fun setIconScale(scale: IconScale) {
        viewModelScope.launch { prefsStore.setIconScale(scale) }
    }

    fun setCoverOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setCoverOverlayEnabled(enabled) }
    }

    fun setAutoExpandOnWake(enabled: Boolean) {
        viewModelScope.launch { prefsStore.setAutoExpandOnWake(enabled) }
    }

    fun setEdgeHandleOnRight(onRight: Boolean) {
        viewModelScope.launch { prefsStore.setEdgeHandleOnRight(onRight) }
    }

    fun updateCoverSearch(query: String) {
        coverSearchQueryFlow.value = query
    }

    fun updateSetupSearch(query: String) {
        setupSearchQueryFlow.value = query
    }

    fun setCoverPreviewMode(enabled: Boolean) {
        coverPreviewModeFlow.value = enabled
    }

    fun openNotificationSettings(context: Context) {
        appsRepo.openNotificationListenerSettings(context)
    }

    fun openAccessibilitySettings(context: Context) {
        appsRepo.openAccessibilitySettings(context)
    }

    fun openAppDetailsSettings(context: Context) {
        appsRepo.openAppDetailsSettings(context)
    }

    fun openOverlayPermissionSettings(context: Context) {
        appsRepo.openOverlayPermissionSettings(context)
    }

    fun openOppoMiniAppsSettings(context: Context) {
        val opened = appsRepo.openOppoMiniAppsSettings(context)
        if (!opened) {
            feedbackMessageFlow.value = appContext.getString(R.string.msg_settings_unavailable)
        }
    }

    fun clearFeedback() {
        feedbackMessageFlow.value = null
    }

    private data class BaseSnapshot(
        val installed: List<AppEntry>,
        val loading: Boolean,
        val prefs: LauncherPrefs,
        val notifications: List<ConciseNotification>,
        val connected: Boolean,
    )

    private data class InteractionSnapshot(
        val coverQuery: String,
        val setupQuery: String,
        val previewMode: Boolean,
        val notifAccess: Boolean,
        val feedback: String?,
    )

    private data class AccessibilitySnapshot(
        val enabled: Boolean,
        val canDrawOverlays: Boolean,
        val diagnostics: CoverDiagnostics,
    )
}
