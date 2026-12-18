package com.example.gymworkouttracker

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.gymworkouttracker.ui.theme.GymWorkoutTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GymApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymApp(
    model: GymViewModel = viewModel(),
    nav: NavHostController = rememberNavController(),
    windowWidth: Dp = LocalConfiguration.current.screenWidthDp.dp
) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    val routines by model.routines.collectAsStateWithLifecycle(initialValue = emptyList())
    val workouts by model.workouts.collectAsStateWithLifecycle(initialValue = emptyList())
    val sets by model.sets.collectAsStateWithLifecycle(initialValue = emptyList())
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val dark = when (settings.theme) {
        "Dark" -> true
        "Light" -> false
        else -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.let { activity ->
            WindowCompat.getInsetsController(activity.window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    GymWorkoutTrackerTheme(darkTheme = dark) {
        GymNavigationScaffold(
            windowWidth = windowWidth,
            currentRoute = route,
            onSelectTab = { tab ->
                if (tab == GymTab.Workout) {
                    // Restoring state here can bring back the History entry popped for this tab.
                    nav.popBackStack(GymTab.Workout.route, inclusive = false)
                } else {
                    nav.navigate(tab.route) {
                        popUpTo(nav.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            },
            onBack = { nav.popBackStack() }
        ) { padding ->
            NavHost(navController = nav, startDestination = GymTab.Workout.route, modifier = Modifier.padding(padding)) {
                composable(GymTab.Workout.route) {
                    WorkoutHome(routines, workouts, sets,
                        start = { name -> model.start(name) { nav.navigate(GymRoutes.workout(it)) } },
                        resume = { nav.navigate(GymRoutes.workout(it)) },
                        edit = { nav.navigate(GymRoutes.routine(it)) })
                }
                composable(GymRoutes.ROUTINE, arguments = listOf(navArgument(GymRoutes.ID) { type = NavType.LongType })) { destination ->
                    val id = destination.arguments!!.getLong(GymRoutes.ID)
                    val routine = routines.find { it.id == id }
                    RoutineEditor(
                        id = id,
                        routine = routine,
                        error = error,
                        onSave = model::saveRoutine,
                        onDelete = model::deleteRoutine
                    ) { nav.popBackStack() }
                }
                composable(GymRoutes.WORKOUT, arguments = listOf(navArgument(GymRoutes.ID) { type = NavType.LongType })) { destination ->
                    val id = destination.arguments!!.getLong(GymRoutes.ID)
                    val workout = workouts.find { it.id == id }
                    val suggestions = routines.find { it.name == workout?.name }?.exercises.orEmpty()
                    WorkoutScreen(
                        workout = workout,
                        workouts = workouts,
                        allSets = sets,
                        suggestions = suggestions,
                        restSeconds = settings.restSeconds,
                        handsFree = settings.handsFree,
                        error = error,
                        onSaveSet = model::saveSet,
                        onDeleteSet = model::deleteSet,
                        onFinish = model::finish,
                        onDiscard = model::deleteWorkout,
                        onRename = model::renameWorkout
                    ) {
                        nav.navigate(GymTab.History.route) { popUpTo(GymTab.Workout.route); launchSingleTop = true }
                    }
                }
                composable(GymTab.History.route) {
                    WorkoutHistoryScreen(
                        workouts = workouts,
                        sets = sets,
                        error = error,
                        onViewWorkout = { nav.navigate(GymRoutes.workout(it)) },
                        onDeleteWorkout = model::deleteWorkout
                    )
                }
                composable(GymTab.Progress.route) { ProgressScreen(workouts, sets) { nav.navigate(GymRoutes.PHOTOS) } }
                composable(GymTab.Settings.route) {
                    val reminders by model.reminderSettings.collectAsStateWithLifecycle()
                    val checkingReminder by model.reminderCheckActive.collectAsStateWithLifecycle()
                    SettingsScreen(
                        settings = settings,
                        onThemeChange = model::changeTheme,
                        onRestChange = model::changeRest,
                        onHandsFreeChange = model::changeHandsFree
                    ) {
                        ReminderSettingsCard(
                            settings = reminders,
                            checking = checkingReminder,
                            error = error,
                            onConfigure = model::configureReminders,
                            onCheckNow = model::checkReminderNow
                        )
                    }
                }
                composable(GymRoutes.PHOTOS) {
                    val photos by model.photos.collectAsStateWithLifecycle(initialValue = emptyList())
                    ProgressPhotosScreen(
                        photos = photos,
                        error = error,
                        photoFile = model::photoFile,
                        onDeletePhoto = model::deletePhoto
                    ) { nav.navigate(GymRoutes.CAMERA) }
                }
                composable(GymRoutes.CAMERA) {
                    PhotoCameraScreen(
                        error = error,
                        onSavePhoto = model::savePhoto
                    ) { nav.popBackStack() }
                }
            }
        }
        if (error != null) {
            AlertDialog(
                onDismissRequest = model::dismissError,
                title = { Text("Change could not be saved") },
                text = { Text(error!!) },
                confirmButton = { TextButton(onClick = model::dismissError) { Text("OK") } }
            )
        }
    }
}

@Composable
fun Screen(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        content = content
    )
}

@Composable
fun InfoCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    OutlinedCard(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

@Composable
fun RoutineEditor(
    id: Long,
    routine: Routine?,
    error: String?,
    onSave: (Long, String, String, () -> Unit) -> Unit,
    onDelete: (Routine) -> Unit,
    close: () -> Unit
) {
    var name by rememberSaveable(id, routine?.id) { mutableStateOf(routine?.name.orEmpty()) }
    var exercises by rememberSaveable(id, routine?.id) { mutableStateOf(routine?.exercises.orEmpty()) }
    var deleting by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    Screen {
        Text(if (id == 0L) "Create routine" else "Edit routine", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(name, { name = it }, label = { Text("Routine name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(exercises, { exercises = it }, label = { Text("Exercises, one per line") }, minLines = 4, modifier = Modifier.fillMaxWidth())
        Text("Exercise library", style = MaterialTheme.typography.titleMedium)
        ExercisePicker { selected ->
            exercises = (exercises.lines().filter { it.isNotBlank() } + selected).distinct().joinToString("\n")
        }
        Button(enabled = name.isNotBlank() && exercises.isNotBlank() && !saving, onClick = {
            saving = true
            onSave(id, name, exercises, close)
        }) { Text("Save routine") }
        if (routine != null) TextButton(onClick = { deleting = true }) { Text("Delete routine") }
    }
    if (deleting && routine != null) ConfirmDelete("Delete this routine? Previous workouts will remain.", { deleting = false }) {
        onDelete(routine)
        close()
    }
    LaunchedEffect(error) { if (error != null) saving = false }
}

@Composable
fun SettingsScreen(
    settings: SettingsUiState,
    onThemeChange: (String) -> Unit,
    onRestChange: (Int) -> Unit,
    onHandsFreeChange: (Boolean) -> Unit,
    reminders: @Composable () -> Unit
) {
    Screen {
        Text("Make it yours", style = MaterialTheme.typography.headlineMedium)
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("System", "Light", "Dark").forEach { value ->
                FilterChip(selected = settings.theme == value, onClick = { onThemeChange(value) }, label = { Text(value) })
            }
        }
        Text("Rest duration", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 90, 120).forEach { seconds ->
                FilterChip(selected = settings.restSeconds == seconds, onClick = { onRestChange(seconds) }, label = { Text("$seconds s") })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Hands-free timers", modifier = Modifier.weight(1f))
            Switch(
                checked = settings.handsFree,
                onCheckedChange = onHandsFreeChange,
                modifier = Modifier.semantics { contentDescription = "Hands-free timers" }
            )
        }
        Text("Arm a timed set, then place the phone down. Once it is still, a five-second countdown starts. During rest, cover and uncover the proximity sensor to end the timer.")
        reminders()
        Text("Your routines and workouts are stored on this device.")
    }
}

@Composable
fun ConfirmDelete(message: String, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Delete?") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = confirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }
    )
}
