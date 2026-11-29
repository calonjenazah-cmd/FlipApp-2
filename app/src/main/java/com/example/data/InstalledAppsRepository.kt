package com.example.data

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.TextUtils
import android.util.LruCache
import android.view.Display
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InstalledAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager: PackageManager = appContext.packageManager

    // Lightweight in-memory icon cache (~128px square icons keep RAM usage minimal)
    private val iconCache = object : LruCache<String, ImageBitmap>(120) {}

    suspend fun loadLaunchableApps(): List<AppEntry> = withContext(Dispatchers.IO) {
        val launcherIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(0L),
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, 0)
        }

        val ownPackage = appContext.packageName
        val seenPackages = HashSet<String>(resolveList.size)
        val entries = ArrayList<AppEntry>(resolveList.size)

        for (info in resolveList) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == ownPackage) continue
            if (!seenPackages.add(pkg)) continue

            val label = info.loadLabel(packageManager)?.toString()?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: pkg
            entries.add(
                AppEntry(
                    packageName = pkg,
                    activityName = activityInfo.name,
                    label = label,
                )
            )
        }

        entries.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        entries
    }

    suspend fun loadAppIcon(packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            runCatching {
                val drawable = packageManager.getApplicationIcon(packageName)
                val targetSize = 128
                val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, targetSize, targetSize)
                drawable.draw(canvas)
                bitmap.asImageBitmap().also { iconCache.put(packageName, it) }
            }.getOrNull()
        }
    }

    fun pickInitialDefaultFavorites(installed: List<AppEntry>): List<String> {
        val preferredOrder = listOf(
            "com.whatsapp",
            "org.telegram.messenger",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.google.android.dialer",
            "com.android.contacts",
            "com.google.android.apps.maps",
            "com.spotify.music",
            "com.google.android.youtube",
            "com.android.chrome",
            "com.oplus.camera",
            "com.android.camera",
            "com.android.settings",
            "com.google.android.gm",
            "com.instagram.android",
        )
        val installedSet = installed.mapTo(HashSet()) { it.packageName }
        val matched = preferredOrder.filter { it in installedSet }.toMutableList()
        if (matched.size < 6) {
            for (app in installed) {
                if (app.packageName !in matched) {
                    matched.add(app.packageName)
                }
                if (matched.size >= 6) break
            }
        }
        return matched.take(9)
    }

    fun launchApp(
        context: Context,
        packageName: String,
        targetDisplayId: Int,
        activityName: String? = null,
    ): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
            ?: activityName?.let { act ->
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_LAUNCHER)
                    component = ComponentName(packageName, act)
                }
            }
            ?: return false

        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && targetDisplayId != Display.INVALID_DISPLAY) {
            val options = ActivityOptions.makeBasic().apply {
                launchDisplayId = targetDisplayId
            }
            val launchedWithDisplay = runCatching {
                context.startActivity(launchIntent, options.toBundle())
                true
            }.getOrDefault(false)
            if (launchedWithDisplay) return true
        }

        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun openNotificationIntent(
        context: Context,
        notification: ConciseNotification,
        targetDisplayId: Int,
    ): Boolean {
        val pendingIntent = notification.contentIntent
        if (pendingIntent != null) {
            val sent = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    val options = ActivityOptions.makeBasic().apply {
                        if (targetDisplayId != Display.INVALID_DISPLAY) {
                            launchDisplayId = targetDisplayId
                        }
                        pendingIntentBackgroundActivityStartMode =
                            ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    }
                    pendingIntent.send(
                        context,
                        0,
                        null,
                        null,
                        null,
                        null,
                        options.toBundle(),
                    )
                } else {
                    pendingIntent.send()
                }
                true
            }.getOrDefault(false)
            if (sent) return true
        }
        return launchApp(context, notification.packageName, targetDisplayId)
    }

    fun isNotificationAccessEnabled(): Boolean {
        return runCatching {
            NotificationManagerCompat
                .getEnabledListenerPackages(appContext)
                .contains(appContext.packageName)
        }.getOrDefault(false)
    }

    fun openNotificationListenerSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        return runCatching {
            val expectedComponent =
                "${appContext.packageName}/com.example.accessibility.FlipLiteAccessibilityService"
            val shortComponent =
                "${appContext.packageName}/.accessibility.FlipLiteAccessibilityService"
            val enabledServices = Settings.Secure.getString(
                appContext.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledServices)
            while (splitter.hasNext()) {
                val entry = splitter.next()
                if (entry.equals(expectedComponent, ignoreCase = true) ||
                    entry.equals(shortComponent, ignoreCase = true)
                ) {
                    return true
                }
            }
            false
        }.getOrDefault(false)
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppDetailsSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", appContext.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun canDrawOverlays(): Boolean {
        return runCatching { Settings.canDrawOverlays(appContext) }.getOrDefault(false)
    }

    fun openOverlayPermissionSettings(context: Context): Boolean {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${appContext.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openOppoMiniAppsSettings(context: Context): Boolean {
        // Known ColorOS / Oplus foldable sub-display settings entry points, falling back cleanly
        val candidateIntents = listOf(
            Intent().apply {
                component = ComponentName(
                    "com.oplus.subdisplay",
                    "com.oplus.subdisplay.settings.SubDisplaySettingsActivity",
                )
            },
            Intent().apply {
                component = ComponentName(
                    "com.android.settings",
                    "com.oplus.settings.feature.fold.FoldSettingsActivity",
                )
            },
            Intent("com.oplus.settings.FOLD_FEATURES"),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (candidate in candidateIntents) {
            candidate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = candidate.resolveActivity(packageManager) != null
            if (resolved) {
                val started = runCatching {
                    context.startActivity(candidate)
                    true
                }.getOrDefault(false)
                if (started) return true
            }
        }
        return runCatching {
            context.startActivity(
                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            true
        }.getOrDefault(false)
    }
}
