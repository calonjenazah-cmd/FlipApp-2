package com.example

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.cover.CoverScreenLauncher
import com.example.ui.setup.UnfoldedSetupScreen
import com.example.ui.theme.FlipLiteTheme
import com.example.viewmodel.FlipLiteViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: FlipLiteViewModel by viewModels()

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            viewModel.refreshInstalledApps()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        registerPackageBroadcasts()

        setContent {
            FlipLiteTheme {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(uiState.feedbackMessage) {
                    val message = uiState.feedbackMessage ?: return@LaunchedEffect
                    snackbarHostState.showSnackbar(message)
                    viewModel.clearFeedback()
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val activeDisplayId = resolveActiveDisplayId()
                    val isSecondaryDisplay = activeDisplayId != Display.DEFAULT_DISPLAY &&
                        activeDisplayId != Display.INVALID_DISPLAY
                    // Oppo Find N3 Flip 3.26" vertical cover screen is compact (< 340dp wide)
                    val isCoverFormFactor = isSecondaryDisplay || maxWidth < 340.dp

                    if (isCoverFormFactor) {
                        CoverScreenLauncher(
                            uiState = uiState,
                            applySystemInsets = true,
                            loadAppIcon = viewModel::loadAppIcon,
                            onLaunchApp = { app ->
                                viewModel.launchApp(this@MainActivity, app, activeDisplayId)
                            },
                            onOpenNotification = { notif ->
                                viewModel.openNotification(this@MainActivity, notif, activeDisplayId)
                            },
                            onDismissNotification = viewModel::dismissNotification,
                            onClearAllNotifications = viewModel::clearAllNotifications,
                            onOpenNotificationSettings = {
                                viewModel.openNotificationSettings(this@MainActivity)
                            },
                            onToggleFavorite = { app ->
                                viewModel.toggleFavorite(app, showFeedback = true)
                            },
                            onHideApp = { app ->
                                viewModel.toggleHidden(app, showFeedback = true)
                            },
                            onSearchQueryChange = viewModel::updateCoverSearch,
                        )
                    } else {
                        UnfoldedSetupScreen(
                            uiState = uiState,
                            loadAppIcon = viewModel::loadAppIcon,
                            onLaunchApp = { app ->
                                viewModel.launchApp(this@MainActivity, app, activeDisplayId)
                            },
                            onOpenNotification = { notif ->
                                viewModel.openNotification(this@MainActivity, notif, activeDisplayId)
                            },
                            onDismissNotification = viewModel::dismissNotification,
                            onClearAllNotifications = viewModel::clearAllNotifications,
                            onOpenNotificationSettings = {
                                viewModel.openNotificationSettings(this@MainActivity)
                            },
                            onOpenAccessibilitySettings = {
                                viewModel.openAccessibilitySettings(this@MainActivity)
                            },
                            onOpenOverlayPermissionSettings = {
                                viewModel.openOverlayPermissionSettings(this@MainActivity)
                            },
                            onOpenAppDetailsSettings = {
                                viewModel.openAppDetailsSettings(this@MainActivity)
                            },
                            onOpenOppoMiniAppsSettings = {
                                viewModel.openOppoMiniAppsSettings(this@MainActivity)
                            },
                            onToggleFavorite = { app ->
                                viewModel.toggleFavorite(app, showFeedback = false)
                            },
                            onMoveFavorite = viewModel::moveFavorite,
                            onToggleHidden = { app ->
                                viewModel.toggleHidden(app, showFeedback = false)
                            },
                            onSetShowAppLabels = viewModel::setShowAppLabels,
                            onSetShowCompactClock = viewModel::setShowCompactClock,
                            onSetIconScale = viewModel::setIconScale,
                            onSetCoverOverlayEnabled = viewModel::setCoverOverlayEnabled,
                            onSetAutoExpandOnWake = viewModel::setAutoExpandOnWake,
                            onSetEdgeHandleOnRight = viewModel::setEdgeHandleOnRight,
                            onCoverSearchChange = viewModel::updateCoverSearch,
                            onSetupSearchChange = viewModel::updateSetupSearch,
                            onSetCoverPreviewMode = viewModel::setCoverPreviewMode,
                        )
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemPermissions()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packageChangeReceiver) }
        super.onDestroy()
    }

    private fun resolveActiveDisplayId(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display?.displayId ?: Display.DEFAULT_DISPLAY
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay?.displayId ?: Display.DEFAULT_DISPLAY
        }
    }

    private fun registerPackageBroadcasts() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(packageChangeReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(packageChangeReceiver, filter)
        }
    }
}
