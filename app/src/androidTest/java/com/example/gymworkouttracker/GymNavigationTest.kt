package com.example.gymworkouttracker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.testing.TestNavHostController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class GymNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun resizingKeepsTheDestinationAndBackStack() {
        var width by mutableStateOf(390.dp)
        lateinit var nav: TestNavHostController
        compose.setContent {
            val context = LocalContext.current
            val controller = androidx.compose.runtime.remember {
                TestNavHostController(context).apply { navigatorProvider.addNavigator(ComposeNavigator()) }
            }
            nav = controller
            GymApp(nav = controller, windowWidth = width)
        }

        compose.onNodeWithTag("navigation-bottom-bar").assertIsDisplayed()
        compose.runOnIdle { assertEquals(GymTab.Workout.route, nav.currentDestination?.route) }
        compose.runOnIdle { nav.navigate(GymTab.History.route) }
        compose.onNodeWithText("Workout history").assertIsDisplayed()
        compose.onNodeWithText("Workout").performClick()
        compose.runOnIdle { assertEquals(GymTab.Workout.route, nav.currentDestination?.route) }

        compose.onNodeWithText("Progress").performClick()
        compose.runOnIdle { assertEquals(GymTab.Progress.route, nav.currentDestination?.route) }
        compose.onNodeWithText("Progress photos").performClick()
        compose.runOnIdle {
            assertEquals(GymRoutes.PHOTOS, nav.currentDestination?.route)
            width = 700.dp
        }

        compose.onNodeWithTag("navigation-rail").assertIsDisplayed()
        compose.onNodeWithTag("navigation-bottom-bar").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(GymRoutes.PHOTOS, nav.currentDestination?.route)
            width = 1000.dp
        }

        compose.onNodeWithTag("navigation-drawer").assertExists()
        compose.onNodeWithTag("navigation-rail").assertDoesNotExist()
        compose.onNodeWithText("Back").performClick()
        compose.runOnIdle { assertEquals(GymTab.Progress.route, nav.currentDestination?.route) }
    }
}
