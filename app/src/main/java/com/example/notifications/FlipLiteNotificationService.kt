package com.example.notifications

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.ConciseNotification

class FlipLiteNotificationService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationRepository.attachService(
            onDismiss = { key ->
                runCatching { cancelNotification(key) }
            },
            onClearAll = {
                runCatching { cancelAllNotifications() }
            },
        )
        publishSnapshot()
    }

    override fun onListenerDisconnected() {
        NotificationRepository.detachService()
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        publishSnapshot()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        publishSnapshot()
    }

    private fun publishSnapshot() {
        val active = runCatching { activeNotifications }.getOrNull() ?: return
        val ownPackage = packageName
        val pm = packageManager

        val concise = active.asSequence()
            .filter { it.packageName != ownPackage }
            .filter { sbn ->
                val flags = sbn.notification.flags
                val isGroupSummary = (flags and Notification.FLAG_GROUP_SUMMARY) != 0
                val isForegroundOngoing = (flags and Notification.FLAG_FOREGROUND_SERVICE) != 0 && !sbn.isClearable
                !isGroupSummary && !isForegroundOngoing
            }
            .mapNotNull { sbn ->
                val extras = sbn.notification.extras
                val appLabel = runCatching {
                    val appInfo = pm.getApplicationInfo(sbn.packageName, 0)
                    pm.getApplicationLabel(appInfo).toString()
                }.getOrDefault(sbn.packageName)

                // Concise mode: extract only sender / conversation / title (never heavy body text)
                val senderTitle = listOf(
                    extras?.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE)?.toString(),
                    extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                    extras?.getCharSequence(Notification.EXTRA_TITLE_BIG)?.toString(),
                    appLabel,
                ).firstOrNull { !it.isNullOrBlank() }?.trim() ?: return@mapNotNull null

                ConciseNotification(
                    key = sbn.key,
                    packageName = sbn.packageName,
                    appName = appLabel,
                    senderTitle = senderTitle,
                    postTimeMillis = sbn.postTime,
                    isClearable = sbn.isClearable,
                    contentIntent = sbn.notification.contentIntent,
                )
            }
            .sortedByDescending { it.postTimeMillis }
            .take(30)
            .toList()

        NotificationRepository.updateNotifications(concise)
    }
}
