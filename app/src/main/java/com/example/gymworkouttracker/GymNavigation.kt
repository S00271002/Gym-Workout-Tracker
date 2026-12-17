package com.example.gymworkouttracker

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.gymworkouttracker.ui.theme.GymWorkoutTrackerTheme

internal enum class GymTab(val route: String, val label: Int) {
    Workout("today", R.string.nav_workout),
    History("history", R.string.nav_history),
    Progress("progress", R.string.nav_progress),
    Settings("settings", R.string.nav_settings)
}

internal object GymRoutes {
    const val ID = "id"
    const val WORKOUT = "workout/{$ID}"
    const val ROUTINE = "routine/{$ID}"
    const val PHOTOS = "photos"
    const val CAMERA = "camera"

    fun workout(id: Long) = "workout/$id"
    fun routine(id: Long) = "routine/$id"
}

private enum class NavigationType {
    BottomBar, Rail, Drawer
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GymNavigationScaffold(
    windowWidth: Dp,
    currentRoute: String?,
    onSelectTab: (GymTab) -> Unit,
    onBack: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val navigationType = when {
        windowWidth < 600.dp -> NavigationType.BottomBar
        windowWidth < 840.dp -> NavigationType.Rail
        else -> NavigationType.Drawer
    }
    val selectedTab = GymTab.entries.find { it.route == currentRoute }

    PermanentNavigationDrawer(
        drawerContent = {
            if (navigationType == NavigationType.Drawer) {
                PermanentDrawerSheet(Modifier.testTag("navigation-drawer")) {
                    Spacer(Modifier.height(12.dp))
                    GymTab.entries.forEach { tab ->
                        NavigationDrawerItem(
                            label = { Text(stringResource(tab.label)) },
                            selected = tab == selectedTab,
                            onClick = { onSelectTab(tab) },
                            icon = { NavGlyph(tab) },
                            modifier = Modifier.padding(NavigationDrawerItemDefaults.ItemPadding)
                        )
                    }
                }
            }
        }
    ) {
        Row(Modifier.fillMaxSize()) {
            if (navigationType == NavigationType.Rail) {
                NavigationRail(Modifier.testTag("navigation-rail")) {
                    GymTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = tab == selectedTab,
                            onClick = { onSelectTab(tab) },
                            icon = { NavGlyph(tab) },
                            label = { Text(stringResource(tab.label)) }
                        )
                    }
                }
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                stringResource(R.string.navigation_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        navigationIcon = {
                            if (currentRoute != null && selectedTab == null) {
                                TextButton(onClick = onBack) { Text(stringResource(R.string.navigation_back)) }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (navigationType == NavigationType.BottomBar) {
                        NavigationBar(
                            modifier = Modifier.testTag("navigation-bottom-bar"),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            GymTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = tab == selectedTab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { NavGlyph(tab) },
                                    label = { Text(stringResource(tab.label)) }
                                )
                            }
                        }
                    }
                },
                content = content
            )
        }
    }
}

@Preview(name = "Compact", showBackground = true, widthDp = 390)
@Preview(name = "Medium", showBackground = true, widthDp = 700)
@Preview(name = "Expanded", showBackground = true, widthDp = 1000)
@Composable
private fun GymNavigationPreview() {
    GymWorkoutTrackerTheme {
        BoxWithConstraints {
            GymNavigationScaffold(maxWidth, GymTab.Workout.route, {}, {}) { padding ->
                Text(stringResource(R.string.nav_workout), Modifier.padding(padding).padding(20.dp))
            }
        }
    }
}
