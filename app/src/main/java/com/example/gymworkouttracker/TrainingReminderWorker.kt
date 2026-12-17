package com.example.gymworkouttracker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import java.time.LocalTime

internal object ReminderSynchronization {
    val mutex = Mutex()
}

class TrainingReminderWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        ReminderSynchronization.mutex.withLock {
            try {
                checkReminder()
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: Exception) {
                val preferences = applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
                preferences.edit().putString("reminder_status", "Reminder check failed; WorkManager will retry.").commit()
                Result.retry()
            }
        }
    }

    private suspend fun checkReminder(): Result {
        val preferences = applicationContext.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val now = ZonedDateTime.now()
        fun complete(message: String): Result {
            preferences.edit()
                .putString("reminder_status", message)
                .putLong("reminder_checked_at", System.currentTimeMillis())
                .commit()
            return Result.success(workDataOf("outcome" to message))
        }
        if (!preferences.getBoolean("reminder_enabled", false)) return complete("Training reminders are off.")
        val time = LocalTime.of(preferences.getInt("reminder_hour", 18), preferences.getInt("reminder_minute", 0))
        if (!reminderIsDue(now.toLocalDateTime(), time, preferences.getString("reminder_sent_date", "").orEmpty())) {
            return complete("No reminder due; it is early or today's reminder was already sent.")
        }
        val repository = WorkoutRepository(applicationContext)
        val start = now.toLocalDate().atStartOfDay(now.zone).toInstant().toEpochMilli()
        val end = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        if (repository.hasCompletedWorkoutBetween(start, end)) return complete("Workout already completed today.")

        val notificationManager = NotificationManagerCompat.from(applicationContext)
        val allowed = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            applicationContext, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!allowed || !notificationManager.areNotificationsEnabled()) {
            return complete("Notifications are off. Enable them to receive training reminders.")
        }
        val manager = applicationContext.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Training reminders", NotificationManager.IMPORTANCE_DEFAULT))
        if (manager.getNotificationChannel(CHANNEL_ID).importance == NotificationManager.IMPORTANCE_NONE) {
            return complete("The training-reminder notification channel is turned off.")
        }
        val active = repository.activeWorkout()
        val intent = Intent(applicationContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (active == null) "Time for your workout" else "Your workout is waiting")
            .setContentText(if (active == null) "Open Gym Workout Tracker to start your training." else "Resume ${active.name} when you're ready.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
        // Persist after delivery so permission failures do not consume the day's reminder.
        preferences.edit().putString("reminder_sent_date", now.toLocalDate().toString()).commit()
        return complete("Training reminder sent.")
    }

    companion object {
        const val CHANNEL_ID = "training-reminders"
        const val NOTIFICATION_ID = 101
    }
}
