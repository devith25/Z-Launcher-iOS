package com.zlauncher.ios

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Reads notifications: red badges, the Notification Center list, Focus (DND) and media sessions. */
class BadgeService : NotificationListenerService() {
    companion object {
        private val _counts = MutableStateFlow<Map<String, Int>>(emptyMap())
        val counts: StateFlow<Map<String, Int>> = _counts
        private val _notes = MutableStateFlow<List<StatusBarNotification>>(emptyList())
        val notifications: StateFlow<List<StatusBarNotification>> = _notes
        private val _dnd = MutableStateFlow(false)
        val dnd: StateFlow<Boolean> = _dnd
        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected

        @Volatile
        var instance: BadgeService? = null
            private set

        fun dismiss(key: String) {
            instance?.runCatching { cancelNotification(key) }
        }

        fun dismissAll() {
            instance?.runCatching { cancelAllNotifications() }
        }

        /** Turns Focus (Do Not Disturb) on/off. Returns false if the listener isn't connected. */
        fun setDnd(on: Boolean): Boolean {
            val s = instance ?: return false
            return runCatching {
                s.requestInterruptionFilter(if (on) INTERRUPTION_FILTER_PRIORITY else INTERRUPTION_FILTER_ALL)
                _dnd.value = on
            }.isSuccess
        }
    }

    override fun onListenerConnected() {
        instance = this
        _connected.value = true
        runCatching {
            val f = currentInterruptionFilter
            _dnd.value = f != INTERRUPTION_FILTER_ALL && f != INTERRUPTION_FILTER_UNKNOWN
        }
        refresh()
    }

    override fun onListenerDisconnected() {
        instance = null
        _connected.value = false
        _counts.value = emptyMap()
        _notes.value = emptyList()
    }

    override fun onInterruptionFilterChanged(interruptionFilter: Int) {
        _dnd.value = interruptionFilter != INTERRUPTION_FILTER_ALL && interruptionFilter != INTERRUPTION_FILTER_UNKNOWN
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = refresh()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = refresh()

    private fun refresh() {
        val list = try {
            activeNotifications
        } catch (e: Exception) {
            null
        } ?: return
        val visible = list.filter { n ->
            if (n.isOngoing) return@filter false
            val isSummary = (n.notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
            if (isSummary && list.any { it !== n && it.groupKey == n.groupKey }) return@filter false
            val ex = n.notification.extras
            ex.getCharSequence(Notification.EXTRA_TITLE) != null || ex.getCharSequence(Notification.EXTRA_TEXT) != null
        }.sortedByDescending { it.postTime }
        val map = HashMap<String, Int>()
        visible.filter { it.isClearable }.forEach { map[it.packageName] = (map[it.packageName] ?: 0) + 1 }
        _counts.value = map
        _notes.value = visible
    }
}
