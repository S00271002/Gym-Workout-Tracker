package com.example.gymworkouttracker

import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.Test
import java.time.ZonedDateTime

class ReminderNotificationTest {
    @Test(timeout = 90_000)
    fun notificationBlockingDeliveryDailySuppressionAndCompletedWorkout() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val scheduler = ReminderScheduler(context)
        val previous = preferences.all.filterKeys { it.startsWith("reminder_") }
        val manager = context.getSystemService(NotificationManager::class.java)
        val dao = GymDatabase.get(context).workouts()
        val now = ZonedDateTime.now()
        val start = now.toLocalDate().atStartOfDay(now.zone).toInstant().toEpochMilli()
        val end = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        assumeFalse("Delivery check requires a day without a completed workout", dao.hasCompletedWorkoutBetween(start, end))

        fun shell(command: String): String {
            val descriptor = instrumentation.uiAutomation.executeShellCommand(command)
            return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use { it.readText() }
        }
        suspend fun outcome(): String? {
            val result = TestListenableWorkerBuilder<TrainingReminderWorker>(context).build().doWork()
            return (result as ListenableWorker.Result.Success).outputData.getString("outcome")
        }
        suspend fun awaitNotification(visible: Boolean) {
            withTimeout(5000) {
                while (manager.activeNotifications.any { it.id == TrainingReminderWorker.NOTIFICATION_ID } != visible) {
                    delay(50)
                }
            }
        }
        val originalOperation = shell("cmd appops get ${context.packageName} POST_NOTIFICATION")
        val originalMode = Regex("POST_NOTIFICATION: (allow|ignore|deny|default)").find(originalOperation)?.groupValues?.get(1) ?: "default"
        var completed: Workout? = null
        try {
            scheduler.configure(false, 0, 0)
            if (Build.VERSION.SDK_INT >= 33) shell("pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS")
            preferences.edit().putBoolean("reminder_enabled", true)
                .putInt("reminder_hour", 0).putInt("reminder_minute", 0).remove("reminder_sent_date").commit()

            shell("cmd appops set ${context.packageName} POST_NOTIFICATION ignore")
            assertTrue(outcome()!!.startsWith("Notifications are off"))
            assertFalse(preferences.contains("reminder_sent_date"))

            shell("cmd appops set ${context.packageName} POST_NOTIFICATION allow")
            assertEquals("Training reminder sent.", outcome())
            awaitNotification(true)
            assertEquals(now.toLocalDate().toString(), preferences.getString("reminder_sent_date", ""))
            assertTrue(outcome()!!.startsWith("No reminder due"))
            assertEquals(1, manager.activeNotifications.count { it.id == TrainingReminderWorker.NOTIFICATION_ID })

            val workout = Workout(name = "Reminder regression", finishedAt = System.currentTimeMillis())
            completed = workout.copy(id = dao.insertWorkout(workout))
            preferences.edit().remove("reminder_sent_date").commit()
            manager.cancel(TrainingReminderWorker.NOTIFICATION_ID)
            awaitNotification(false)
            assertEquals("Workout already completed today.", outcome())
            assertFalse(manager.activeNotifications.any { it.id == TrainingReminderWorker.NOTIFICATION_ID })
        } finally {
            scheduler.configure(false, 0, 0)
            completed?.let { dao.deleteWorkout(it) }
            shell("cmd appops set ${context.packageName} POST_NOTIFICATION $originalMode")
            val editor = preferences.edit()
            preferences.all.keys.filter { it.startsWith("reminder_") }.forEach { editor.remove(it) }
            previous.forEach { (key, value) ->
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is String -> editor.putString(key, value)
                }
            }
            editor.commit()
            scheduler.ensureScheduled()
        }
    }
}
