package com.example.gymworkouttracker

import android.content.Context
import java.io.File

class WorkoutRepository(context: Context) {
    private val dao = GymDatabase.get(context).workouts()
    private val photoStorage = PhotoStorage(context.applicationContext, dao)

    val routines = dao.routines()
    val workouts = dao.workouts()
    val sets = dao.sets()
    val photos = dao.progressPhotos()

    suspend fun saveRoutine(routine: Routine) = dao.saveRoutine(routine)
    suspend fun deleteRoutine(routine: Routine) = dao.deleteRoutine(routine)

    suspend fun startWorkout(name: String) = dao.startWorkout(name)
    suspend fun activeWorkout() = dao.activeWorkout()
    suspend fun finishWorkout(id: Long, time: Long) = dao.finishWorkout(id, time)
    suspend fun renameWorkout(id: Long, name: String) = dao.renameWorkout(id, name)
    suspend fun deleteWorkout(workout: Workout) = dao.deleteWorkout(workout)
    suspend fun hasCompletedWorkoutBetween(start: Long, end: Long) =
        dao.hasCompletedWorkoutBetween(start, end)

    suspend fun saveSet(set: WorkoutSet) = dao.saveSet(set)
    suspend fun deleteSet(set: WorkoutSet) = dao.deleteSet(set)

    fun createCaptureFile() = photoStorage.createCaptureFile()
    fun photoFile(photo: ProgressPhoto) = photoStorage.photoFile(photo)
    suspend fun savePhoto(capture: File, caption: String) = photoStorage.saveCapture(capture, caption)
    suspend fun deletePhoto(photo: ProgressPhoto) = photoStorage.delete(photo)
    suspend fun cleanOrphanPhotos() = photoStorage.cleanOrphans()
}
