package com.example.gymworkouttracker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.util.UUID

class PhotoCheckInTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test(timeout = 90_000)
    fun captureSurvivesRecreationAndDeletionRequiresConfirmation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        instrumentation.uiAutomation.executeShellCommand("pm grant ${context.packageName} android.permission.CAMERA")
            .use { descriptor -> java.io.FileInputStream(descriptor.fileDescriptor).use { it.readBytes() } }
        val caption = "Camera check ${UUID.randomUUID()}"
        val dao = GymDatabase.get(context).workouts()
        val storage = PhotoStorage(context, dao)
        try {
            compose.onNodeWithText("Progress", substring = false).performClick()
            compose.onNodeWithText("Progress photos").performScrollTo().performClick()
            compose.onNodeWithText("Take progress photo").performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodes(hasText("Capture and save") and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNode(hasSetTextAction()).performScrollTo().performTextInput(caption)
            compose.onNodeWithText("Capture and save").performScrollTo().performClick()
            compose.waitUntil(30_000) {
                compose.onAllNodesWithText("Take progress photo").fetchSemanticsNodes().isNotEmpty() &&
                    compose.onAllNodesWithText(caption).fetchSemanticsNodes().isNotEmpty()
            }
            val saved = runBlocking { dao.progressPhotos().first().single { it.caption == caption } }
            assertTrue(storage.photoFile(saved).length() > 0)
            compose.activityRule.scenario.recreate()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText(caption).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithText(caption).onParent().onChildren()
                .filter(hasText("Delete photo")).onFirst().performScrollTo().performClick()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText(caption).assertExists()
            compose.onNodeWithText(caption).onParent().onChildren()
                .filter(hasText("Delete photo")).onFirst().performScrollTo().performClick()
            compose.onNodeWithText("Delete", useUnmergedTree = true).performClick()
            compose.waitUntil(15_000) {
                compose.onAllNodesWithText(caption).fetchSemanticsNodes().isEmpty()
            }
            assertFalse(storage.photoFile(saved).exists())
            assertTrue(runBlocking { dao.progressPhotos().first().none { it.id == saved.id } })
        } finally {
            runBlocking {
                dao.progressPhotos().first().filter { it.caption == caption }.forEach { storage.delete(it) }
            }
        }
    }
}
