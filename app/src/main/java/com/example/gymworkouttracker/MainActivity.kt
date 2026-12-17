package com.example.gymworkouttracker

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.example.gymworkouttracker.ui.theme.GymWorkoutTrackerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { GymApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymApp(model: GymViewModel = viewModel()) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    val routines by model.routines.collectAsStateWithLifecycle(initialValue = emptyList())
    val workouts by model.workouts.collectAsStateWithLifecycle(initialValue = emptyList())
    val sets by model.sets.collectAsStateWithLifecycle(initialValue = emptyList())
    val nav = rememberNavController()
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
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("GYM TRACKER", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (route !in listOf("today", "history", "progress", "settings")) {
                            TextButton(onClick = { nav.popBackStack() }) { Text("Back") }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    listOf("today" to "Workout", "history" to "History", "progress" to "Progress", "settings" to "Settings").forEach { (path, label) ->
                        NavigationBarItem(
                            selected = route == path,
                            onClick = {
                                nav.navigate(path) {
                                    popUpTo(nav.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { NavGlyph(path) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { padding ->
            NavHost(navController = nav, startDestination = "today", modifier = Modifier.padding(padding)) {
                composable("today") {
                    WorkoutHome(routines, workouts, sets,
                        start = { name -> model.start(name) { nav.navigate("workout/$it") } },
                        resume = { nav.navigate("workout/$it") },
                        edit = { nav.navigate("routine/$it") })
                }
                composable("routine/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { destination ->
                    val id = destination.arguments!!.getLong("id")
                    val routine = routines.find { it.id == id }
                    RoutineEditor(id, routine, model) { nav.popBackStack() }
                }
                composable("workout/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { destination ->
                    val id = destination.arguments!!.getLong("id")
                    val workout = workouts.find { it.id == id }
                    val suggestions = routines.find { it.name == workout?.name }?.exercises.orEmpty()
                    WorkoutScreen(workout, workouts, sets, suggestions, model) {
                        nav.navigate("history") { popUpTo("today"); launchSingleTop = true }
                    }
                }
                composable("history") {
                    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
                    var deleting by remember { mutableStateOf(false) }
                    val selectedWorkout = workouts.find { it.id == deletingId }
                    Screen {
                        Text("Workout history", style = MaterialTheme.typography.headlineMedium)
                        val finished = workouts.filter { it.finishedAt != null }
                        if (finished.isEmpty()) Text("Finish a workout to see it here.")
                        finished.forEach { workout ->
                            InfoCard(workout.name, formatDate(workout.startedAt)) {
                                Text("${sets.count { it.workoutId == workout.id }} sets")
                                TextButton(onClick = { nav.navigate("workout/${workout.id}") }) { Text("View workout") }
                                TextButton(onClick = { deletingId = workout.id }) { Text("Delete workout") }
                            }
                        }
                    }
                    if (selectedWorkout != null) {
                        AlertDialog(
                            onDismissRequest = { if (!deleting) deletingId = null },
                            title = { Text("Delete workout?") },
                            text = { Text("Delete ${selectedWorkout.name} and all its logged sets? This cannot be undone.") },
                            confirmButton = {
                                TextButton(enabled = !deleting, onClick = {
                                    deleting = true
                                    model.deleteWorkout(selectedWorkout) {
                                        deletingId = null
                                        deleting = false
                                    }
                                }) { Text("Delete") }
                            },
                            dismissButton = {
                                TextButton(enabled = !deleting, onClick = { deletingId = null }) { Text("Cancel") }
                            }
                        )
                    }
                    LaunchedEffect(error) { if (error != null) deleting = false }
                }
                composable("progress") { ProgressScreen(workouts, sets) { nav.navigate("photos") } }
                composable("settings") {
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
                composable("photos") {
                    val photos by model.photos.collectAsStateWithLifecycle(initialValue = emptyList())
                    ProgressPhotosScreen(
                        photos = photos,
                        error = error,
                        photoFile = model::photoFile,
                        onDeletePhoto = model::deletePhoto
                    ) { nav.navigate("camera") }
                }
                composable("camera") {
                    PhotoCameraScreen(
                        error = error,
                        createCaptureFile = model::createCaptureFile,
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
fun InfoCard(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
            content()
        }
    }
}

@Composable
fun RoutineEditor(id: Long, routine: Routine?, model: GymViewModel, close: () -> Unit) {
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
            model.saveRoutine(id, name, exercises) { close() }
        }) { Text("Save routine") }
        if (routine != null) TextButton(onClick = { deleting = true }) { Text("Delete routine") }
    }
    if (deleting && routine != null) ConfirmDelete("Delete this routine? Previous workouts will remain.", { deleting = false }) {
        model.deleteRoutine(routine)
        close()
    }
    val error by model.error.collectAsStateWithLifecycle()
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

private fun formatDate(time: Long): String =
    SimpleDateFormat("EEE d MMM · HH:mm", Locale.getDefault()).format(Date(time))
