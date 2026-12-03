package com.example.gymworkouttracker

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.util.concurrent.TimeUnit

class ReminderSchedulerTest {
    @Test(timeout = 90_000)
    fun schedulingReplacesAndCancelsWorkAndReportsRealCheckResult() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val previous = preferences.all.filterKeys { it.startsWith("reminder_") }
        val scheduler = ReminderScheduler(context)
        val original = scheduler.settings()
        val manager = scheduler.workManager
        try {
            scheduler.configure(false, 0, 0)
            val disabled = TestListenableWorkerBuilder<TrainingReminderWorker>(context).build().doWork()
            assertEquals("Training reminders are off.", (disabled as ListenableWorker.Result.Success).outputData.getString("outcome"))

            // Suppress delivery during this scheduling test while exercising a real worker.
            preferences.edit().putString("reminder_sent_date", LocalDate.now().toString()).commit()
            scheduler.configure(true, 0, 0)
            val first = manager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_NAME)
                .get(10, TimeUnit.SECONDS).single { !it.state.isFinished }
            assertTrue(first.constraints.requiresBatteryNotLow())
            scheduler.ensureScheduled()
            val kept = manager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_NAME)
                .get(10, TimeUnit.SECONDS).single { !it.state.isFinished }
            assertEquals(first.id, kept.id)

            scheduler.configure(true, 12, 0)
            val replacement = manager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_NAME)
                .get(10, TimeUnit.SECONDS).single { !it.state.isFinished }
            assertNotEquals(first.id, replacement.id)

            val previousCheckIds = manager.getWorkInfosForUniqueWork(ReminderScheduler.CHECK_NAME)
                .get(10, TimeUnit.SECONDS).map { it.id }.toSet()
            scheduler.checkNow()
            val checkId = manager.getWorkInfosForUniqueWork(ReminderScheduler.CHECK_NAME)
                .get(10, TimeUnit.SECONDS).first { it.id !in previousCheckIds }.id
            withTimeout(20_000) {
                while (manager.getWorkInfoById(checkId).get(10, TimeUnit.SECONDS)?.state?.isFinished != true) {
                    delay(100)
                }
            }
            val completed = requireNotNull(manager.getWorkInfoById(checkId).get(10, TimeUnit.SECONDS))
            assertEquals(androidx.work.WorkInfo.State.SUCCEEDED, completed.state)
            assertTrue(completed.outputData.getString("outcome")!!.startsWith("No reminder due"))
            assertTrue(scheduler.settings().status.startsWith("No reminder due"))
            assertTrue(scheduler.settings().checkedAt > 0)
            scheduler.configure(false, 12, 0)
            assertTrue(manager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_NAME)
                .get(10, TimeUnit.SECONDS).all { it.state.isFinished })
            assertFalse(scheduler.settings().enabled)

            // Recover from a process interruption after the off setting was saved.
            scheduler.configure(true, 12, 0)
            val delayed = androidx.work.OneTimeWorkRequestBuilder<TrainingReminderWorker>()
                .setInitialDelay(1, TimeUnit.HOURS).build()
            manager.enqueueUniqueWork(ReminderScheduler.CHECK_NAME, androidx.work.ExistingWorkPolicy.KEEP, delayed)
                .result.get(10, TimeUnit.SECONDS)
            preferences.edit().putBoolean("reminder_enabled", false).commit()
            scheduler.ensureScheduled()
            assertTrue(manager.getWorkInfosForUniqueWork(ReminderScheduler.PERIODIC_NAME)
                .get(10, TimeUnit.SECONDS).all { it.state.isFinished })
            assertTrue(manager.getWorkInfosForUniqueWork(ReminderScheduler.CHECK_NAME)
                .get(10, TimeUnit.SECONDS).all { it.state.isFinished })
        } finally {
            scheduler.configure(false, original.hour, original.minute)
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
