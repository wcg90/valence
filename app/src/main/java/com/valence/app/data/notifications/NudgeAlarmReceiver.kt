package com.valence.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class NudgeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getIntExtra(NudgeScheduler.EXTRA_NUDGE_SLOT, 0)
        NudgeNotificationHelper.showNudgeNotification(context, slot)
    }
}
