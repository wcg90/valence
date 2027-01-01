package com.valence.app

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.valence.app.data.ai.GeminiApiKeyStore
import com.valence.app.data.ai.ValenceAiRepository
import com.valence.app.data.backup.DailyAutoBackupScheduler
import com.valence.app.data.backup.SafBackupManager
import com.valence.app.data.health.HealthConnectManager
import com.valence.app.data.local.ValenceDatabase
import com.valence.app.data.notifications.NudgeNotificationHelper
import com.valence.app.data.notifications.NudgeScheduler
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.data.repository.CheckInRepository
import com.valence.app.feedback.LocalCrashReporter
import com.valence.app.ui.widget.ValenceQuickLogWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class ValenceAppContainer(context: Context, val appScope: CoroutineScope) {
    val database: ValenceDatabase = ValenceDatabase.build(context)
    val settingsRepository: SettingsRepository = SettingsRepository(context)
    val healthConnectManager: HealthConnectManager = HealthConnectManager(
        context = context,
        preferredBiometricSourceProvider = {
            settingsRepository.getSnapshot().preferredHealthSource
        }
    )
    val checkInRepository: CheckInRepository = CheckInRepository(
        database = database,
        healthConnectManager = healthConnectManager,
        appScope = appScope,
        onCheckInsChanged = {
            appScope.launch {
                runCatching { ValenceQuickLogWidgetUpdater.refreshAll(context) }
            }
        }
    )
    val safBackupManager: SafBackupManager = SafBackupManager(
        context = context,
        checkInRepository = checkInRepository
    )
    val dailyAutoBackupScheduler: DailyAutoBackupScheduler = DailyAutoBackupScheduler(
        context = context,
        settingsRepository = settingsRepository,
        safBackupManager = safBackupManager
    )
    val nudgeScheduler: NudgeScheduler = NudgeScheduler(
        context = context,
        settingsRepository = settingsRepository
    )
    val geminiApiKeyStore: GeminiApiKeyStore = GeminiApiKeyStore(context)
    val aiRepository: ValenceAiRepository = ValenceAiRepository(
        context = context,
        aiCacheDao = database.aiCacheDao(),
        apiKeyStore = geminiApiKeyStore,
        settingsRepository = settingsRepository,
        checkInRepository = checkInRepository
    )
}

class ValenceApplication : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var container: ValenceAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        LocalCrashReporter.install(this)
        container = ValenceAppContainer(this, appScope)
        NudgeNotificationHelper.ensureChannel(this)

        appScope.launch {
            container.checkInRepository.ensureDefaultTagsSeeded()
            container.nudgeScheduler.rescheduleIfNeeded()
            container.dailyAutoBackupScheduler.syncSchedule()
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                appScope.launch {
                    container.checkInRepository.backfillMissingHealthContext(
                        daysBack = 3,
                        force = false
                    )
                }
            }
        })
    }
}
