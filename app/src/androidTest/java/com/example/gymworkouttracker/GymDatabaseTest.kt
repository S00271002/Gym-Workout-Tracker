package com.example.gymworkouttracker

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class GymDatabaseTest {
    @Test
    fun workoutCrudAndSingleActiveSession() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, GymDatabase::class.java).build()
        try {
            val dao = database.workouts()
            dao.saveRoutine(Routine(name = "Push", exercises = "Bench Press"))
            val routine = dao.routines().first().single()
            dao.saveRoutine(routine.copy(name = "Push day"))
            assertEquals("Push day", dao.routines().first().single().name)
            val id = dao.startWorkout("Push day")
            assertEquals(id, dao.startWorkout("Second tap"))
            dao.saveSet(WorkoutSet(workoutId = id, exercise = "Bench Press", weight = 60.0, reps = 8))
            val set = dao.sets().first().single()
            dao.saveSet(set.copy(reps = 10))
            assertEquals(10, dao.sets().first().single().reps)
            dao.finishWorkout(id, 1000)
            dao.renameWorkout(id, "Monday push")
            val renamed = dao.workouts().first().first { it.id == id }
            assertEquals("Monday push", renamed.name)
            assertEquals(1000L, renamed.finishedAt)
            assertEquals(10, dao.sets().first().single().reps)
            assertNotEquals(id, dao.startWorkout("Next workout"))
            val finished = dao.workouts().first().first { it.id == id }
            dao.deleteWorkout(finished)
            assertTrue(dao.sets().first().isEmpty())
            dao.deleteRoutine(routine)
            assertTrue(dao.routines().first().isEmpty())
        } finally {
            database.close()
        }
    }
}
