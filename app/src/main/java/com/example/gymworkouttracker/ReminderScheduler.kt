package com.example.gymworkouttracker

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.util.concurrent.TimeUnit

data class ReminderSettings(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val status: String,
    val checkedAt: Long
)

class ReminderScheduler(context: Context) {
    private val context = context.applicationContext
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    val workManager: WorkManager = WorkManager.getInstance(context)

    fun settings() = ReminderSettings(
        preferences.getBoolean("reminder_enabled", false),
        preferences.getInt("reminder_hour", 18),
        preferences.getInt("reminder_minute", 0),
        preferences.getString("reminder_status", "No reminder check has run yet.").orEmpty(),
        preferences.getLong("reminder_checked_at", 0)
    )

    // Work is local and can wait until the battery is no longer low.
    private fun constraints() = Constraints.Builder().setRequiresBatteryNotLow(true).build()

    private fun periodicRequest() = PeriodicWorkRequestBuilder<TrainingReminderWorker>(15, TimeUnit.MINUTES)
        .setConstraints(constraints())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()

    suspend fun configure(enabled: Boolean, hour: Int, minute: Int) = withContext(Dispatchers.IO) {
        LocalTime.of(hour, minute)
        ReminderSynchronization.mutex.withLock {
            check(preferences.edit().putBoolean("reminder_enabled", enabled)
                .putInt("reminder_hour", hour).putInt("reminder_minute", minute).commit()) {
                "Could not save reminder settings"
            }
            updateSchedule(enabled, ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE)
        }
    }

    // On startup, keep the current schedule if WorkManager already has one.
    suspend fun ensureScheduled() = withContext(Dispatchers.IO) {
        ReminderSynchronization.mutex.withLock {
            updateSchedule(settings().enabled, ExistingPeriodicWorkPolicy.KEEP)
        }
    }

    private fun updateSchedule(enabled: Boolean, policy: ExistingPeriodicWorkPolicy) {
        if (enabled) {
            workManager.enqueueUniquePeriodicWork(PERIODIC_NAME, policy, periodicRequest())
                .result.get(15, TimeUnit.SECONDS)
        } else {
            workManager.cancelUniqueWork(PERIODIC_NAME).result.get(15, TimeUnit.SECONDS)
            workManager.cancelUniqueWork(CHECK_NAME).result.get(15, TimeUnit.SECONDS)
            NotificationManagerCompat.from(context).cancel(TrainingReminderWorker.NOTIFICATION_ID)
        }
    }

    suspend fun checkNow() = withContext(Dispatchers.IO) {
        val request = OneTimeWorkRequestBuilder<TrainingReminderWorker>()
            .setConstraints(constraints())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(CHECK_NAME, ExistingWorkPolicy.KEEP, request)
            .result.get(15, TimeUnit.SECONDS)
    }

    companion object {
        const val PERIODIC_NAME = "gym-training-reminder"
        const val CHECK_NAME = "gym-training-reminder-check"
    }
}
