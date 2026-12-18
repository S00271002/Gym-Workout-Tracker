package com.example.gymworkouttracker

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.gymworkouttracker.ui.theme.GymWorkoutTrackerTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun WorkoutHistoryScreen(
    workouts: List<Workout>,
    sets: List<WorkoutSet>,
    error: String?,
    onViewWorkout: (Long) -> Unit,
    onDeleteWorkout: (Workout, () -> Unit) -> Unit
) {
    val finished = remember(workouts) { workouts.filter { it.finishedAt != null } }
    val setsByWorkout = remember(sets) { sets.groupBy { it.workoutId } }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf(false) }
    val selectedWorkout = finished.find { it.id == deletingId }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text(stringResource(R.string.workout_history), style = MaterialTheme.typography.headlineMedium) }
        if (finished.isEmpty()) item { Text(stringResource(R.string.workout_history_empty)) }
        items(finished, key = { it.id }) { workout ->
            WorkoutHistoryCard(
                workout = workout,
                sets = setsByWorkout[workout.id].orEmpty(),
                onView = { onViewWorkout(workout.id) },
                onDelete = { deletingId = workout.id }
            )
        }
    }

    if (selectedWorkout != null) {
        AlertDialog(
            onDismissRequest = { if (!deleting) deletingId = null },
            title = { Text(stringResource(R.string.delete_workout_title)) },
            text = { Text(stringResource(R.string.delete_workout_message, selectedWorkout.name)) },
            confirmButton = {
                TextButton(enabled = !deleting, onClick = {
                    deleting = true
                    onDeleteWorkout(selectedWorkout) {
                        deletingId = null
                        deleting = false
                    }
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(enabled = !deleting, onClick = { deletingId = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
    LaunchedEffect(error) { if (error != null) deleting = false }
}

@Composable
private fun WorkoutHistoryCard(
    workout: Workout,
    sets: List<WorkoutSet>,
    onView: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val startedAt = remember(workout.startedAt) {
        SimpleDateFormat("EEE d MMM · HH:mm", Locale.getDefault()).format(Date(workout.startedAt))
    }
    InfoCard(workout.name, startedAt, modifier = Modifier.animateContentSize(spring())) {
        Text(pluralStringResource(R.plurals.workout_set_count, sets.size, sets.size))
        if (sets.isNotEmpty()) {
            TextButton(onClick = { expanded = !expanded }) {
                Text(stringResource(if (expanded) R.string.hide_exercises else R.string.show_exercises))
            }
            if (expanded) {
                val counts = remember(sets) { sets.groupingBy { it.exercise }.eachCount() }
                counts.forEach { (exercise, count) ->
                    val setCount = pluralStringResource(R.plurals.workout_set_count, count, count)
                    Text(stringResource(R.string.exercise_set_summary, exercise, setCount))
                }
            }
        }
        TextButton(onClick = onView) { Text(stringResource(R.string.view_workout)) }
        TextButton(onClick = onDelete) { Text(stringResource(R.string.delete_workout)) }
    }
}

@Preview(showBackground = true, widthDp = 390)
@Composable
private fun WorkoutHistoryCardPreview() {
    GymWorkoutTrackerTheme {
        WorkoutHistoryCard(
            workout = Workout(id = 1, name = "Upper body", startedAt = 1_798_500_000_000L),
            sets = listOf(WorkoutSet(workoutId = 1, exercise = "Bench press", weight = 50.0, reps = 8)),
            onView = {},
            onDelete = {}
        )
    }
}
