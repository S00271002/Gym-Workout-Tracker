package com.example.gymworkouttracker

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class SettingsInteractionTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 120_000)
    fun settingsPersistAcrossRotationAndReminderCancelKeepsTime() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        val keys = setOf("theme", "rest", "handsFree")
        val previous = preferences.all.filterKeys { it in keys || it.startsWith("reminder_") }
        val scheduler = ReminderScheduler(context)
        val original = scheduler.settings()
        val originalOrientation = compose.activity.requestedOrientation
        try {
            runBlocking { scheduler.configure(false, original.hour, original.minute) }
            compose.onNodeWithText("Settings").performClick()
            listOf("Light", "Dark", "System").forEach { theme ->
                compose.onNodeWithText(theme).performScrollTo().performClick().assertIsSelected()
                assertEquals(theme, preferences.getString("theme", ""))
            }
            compose.onNodeWithText("60 s").performScrollTo().performClick().assertIsSelected()
            val handsFree = compose.onNodeWithContentDescription("Hands-free timers")
            val initialHandsFree = preferences.getBoolean("handsFree", false)
            handsFree.performScrollTo().performClick()
            assertEquals(!initialHandsFree, preferences.getBoolean("handsFree", false))

            val originalLabel = timeLabel(original.hour, original.minute)
            val changedHour = (original.hour + 1) % 24
            compose.onNodeWithText(originalLabel).performScrollTo().performClick()
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(changedHour.toString())
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText(originalLabel).assertExists()
            assertEquals(original.hour, scheduler.settings().hour)

            compose.onNodeWithText(originalLabel).performScrollTo().performClick()
            compose.onAllNodes(hasSetTextAction()).onFirst().performTextReplacement(changedHour.toString())
            compose.onNodeWithText("Save").performClick()
            compose.waitUntil(15_000) { scheduler.settings().hour == changedHour }
            val changedLabel = timeLabel(changedHour, original.minute)
            compose.onNodeWithText(changedLabel).performScrollTo().assertIsDisplayed()

            compose.activityRule.scenario.onActivity {
                it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            }
            compose.waitUntil(15_000) {
                compose.activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            }
            compose.onNodeWithText(changedLabel).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("60 s").performScrollTo().assertIsSelected()
            compose.onNodeWithContentDescription("Hands-free timers").performScrollTo().assertIsDisplayed()
            assertEquals(!initialHandsFree, preferences.getBoolean("handsFree", false))

            val beforeCheck = preferences.getLong("reminder_checked_at", 0)
            compose.onNodeWithText("Check reminder now").performScrollTo().performClick()
            compose.waitUntil(20_000) { preferences.getLong("reminder_checked_at", 0) > beforeCheck }
            val reminderStatus = hasText("Training reminders are off.")
            compose.waitUntil(10_000) {
                compose.onAllNodes(reminderStatus, useUnmergedTree = true)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(reminderStatus, useUnmergedTree = true)
                .performScrollTo().assertIsDisplayed()
        } finally {
            compose.activityRule.scenario.onActivity { it.requestedOrientation = originalOrientation }
            runBlocking {
                scheduler.configure(false, original.hour, original.minute)
                val editor = preferences.edit()
                preferences.all.keys.filter { it in keys || it.startsWith("reminder_") }.forEach { editor.remove(it) }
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

    private fun timeLabel(hour: Int, minute: Int): String =
        "Change reminder time · " + String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
}
