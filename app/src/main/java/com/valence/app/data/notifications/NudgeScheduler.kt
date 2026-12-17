package com.valence.app.data.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.valence.app.data.preferences.SettingsRepository
import com.valence.app.domain.nudge.NudgeSchedulePlanner
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class NudgeScheduler(
    private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        private const val MAX_NUDGE_SLOTS = 6
        private const val BASE_NUDGE_REQUEST_CODE = 100
        private const val MIDNIGHT_REQUEST_CODE = 200
        private const val DAILY_BACKUP_REQUEST_CODE = 300
        const val EXTRA_NUDGE_SLOT = "extra_nudge_slot"
        private val TIME_FORMAT = DateTimeFormatter.ofPattern("h:mm a")
    }

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun rescheduleIfNeeded() = rescheduleAll(force = false)

    suspend fun rescheduleAll(force: Boolean = true) {
        val settings = settingsRepository.getSnapshot()
        val today = LocalDate.now()
        val todayIso = today.toString()

        if (!settings.nudgesEnabled) {
            cancelAllNudgeAlarms()
            cancelMidnightRescheduler()
            settingsRepository.setScheduledNudgesSummary("")
            settingsRepository.setLastScheduledNudgeDate(null)
        } else if (!force && settings.lastScheduledNudgeDate == todayIso) {
            // Avoid re-rolling today's randomized nudges on routine cold starts.
            scheduleMidnightRescheduler()
        } else {
            cancelAllNudgeAlarms()
            val nowTime = LocalTime.now()
            val plannedTimes = NudgeSchedulePlanner.planForDate(
                date = today,
                config = settings.toNudgeConfig(),
                nowLocalTime = nowTime
            )

            plannedTimes.forEachIndexed { index, localTime ->
                val triggerMillis = ZonedDateTime.of(today, localTime, ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val intent = Intent(context, NudgeAlarmReceiver::class.java).apply {
                    putExtra(EXTRA_NUDGE_SLOT, index)
                }
                val pi = PendingIntent.getBroadcast(
                    context,
                    BASE_NUDGE_REQUEST_CODE + index,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                scheduleAlarmCompat(triggerMillis, pi)
            }

            val summary = if (plannedTimes.isEmpty()) {
                "No remaining nudges today"
            } else {
                "Today: " + plannedTimes.joinToString(", ") { it.format(TIME_FORMAT) }
            }
            settingsRepository.setScheduledNudgesSummary(summary)
            settingsRepository.setLastScheduledNudgeDate(todayIso)
            scheduleMidnightRescheduler()
        }

        if (settings.backupTreeUri != null) {
            scheduleDailyBackupAlarm()
        } else {
            cancelDailyBackupAlarm()
        }
    }

    fun cancelAllNudgeAlarms() {
        for (slot in 0 until MAX_NUDGE_SLOTS) {
            val intent = Intent(context, NudgeAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                BASE_NUDGE_REQUEST_CODE + slot,
                intent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pi != null) {
                alarmManager.cancel(pi)
                pi.cancel()
            }
        }
    }

    private fun scheduleMidnightRescheduler() {
        val nextMidnight = ZonedDateTime.of(
            LocalDate.now().plusDays(1),
            LocalTime.of(0, 5),
            ZoneId.systemDefault()
        ).toInstant().toEpochMilli()

        val pi = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            Intent(context, MidnightRescheduleReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmCompat(nextMidnight, pi)
    }

    private fun cancelMidnightRescheduler() {
        val pi = PendingIntent.getBroadcast(
            context,
            MIDNIGHT_REQUEST_CODE,
            Intent(context, MidnightRescheduleReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    fun scheduleDailyBackupAlarm() {
        val now = ZonedDateTime.now()
        var target = now.withHour(2).withMinute(30).withSecond(0).withNano(0)
        if (!target.isAfter(now)) {
            target = target.plusDays(1)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_BACKUP_REQUEST_CODE,
            Intent(context, DailyBackupReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmCompat(target.toInstant().toEpochMilli(), pi)
    }

    private fun cancelDailyBackupAlarm() {
        val pi = PendingIntent.getBroadcast(
            context,
            DAILY_BACKUP_REQUEST_CODE,
            Intent(context, DailyBackupReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun scheduleAlarmCompat(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (canScheduleExactAlarms()) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
                // Fall back gracefully if exact alarm permission was revoked.
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }
}
