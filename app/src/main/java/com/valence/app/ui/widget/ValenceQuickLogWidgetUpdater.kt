package com.valence.app.ui.widget

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.valence.app.ValenceApplication
import java.time.LocalDate

object ValenceQuickLogWidgetUpdater {

    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        val repo = (appContext as? ValenceApplication)?.container?.checkInRepository ?: return
        val latest = repo.getLatestSnapshot()
        val todayIso = LocalDate.now().toString()
        val todayCount = repo.countForDate(todayIso)

        val manager = GlanceAppWidgetManager(appContext)
        val glanceIds = manager.getGlanceIds(ValenceQuickLogWidget::class.java)
        glanceIds.forEach { glanceId ->
            updateAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId) { prefs ->
                prefs.toMutablePreferences().apply {
                    this[ValenceQuickLogWidgetState.KEY_TODAY_DATE] = todayIso
                    this[ValenceQuickLogWidgetState.KEY_TODAY_COUNT] = todayCount
                    if (latest != null) {
                        this[ValenceQuickLogWidgetState.KEY_LAST_EMOTION] = latest.emotionName
                        this[ValenceQuickLogWidgetState.KEY_LAST_QUADRANT] = latest.quadrant.name
                        this[ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS] = latest.epochMillis
                    } else {
                        remove(ValenceQuickLogWidgetState.KEY_LAST_EMOTION)
                        remove(ValenceQuickLogWidgetState.KEY_LAST_QUADRANT)
                        remove(ValenceQuickLogWidgetState.KEY_LAST_EPOCH_MILLIS)
                    }
                }
            }
        }

        ValenceQuickLogWidget().updateAll(appContext)
    }
}
