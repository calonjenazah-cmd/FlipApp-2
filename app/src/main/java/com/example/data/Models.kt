package com.example.data

import android.app.PendingIntent

enum class IconScale(val iconDp: Int, val tileCornerDp: Int) {
    COMPACT(iconDp = 38, tileCornerDp = 12),
    STANDARD(iconDp = 44, tileCornerDp = 14),
    LARGE(iconDp = 50, tileCornerDp = 16);

    companion object {
        fun fromName(raw: String?): IconScale =
            entries.firstOrNull { it.name == raw } ?: STANDARD
    }
}

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
)

data class ConciseNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val senderTitle: String,
    val postTimeMillis: Long,
    val isClearable: Boolean,
    val contentIntent: PendingIntent?,
)

data class LauncherPrefs(
    val favoritePackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val showAppLabels: Boolean = true,
    val showCompactClock: Boolean = true,
    val iconScale: IconScale = IconScale.STANDARD,
    val hasInitializedDefaults: Boolean = false,
    val coverOverlayEnabled: Boolean = true,
    val autoExpandOnWake: Boolean = true,
    val edgeHandleOnRight: Boolean = true,
)

data class FlipLiteUiState(
    val isLoadingApps: Boolean = true,
    val allInstalledApps: List<AppEntry> = emptyList(),
    val visibleAllApps: List<AppEntry> = emptyList(),
    val filteredAllApps: List<AppEntry> = emptyList(),
    val favoriteApps: List<AppEntry> = emptyList(),
    val setupFilteredApps: List<AppEntry> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val favoritePackageSet: Set<String> = emptySet(),
    val notifications: List<ConciseNotification> = emptyList(),
    val isNotificationAccessEnabled: Boolean = false,
    val isNotificationServiceConnected: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val isAccessibilityServiceRunning: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val detectedCoverDisplaySummary: String? = null,
    val lastCoverAttachStatus: String? = null,
    val displaysSnapshot: String? = null,
    val lastHingeAngle: Float? = null,
    val coverOverlayEnabled: Boolean = true,
    val autoExpandOnWake: Boolean = true,
    val edgeHandleOnRight: Boolean = true,
    val showAppLabels: Boolean = true,
    val showCompactClock: Boolean = true,
    val iconScale: IconScale = IconScale.STANDARD,
    val coverSearchQuery: String = "",
    val setupSearchQuery: String = "",
    val isCoverPreviewMode: Boolean = false,
    val feedbackMessage: String? = null,
)
