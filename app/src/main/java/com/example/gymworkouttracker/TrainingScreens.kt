package com.example.gymworkouttracker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val exerciseLibrary = listOf(
    "Bench Press (Barbell)", "Incline Bench Press (Dumbbell)", "Squat (Barbell)",
    "Deadlift (Barbell)", "Romanian Deadlift", "Lat Pulldown", "Seated Cable Row",
    "Overhead Press", "Lateral Raise", "Bicep Curl (Dumbbell)", "Triceps Pushdown",
    "Leg Press", "Leg Extension", "Leg Curl", "Calf Raise", "Pull Up", "Push Up"
)

@Composable
internal fun NavGlyph(tab: GymTab) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(24.dp)) {
        val w = size.width; val h = size.height
        fun line(x: Float, y: Float, xx: Float, yy: Float) = drawLine(tint, Offset(w*x,h*y), Offset(w*xx,h*yy), 2.dp.toPx(), StrokeCap.Round)
        when (tab) {
            GymTab.Workout -> { line(.15f,.5f,.85f,.5f); line(.2f,.25f,.2f,.75f); line(.35f,.15f,.35f,.85f); line(.65f,.15f,.65f,.85f); line(.8f,.25f,.8f,.75f) }
            GymTab.History -> { drawCircle(tint, w*.36f, style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())); line(.5f,.28f,.5f,.5f); line(.5f,.5f,.7f,.6f) }
            GymTab.Progress -> { line(.2f,.8f,.2f,.5f); line(.5f,.8f,.5f,.35f); line(.8f,.8f,.8f,.15f) }
            GymTab.Settings -> { drawCircle(tint,w*.33f,style=androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx())); drawCircle(tint,w*.11f) }
        }
    }
}

@Composable
fun WorkoutHome(routines: List<Routine>, workouts: List<Workout>, sets: List<WorkoutSet>, start: (String)->Unit, resume: (Long)->Unit, edit: (Long)->Unit) {
    val active = workouts.firstOrNull { it.finishedAt == null }
    Screen {
        Text("Workout", style=MaterialTheme.typography.headlineLarge, fontWeight=FontWeight.Bold)
        Text("A little stronger, every session.", color=MaterialTheme.colorScheme.onSurfaceVariant)
        if(active != null) {
            InfoCard("Workout in progress", active.name) {
                Button(onClick={resume(active.id)}, modifier=Modifier.fillMaxWidth()) { Text("Resume workout") }
            }
        } else {
            Button(onClick={start("Quick workout")}, modifier=Modifier.fillMaxWidth().height(52.dp)) { Text("+  Start empty workout") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.SpaceBetween) {
            Text("My routines", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
            TextButton(onClick={edit(0)}) { Text("+ New routine") }
        }
        if(routines.isEmpty()) {
            InfoCard("Build your first routine", "Choose your exercises once. Come back to them every workout.") {
                OutlinedButton(onClick={edit(0)}) { Text("Create routine") }
            }
        }
        routines.forEach { routine ->
            val names = routine.exercises.lines().filter { it.isNotBlank() }
            InfoCard(routine.name, "${names.size} exercises") {
                names.take(4).forEach { Text(it, style=MaterialTheme.typography.bodyMedium, color=MaterialTheme.colorScheme.onSurfaceVariant) }
                if(names.size>4) Text("+ ${names.size-4} more")
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    Button(onClick={if(active != null) resume(active.id) else start(routine.name)}, modifier=Modifier.weight(1f)) { Text(if(active != null) "Resume workout" else "Start workout") }
                    OutlinedButton(onClick={edit(routine.id)}) { Text("Edit") }
                }
            }
        }
        val finished = workouts.filter { it.finishedAt != null }
        Text("Your training", style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
        StatsRow(listOf("Workouts" to finished.size.toString(), "Sets" to sets.count { s -> finished.any { it.id==s.workoutId } }.toString()))
    }
}

@Composable
fun StatsRow(values: List<Pair<String,String>>) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        values.forEach { (label,value) ->
            Card(Modifier.weight(1f), colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(value, style=MaterialTheme.typography.titleLarge, fontWeight=FontWeight.Bold)
                    Text(label, style=MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
fun ExercisePicker(add: (String)->Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    OutlinedButton(onClick={open=true}, modifier=Modifier.fillMaxWidth()) { Text("+ Add exercise") }
    if(open) AlertDialog(onDismissRequest={open=false}, title={Text("Add exercise")}, text={
        Column {
            OutlinedTextField(query,{query=it},label={Text("Search or create exercise")},singleLine=true)
            exerciseLibrary.filter { it.contains(query,true) }.take(6).forEach { name ->
                TextButton(onClick={add(name); open=false; query=""}) { Text(name) }
            }
        }
    }, confirmButton={
        TextButton(enabled=query.isNotBlank(),onClick={add(query.trim()); open=false; query=""}) { Text("Add custom exercise") }
    }, dismissButton={TextButton(onClick={open=false}){Text("Cancel")}})
}

private enum class WorkoutAction { Finish, Discard, Rename }

@Composable
fun WorkoutScreen(
    workout: Workout?,
    workouts: List<Workout>,
    allSets: List<WorkoutSet>,
    suggestions: String,
    restSeconds: Int,
    handsFree: Boolean,
    error: String?,
    onSaveSet: (WorkoutSet, () -> Unit) -> Unit,
    onDeleteSet: (WorkoutSet) -> Unit,
    onFinish: (Long, () -> Unit) -> Unit,
    onDiscard: (Workout, () -> Unit) -> Unit,
    onRename: (Long, String, () -> Unit) -> Unit,
    finished: () -> Unit
) {
    if(workout == null) { Screen { Text("Loading workout…") }; return }
    val sets = allSets.filter { it.workoutId == workout.id }
    val setsByExercise = sets.groupBy { it.exercise }
    var extra by rememberSaveable(workout.id) { mutableStateOf("") }
    var action by rememberSaveable(workout.id) { mutableStateOf<WorkoutAction?>(null) }
    var busy by remember { mutableStateOf(false) }
    var restTrigger by rememberSaveable(workout.id) { mutableIntStateOf(0) }
    var name by rememberSaveable(workout.id) { mutableStateOf(workout.name) }
    val active = workout.finishedAt == null
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(active) { while(active) { now=System.currentTimeMillis(); delay(1000) } }
    LaunchedEffect(error) { if(error != null) busy=false }
    val minutes = ((workout.finishedAt ?: now)-workout.startedAt).coerceAtLeast(0)/60000
    val names = (suggestions.lines()+sets.map{it.exercise}+extra.lines()).filter{it.isNotBlank()}.distinct()
    val pastWorkouts = workouts.filter {
        it.finishedAt != null && it.startedAt < workout.startedAt
    }
    val setsByWorkout = allSets.groupBy { it.workoutId }
    Screen {
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
            Text(if(active) "Log workout" else "Workout details",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            if(active) Button(enabled=!busy && sets.isNotEmpty(),onClick = { action = WorkoutAction.Finish }){Text("Finish")}
        }
        Text(workout.name,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
        TextButton(onClick = { name = workout.name; action = WorkoutAction.Rename }){Text("Rename workout")}
        StatsRow(listOf("Duration" to "$minutes min", "Volume" to "${number(sets.sumOf{it.weight*it.reps})} kg", "Sets" to sets.size.toString()))
        if(active) WorkoutTimer(restSeconds, handsFree, restTrigger)
        if(names.isEmpty()) InfoCard("Your workout starts here", "Add an exercise, enter your weight and reps, then tap the checkmark to log a set.") {}
        names.forEach { exercise ->
            val previousSets = pastWorkouts.firstNotNullOfOrNull { past ->
                setsByWorkout[past.id].orEmpty()
                    .filter { it.exercise == exercise }
                    .takeIf { it.isNotEmpty() }
            }.orEmpty()
            key(exercise) {
                ExerciseLog(
                    workoutId = workout.id,
                    exercise = exercise,
                    sets = setsByExercise[exercise].orEmpty(),
                    previous = previousSets,
                    active = active,
                    error = error,
                    onSave = onSaveSet,
                    onDelete = onDeleteSet
                ) { restTrigger++ }
            }
        }
        if(active) {
            ExercisePicker { extra=(extra.lines()+it).joinToString("\n") }
            TextButton(enabled=!busy,onClick = { action = WorkoutAction.Discard }){Text("Discard workout",color=MaterialTheme.colorScheme.error)}
        } else {
            Text(SimpleDateFormat("EEE d MMM yyyy · HH:mm",Locale.getDefault()).format(Date(workout.startedAt)),color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when (action) {
        WorkoutAction.Finish, WorkoutAction.Discard -> {
            val discarding = action == WorkoutAction.Discard
            ConfirmWorkoutAction(discarding, sets.size, busy, cancel = { action = null }) {
                busy = true
                if (discarding) onDiscard(workout, finished)
                else onFinish(workout.id, finished)
            }
        }
        WorkoutAction.Rename -> AlertDialog(
            onDismissRequest = { if (!busy) action = null },
            title = { Text("Rename workout") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Workout name") }) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank() && !busy, onClick = {
                    busy = true
                    onRename(workout.id, name) {
                        action = null
                        busy = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { action = null }) { Text("Cancel") }
            }
        )
        null -> Unit
    }
}

@Composable
private fun ConfirmWorkoutAction(
    discard: Boolean,
    setCount: Int,
    busy: Boolean,
    cancel: () -> Unit,
    confirm: () -> Unit
) {
    val title = if (discard) "Discard workout?" else "Finish workout?"
    val message = if (discard) "This removes this workout and its logged sets."
        else "Save $setCount sets to your workout history?"
    AlertDialog(
        onDismissRequest = { if (!busy) cancel() },
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(enabled = !busy, onClick = confirm) {
                Text(if (discard) "Discard" else "Save workout")
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = cancel) { Text("Cancel") }
        }
    )
}

@Composable
private fun ExerciseLog(
    workoutId: Long,
    exercise: String,
    sets: List<WorkoutSet>,
    previous: List<WorkoutSet>,
    active: Boolean,
    error: String?,
    onSave: (WorkoutSet, () -> Unit) -> Unit,
    onDelete: (WorkoutSet) -> Unit,
    logged: () -> Unit
) {
    var weightInput by rememberSaveable(workoutId, exercise) { mutableStateOf<String?>(null) }
    var repsInput by rememberSaveable(workoutId, exercise) { mutableStateOf<String?>(null) }
    var editing by rememberSaveable(workoutId,exercise) { mutableLongStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WorkoutSet?>(null) }
    LaunchedEffect(error){if(error!=null)busy=false}
    val last=previous.getOrNull(sets.size) ?: previous.lastOrNull()
    val weight = weightInput ?: last?.let { number(it.weight) }.orEmpty()
    val reps = repsInput ?: last?.reps?.toString().orEmpty()
    val kg = weight.toDoubleOrNull()
    val count = reps.toIntOrNull()
    val setToSave = if (kg != null && kg.isFinite() && kg >= 0 && count != null && count > 0) {
        WorkoutSet(editing, workoutId, exercise, kg, count)
    } else null
    OutlinedCard(Modifier.fillMaxWidth(),colors=CardDefaults.outlinedCardColors(containerColor=MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(exercise,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary)
            Row(Modifier.fillMaxWidth()) {
                Text("SET",Modifier.weight(.5f),style=MaterialTheme.typography.labelSmall)
                Text("PREVIOUS",Modifier.weight(1.3f),style=MaterialTheme.typography.labelSmall)
                Text("KG × REPS",Modifier.weight(1.3f),style=MaterialTheme.typography.labelSmall)
                Text("",Modifier.weight(.9f))
            }
            sets.forEachIndexed { index,set ->
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("${index+1}",Modifier.weight(.5f),fontWeight=FontWeight.Bold)
                    Text(previous.getOrNull(index)?.let{"${number(it.weight)} × ${it.reps}"} ?: "—",Modifier.weight(1.3f),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${number(set.weight)} × ${set.reps}",Modifier.weight(1.3f),fontWeight=FontWeight.Medium)
                    if(active) TextButton(onClick={editing=set.id;weightInput=number(set.weight);repsInput=set.reps.toString()},contentPadding=PaddingValues(0.dp),modifier=Modifier.weight(.9f)){Text("Edit")}
                    else Text("✓", Modifier.weight(.9f).clearAndSetSemantics {}, color = Color(0xFF218552))
                }
                if(editing==set.id) TextButton(onClick={deleting=set}){Text("Delete set",color=MaterialTheme.colorScheme.error)}
            }
            if(active) {
                if(last!=null) Text("Previous: ${number(last.weight)} kg × ${last.reps} reps",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically) {
                    OutlinedTextField(weight,{weightInput=it},label={Text("kg")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.weight(1f))
                    OutlinedTextField(reps,{repsInput=it},label={Text("Reps")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),modifier=Modifier.weight(1f))
                    val logSetLabel = stringResource(R.string.log_set)
                    Button(
                        enabled = !busy && setToSave != null,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.height(52.dp).semantics {
                            if (editing == 0L) onClick(label = logSetLabel, action = null)
                        },
                        onClick = {
                            if (setToSave != null) {
                                busy = true
                                onSave(setToSave) {
                                    weightInput = weight
                                    repsInput = reps
                                    editing = 0
                                    busy = false
                                    if (setToSave.id == 0L) logged()
                                }
                            }
                        }
                    ) {
                        if (editing == 0L) {
                            Text("✓", Modifier.clearAndSetSemantics { contentDescription = logSetLabel })
                        } else {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
                Text(stringResource(if (editing == 0L) R.string.log_set_hint else R.string.edit_set_hint),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                if(editing!=0L) TextButton(onClick={editing=0;weightInput=null;repsInput=null}){Text("Cancel edit")}
            }
        }
    }
    deleting?.let { set -> ConfirmDelete("Delete this set?",{deleting=null}){onDelete(set);editing=0;deleting=null} }
}

private fun number(value: Double) = if(value%1.0==0.0) value.toLong().toString() else value.toString()

@Composable
fun ProgressScreen(workouts: List<Workout>, sets: List<WorkoutSet>, photos: () -> Unit) {
    val progress = remember(workouts, sets) { calculateProgress(workouts, sets) }

    Screen {
        Text("Progress", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("See your hard work add up.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        StatsRow(listOf(
            "Workouts" to progress.workoutCount.toString(),
            "Total sets" to progress.setCount.toString()
        ))
        InfoCard("Training volume", "${number(progress.totalVolume)} kg lifted across completed workouts") {
            Text("Last 7 workouts", style = MaterialTheme.typography.labelLarge)
            TrainingVolumeChart(progress.recentVolumes)
        }
        OutlinedButton(onClick = photos, modifier = Modifier.fillMaxWidth()) { Text("Progress photos") }
        Text("Exercise records", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (progress.exerciseRecords.isEmpty()) {
            Text("Your best lifts will appear here after you finish a workout.")
        }
        progress.exerciseRecords.forEach { record ->
            InfoCard(record.bestSet.exercise, "Best weight: ${number(record.bestSet.weight)} kg × ${record.bestSet.reps}") {
                Text("${record.setCount} completed sets · ${number(record.totalVolume)} kg total volume")
            }
        }
    }
}

@Composable
private fun TrainingVolumeChart(volumes: List<Double>) {
    if (volumes.isEmpty()) {
        Text("Finish your first workout to start your chart.")
        return
    }

    val scale = volumes.max().coerceAtLeast(1.0)
    val color = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxWidth().height(130.dp)) {
        val slotWidth = size.width / volumes.size
        volumes.forEachIndexed { index, volume ->
            val x = slotWidth * (index + 0.5f)
            val barHeight = (volume / scale * size.height * 0.9).toFloat().coerceAtLeast(3f)
            drawLine(
                color = color,
                start = Offset(x, size.height),
                end = Offset(x, size.height - barHeight),
                strokeWidth = slotWidth * 0.45f,
                cap = StrokeCap.Round
            )
        }
    }
}
