package com.example.gymworkouttracker

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.*
import org.junit.Assert.*
import org.junit.Assume.assumeFalse
import org.junit.runners.MethodSorters
import java.time.ZonedDateTime

@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class ReminderNotificationTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val scheduler = ReminderScheduler(context)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val dao = GymDatabase.get(context).workouts()
    private lateinit var previous: Map<String, *>
    private var completed: Workout? = null

    @Before
    fun prepare() = runBlocking {
        previous = preferences.all.filterKeys { it.startsWith("reminder_") }
        scheduler.configure(false, 0, 0)
        preferences.edit().putBoolean("reminder_enabled", true)
            .putInt("reminder_hour", 0).putInt("reminder_minute", 0)
            .remove("reminder_sent_date").commit()
        Unit
    }

    @After
    fun restore() = runBlocking {
        scheduler.configure(false, 0, 0)
        completed?.let { dao.deleteWorkout(it) }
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
        Unit
    }

    @Test(timeout = 90_000)
    fun a_deniedRuntimePermissionProducesVisibleResult() = runBlocking {
        // Revoke permission before starting this instrumentation run on a test device.
        assumeFalse("Runtime notification permission applies from API 33", Build.VERSION.SDK_INT < 33)
        assumeFalse("Start this test with notification permission revoked",
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
        assumeFalse("Requires a day without a completed workout", hasCompletedToday())
        assertTrue(outcome()!!.startsWith("Notifications are off"))
        assertFalse(preferences.contains("reminder_sent_date"))
        assertTrue(scheduler.settings().status.startsWith("Notifications are off"))
    }

    @Test(timeout = 90_000)
    fun b_deliveryDailySuppressionAndCompletedWorkout() = runBlocking {
        assumeFalse("Requires a day without a completed workout", hasCompletedToday())
        if (Build.VERSION.SDK_INT >= 33) {
            val descriptor = instrumentation.uiAutomation.executeShellCommand(
                "pm grant ${context.packageName} android.permission.POST_NOTIFICATIONS"
            )
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
        }
        val today = ZonedDateTime.now().toLocalDate().toString()
        assertEquals("Training reminder sent.", outcome())
        awaitNotification(true)
        assertEquals(today, preferences.getString("reminder_sent_date", ""))
        assertTrue(outcome()!!.startsWith("No reminder due"))
        assertEquals(1, manager.activeNotifications.count { it.id == TrainingReminderWorker.NOTIFICATION_ID })

        val workout = Workout(name = "Reminder regression", finishedAt = System.currentTimeMillis())
        completed = workout.copy(id = dao.insertWorkout(workout))
        preferences.edit().remove("reminder_sent_date").commit()
        manager.cancel(TrainingReminderWorker.NOTIFICATION_ID)
        awaitNotification(false)
        assertEquals("Workout already completed today.", outcome())
        assertFalse(manager.activeNotifications.any { it.id == TrainingReminderWorker.NOTIFICATION_ID })
    }

    private suspend fun hasCompletedToday(): Boolean {
        val now = ZonedDateTime.now()
        val start = now.toLocalDate().atStartOfDay(now.zone).toInstant().toEpochMilli()
        val end = now.toLocalDate().plusDays(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
        return dao.hasCompletedWorkoutBetween(start, end)
    }

    private suspend fun outcome(): String? {
        val result = TestListenableWorkerBuilder<TrainingReminderWorker>(context).build().doWork()
        return (result as ListenableWorker.Result.Success).outputData.getString("outcome")
    }

    private suspend fun awaitNotification(visible: Boolean) {
        withTimeout(5000) {
            while (manager.activeNotifications.any { it.id == TrainingReminderWorker.NOTIFICATION_ID } != visible) {
                delay(50)
            }
        }
    }
}
