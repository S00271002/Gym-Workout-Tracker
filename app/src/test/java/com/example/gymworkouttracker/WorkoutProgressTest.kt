package com.example.gymworkouttracker

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutProgressTest {
    @Test
    fun progressCountsCompletedWorkoutsAndChartsTheLatestSeven() {
        val workouts = (9L downTo 1L).map { id ->
            Workout(id, "Workout $id", startedAt = id, finishedAt = if (id == 9L) null else id + 1)
        }
        val sets = workouts.map { workout ->
            WorkoutSet(workout.id, workout.id, "Bench press", workout.id.toDouble(), reps = 2)
        }

        val progress = calculateProgress(workouts, sets)

        assertEquals(8, progress.workoutCount)
        assertEquals(8, progress.setCount)
        assertEquals(72.0, progress.totalVolume, 0.0)
        assertEquals(listOf(4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0), progress.recentVolumes)
        assertEquals(8L, progress.exerciseRecords.single().bestSet.workoutId)
    }
}
