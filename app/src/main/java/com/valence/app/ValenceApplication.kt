package com.valence.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.valence.app.data.backup.SafBackupManager
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.local.ValenceDatabase
import com.valence.app.data.notifications.NudgeNotificationHelper
import com.valence.app.data.notifications.NudgeScheduler
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.repository.CheckInRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ValenceAppContainer(context: Context, val appScope: CoroutineScope) {
    val database: ValenceDatabase = ValenceDatabase.build(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val healthConnectManager: HealthConnectManager = HealthConnectManager(context)
    val checkInRepository: CheckInRepository = CheckInRepository(
        database = database,
        settingsRepository = settingsRepository,
        healthConnectManager = healthConnectManager,
        appScope = appScope
    )
    val safBackupManager: SafBackupManager = SafBackupManager(
        context = context,
        checkInRepository = checkInRepository,
        settingsRepository = settingsRepository
    )
    val nudgeScheduler: NudgeScheduler = NudgeScheduler(
        context = context,
        settingsRepository = settingsRepository
    )
}

class ValenceApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var container: ValenceAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = ValenceAppContainer(this, appScope)
        NudgeNotificationHelper.ensureChannel(this)

        appScope.launch {
            container.checkInRepository.ensureDefaultTagsSeeded()
            container.nudgeScheduler.rescheduleIfNeeded()
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                appScope.launch {
                    container.safBackupManager.autoBackupIfNeeded()
                }
            }
        })
    }
}
