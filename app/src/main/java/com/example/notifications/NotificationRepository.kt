package com.example.notifications

import com.example.data.ConciseNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NotificationRepository {
    private val _notifications = MutableStateFlow<List<ConciseNotification>>(emptyList())
    val notifications: StateFlow<List<ConciseNotification>> = _notifications.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile
    private var dismissHandler: ((String) -> Unit)? = null

    @Volatile
    private var clearAllHandler: (() -> Unit)? = null

    fun attachService(
        onDismiss: (String) -> Unit,
        onClearAll: () -> Unit,
    ) {
        dismissHandler = onDismiss
        clearAllHandler = onClearAll
        _isConnected.value = true
    }

    fun detachService() {
        dismissHandler = null
        clearAllHandler = null
        _isConnected.value = false
    }

    fun updateNotifications(items: List<ConciseNotification>) {
        _notifications.value = items
    }

    fun dismiss(key: String) {
        dismissHandler?.invoke(key)
        _notifications.value = _notifications.value.filterNot { it.key == key }
    }

    fun clearAll() {
        clearAllHandler?.invoke()
        _notifications.value = _notifications.value.filterNot { it.isClearable }
    }
}
