package com.example.gymworkouttracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test

class WorkoutHistoryTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 90_000)
    fun loggedSetCanBeReopenedFromHistory() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val repository = WorkoutRepository(context)
        val workoutName = "History test workout"
        val exercise = "Bench Press (Barbell)"
        val workoutId = runBlocking {
            check(repository.activeWorkout() == null) { "Run the workout test with no active workout" }
            repository.startWorkout(workoutName)
        }

        try {
            waitForText("Resume workout")
            compose.onNodeWithText("Resume workout").performScrollTo().performClick()
            waitForText("+ Add exercise")
            compose.onNodeWithText("+ Add exercise").performScrollTo().performClick()
            compose.onNodeWithText(exercise).performClick()

            compose.onNodeWithText("kg").performScrollTo().performTextInput("50")
            compose.onNodeWithText("Reps").performScrollTo().performTextInput("8")
            compose.onNodeWithContentDescription("Log set").performScrollTo().performClick()
            waitForText("50 × 8")

            compose.onNodeWithText("Finish").performScrollTo().performClick()
            compose.onNodeWithText("Save workout").performClick()
            waitForText(workoutName)
            compose.onNodeWithText("Show exercises").performClick()
            compose.onNodeWithText("$exercise · 1 set").assertIsDisplayed()
            compose.onNodeWithText("View workout").performClick()
            waitForText("Workout details")
            compose.onNodeWithText("50 × 8").performScrollTo().assertIsDisplayed()
        } finally {
            runBlocking {
                repository.workouts.first().find { it.id == workoutId && it.name == workoutName }
                    ?.let { repository.deleteWorkout(it) }
            }
        }
    }

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
