package com.valence.app.data.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.valence.app.ValenceApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyBackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as ValenceApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                app.container.safBackupManager.autoBackupIfNeeded()
                app.container.nudgeScheduler.scheduleDailyBackupAlarm()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
