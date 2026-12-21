package com.valence.app.ui.widget

import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

object ValenceQuickLogWidgetState {
    val KEY_LAST_EMOTION = stringPreferencesKey("widget_last_emotion")
    val KEY_LAST_QUADRANT = stringPreferencesKey("widget_last_quadrant")
    val KEY_LAST_EPOCH_MILLIS = longPreferencesKey("widget_last_epoch_millis")
    val KEY_TODAY_DATE = stringPreferencesKey("widget_today_date")
    val KEY_TODAY_COUNT = intPreferencesKey("widget_today_count")

    fun formatRelativeTime(
        lastEpochMillis: Long?,
        nowEpochMillis: Long
    ): String {
        if (lastEpochMillis == null || lastEpochMillis <= 0L) {
            return "No check-ins yet"
        }
        val diffMillis = (nowEpochMillis - lastEpochMillis).coerceAtLeast(0L)
        val minutes = diffMillis / 60_000L
        val hours = diffMillis / 3_600_000L
        val days = diffMillis / 86_400_000L
        return when {
            minutes < 1L -> "Just now"
            minutes < 60L -> "${minutes}m ago"
            hours < 24L -> "${hours}h ago"
            days < 2L -> "Yesterday"
            else -> "${days}d ago"
        }
    }

    fun resolveTodayCount(
        storedDate: String?,
        storedCount: Int?,
        todayIso: String
    ): Int {
        return if (storedDate == todayIso) (storedCount ?: 0).coerceAtLeast(0) else 0
    }

    fun formatCompactBadge(todayCount: Int): String =
        if (todayCount > 0) todayCount.toString() else "+"
}
