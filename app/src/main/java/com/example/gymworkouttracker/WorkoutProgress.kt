package com.example.gymworkouttracker

internal data class WorkoutProgress(
    val workoutCount: Int,
    val setCount: Int,
    val totalVolume: Double,
    val recentVolumes: List<Double>,
    val exerciseRecords: List<ExerciseRecord>
)

internal data class ExerciseRecord(
    val bestSet: WorkoutSet,
    val setCount: Int,
    val totalVolume: Double
)

internal fun calculateProgress(workouts: List<Workout>, sets: List<WorkoutSet>): WorkoutProgress {
    val completed = workouts.filter { it.finishedAt != null }
    val completedIds = completed.map { it.id }.toSet()
    val completedSets = sets.filter { it.workoutId in completedIds }
    val setsByWorkout = completedSets.groupBy { it.workoutId }

    // Room supplies workouts newest first. Show the most recent seven from left to right.
    val recentVolumes = completed.take(7).reversed().map { workout ->
        setsByWorkout[workout.id].orEmpty().volume()
    }
    val exerciseRecords = completedSets.groupBy { it.exercise }.toSortedMap().values.map { history ->
        ExerciseRecord(history.maxBy { it.weight }, history.size, history.volume())
    }

    return WorkoutProgress(
        completed.size, completedSets.size, completedSets.volume(), recentVolumes, exerciseRecords
    )
}

private fun List<WorkoutSet>.volume(): Double = sumOf { it.weight * it.reps }
