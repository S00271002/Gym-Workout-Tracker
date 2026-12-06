package com.example.gymworkouttracker

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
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
    val theme by model.theme.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    val routines by model.routines.collectAsStateWithLifecycle()
    val workouts by model.workouts.collectAsStateWithLifecycle()
    val sets by model.sets.collectAsStateWithLifecycle()
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val dark = when (theme) {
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
    GymWorkoutTrackerTheme(darkTheme = dark, dynamicColor = false) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Gym Workout Tracker") },
                    navigationIcon = {
                        if (route !in listOf("today", "routines", "history", "settings")) {
                            TextButton(onClick = { nav.popBackStack() }) { Text("Back") }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar {
                    listOf("today" to "Today", "routines" to "Routines", "history" to "History", "settings" to "Settings").forEach { (path, label) ->
                        NavigationBarItem(
                            selected = route == path,
                            onClick = {
                                nav.navigate(path) {
                                    popUpTo(nav.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Text(label.take(1)) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        ) { padding ->
            NavHost(navController = nav, startDestination = "today", modifier = Modifier.padding(padding)) {
                composable("today") {
                    Screen {
                        Text("Ready for your next set?", style = MaterialTheme.typography.headlineMedium)
                        val active = workouts.firstOrNull { it.finishedAt == null }
                        if (active != null) {
                            InfoCard("Workout in progress", active.name) {
                                Button(onClick = { nav.navigate("workout/${active.id}") }) { Text("Resume workout") }
                            }
                        } else {
                            Button(onClick = { model.start("Quick workout") { nav.navigate("workout/$it") } }) { Text("Start quick workout") }
                        }
                        Text("Your progress", style = MaterialTheme.typography.titleLarge)
                        Text("${workouts.count { it.finishedAt != null }} workouts completed")
                        Text("${sets.size} sets logged")
                        OutlinedButton(onClick = { nav.navigate("photos") }) { Text("Progress photos") }
                        Text("Start from a routine", style = MaterialTheme.typography.titleLarge)
                        if (routines.isEmpty()) Text("Create a routine to keep your favourite exercises together.")
                        routines.forEach { routine ->
                            InfoCard(routine.name, routine.exercises) {
                                Button(onClick = { model.start(routine.name) { nav.navigate("workout/$it") } }) { Text("Start workout") }
                            }
                        }
                    }
                }
                composable("routines") {
                    Screen {
                        Text("Routines", style = MaterialTheme.typography.headlineMedium)
                        Button(onClick = { nav.navigate("routine/0") }) { Text("Create routine") }
                        if (routines.isEmpty()) Text("No routines yet. Add exercises, one per line.")
                        routines.forEach { routine ->
                            InfoCard(routine.name, routine.exercises) {
                                TextButton(onClick = { nav.navigate("routine/${routine.id}") }) { Text("Edit routine") }
                            }
                        }
                    }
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
                    WorkoutScreen(workout, sets.filter { it.workoutId == id }, suggestions, model)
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
                composable("settings") { SettingsScreen(model) }
                composable("photos") { ProgressPhotosScreen(model) { nav.navigate("camera") } }
                composable("camera") { PhotoCameraScreen(model) { nav.popBackStack() } }
            }
        }
        if (error != null) {
            AlertDialog(
                onDismissRequest = { model.error.value = null },
                title = { Text("Change could not be saved") },
                text = { Text(error!!) },
                confirmButton = { TextButton(onClick = { model.error.value = null }) { Text("OK") } }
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
    OutlinedCard(Modifier.fillMaxWidth()) {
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
fun WorkoutScreen(workout: Workout?, sets: List<WorkoutSet>, suggestions: String, model: GymViewModel) {
    if (workout == null) {
        Screen { Text("Loading workout…") }
        return
    }
    var exercise by rememberSaveable(workout.id) { mutableStateOf(suggestions.lineSequence().firstOrNull().orEmpty()) }
    var weight by rememberSaveable(workout.id) { mutableStateOf("") }
    var reps by rememberSaveable(workout.id) { mutableStateOf("") }
    var editingId by rememberSaveable(workout.id) { mutableLongStateOf(0) }
    var deleting by remember { mutableStateOf<WorkoutSet?>(null) }
    var finish by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var renaming by rememberSaveable(workout.id) { mutableStateOf(false) }
    var workoutName by rememberSaveable(workout.id) { mutableStateOf(workout.name) }
    var savingName by remember { mutableStateOf(false) }
    val active = workout.finishedAt == null
    val kg = weight.trim().toDoubleOrNull()
    val count = reps.trim().toIntOrNull()
    Screen {
        Text(workout.name, style = MaterialTheme.typography.headlineMedium)
        if (!active) {
            TextButton(onClick = {
                workoutName = workout.name
                renaming = true
            }) { Text("Rename workout") }
        }
        Text(formatDate(workout.startedAt))
        InfoCard("Workout summary", "${sets.size} sets · ${sets.sumOf { it.reps.toLong() }} total reps") {
            val volume = sets.sumOf { it.weight * it.reps }
            Text("${String.format(Locale.getDefault(), "%,.1f", volume)} kg lifting volume")
            Text("Volume is the sum of weight × reps for your logged sets.")
        }
        if (active) {
            OutlinedTextField(exercise, { exercise = it }, label = { Text("Exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            suggestions.lines().filter { it.isNotBlank() }.forEach { name ->
                SuggestionChip(onClick = { exercise = name }, label = { Text(name) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(weight, { weight = it }, label = { Text("Weight (kg)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(reps, { reps = it }, label = { Text("Reps") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }
            Button(
                enabled = !busy && exercise.isNotBlank() && kg != null && kg.isFinite() && kg >= 0 && count != null && count > 0,
                onClick = {
                    busy = true
                    model.saveSet(WorkoutSet(editingId, workout.id, exercise, kg!!, count!!)) {
                        reps = ""
                        editingId = 0
                        busy = false
                    }
                }
            ) { Text(if (editingId == 0L) "Log set" else "Save changes") }
            if (editingId != 0L) TextButton(onClick = { editingId = 0; reps = "" }) { Text("Cancel edit") }
            WorkoutTimer(model)
        }
        Text("Logged sets", style = MaterialTheme.typography.titleLarge)
        if (sets.isEmpty()) Text("Your sets will appear here after you log them.")
        sets.forEachIndexed { index, set ->
            InfoCard("Set ${index + 1} · ${set.exercise}", "${set.weight} kg × ${set.reps} reps") {
                if (active) {
                    Row {
                        TextButton(onClick = {
                            editingId = set.id
                            exercise = set.exercise
                            weight = set.weight.toString()
                            reps = set.reps.toString()
                        }) { Text("Edit") }
                        TextButton(onClick = { deleting = set }) { Text("Delete") }
                    }
                }
            }
        }
        if (active) OutlinedButton(onClick = { finish = true }) { Text("Finish workout") }
    }
    deleting?.let { set ->
        ConfirmDelete("Delete this set?", { deleting = null }) {
            model.deleteSet(set)
            if (editingId == set.id) editingId = 0
            deleting = null
        }
    }
    if (finish) AlertDialog(
        onDismissRequest = { finish = false },
        title = { Text("Finish workout?") },
        text = { Text("Your ${sets.size} logged sets will be saved in history.") },
        confirmButton = { TextButton(onClick = { model.finish(workout.id) { finish = false } }) { Text("Finish") } },
        dismissButton = { TextButton(onClick = { finish = false }) { Text("Cancel") } }
    )
    val error by model.error.collectAsStateWithLifecycle()
    LaunchedEffect(error) {
        if (error != null) {
            busy = false
            savingName = false
        }
    }
    if (renaming) AlertDialog(
        onDismissRequest = { if (!savingName) renaming = false },
        title = { Text("Rename workout") },
        text = {
            OutlinedTextField(
                value = workoutName,
                onValueChange = { workoutName = it },
                label = { Text("Workout name") },
                singleLine = true,
                enabled = !savingName
            )
        },
        confirmButton = {
            TextButton(enabled = workoutName.isNotBlank() && !savingName, onClick = {
                savingName = true
                model.renameWorkout(workout.id, workoutName) {
                    renaming = false
                    savingName = false
                }
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(enabled = !savingName, onClick = { renaming = false }) { Text("Cancel") }
        }
    )
}

@Composable
fun SettingsScreen(model: GymViewModel) {
    val theme by model.theme.collectAsStateWithLifecycle()
    val rest by model.restSeconds.collectAsStateWithLifecycle()
    val handsFree by model.handsFree.collectAsStateWithLifecycle()
    Screen {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text("Appearance", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("System", "Light", "Dark").forEach { value ->
                FilterChip(selected = theme == value, onClick = { model.changeTheme(value) }, label = { Text(value) })
            }
        }
        Text("Rest duration", style = MaterialTheme.typography.titleLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 90, 120).forEach { seconds ->
                FilterChip(selected = rest == seconds, onClick = { model.changeRest(seconds) }, label = { Text("$seconds s") })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Hands-free timers", modifier = Modifier.weight(1f))
            Switch(
                checked = handsFree,
                onCheckedChange = model::changeHandsFree,
                modifier = Modifier.semantics { contentDescription = "Hands-free timers" }
            )
        }
        Text("Arm a timed set, then place the phone down. Once it is still, a five-second countdown starts. During rest, cover and uncover the proximity sensor to end the timer.")
        ReminderSettingsCard(model)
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
