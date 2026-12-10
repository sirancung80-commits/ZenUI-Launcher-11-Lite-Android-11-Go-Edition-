package com.zenui.lite.launcher

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.ConcurrentHashMap

class ZenNotificationListener : NotificationListenerService() {

    companion object {
        val unreadCounts = ConcurrentHashMap<String, Int>()
        var onBadgeUpdated: (() -> Unit)? = null
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshCounts()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshCounts()
    }

    private fun refreshCounts() {
        try {
            val active = activeNotifications ?: return
            val map = HashMap<String, Int>()
            for (sbn in active) {
                if (!sbn.isOngoing) {
                    map[sbn.packageName] = (map[sbn.packageName] ?: 0) + 1
                }
            }
            unreadCounts.clear()
            unreadCounts.putAll(map)
            onBadgeUpdated?.invoke()
        } catch (_: Exception) {
        }
    }
}
