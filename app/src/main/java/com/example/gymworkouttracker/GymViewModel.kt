package com.example.gymworkouttracker

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class GymViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = GymDatabase.get(application).workouts()
    val photoStorage = PhotoStorage(application, dao)
    private val preferences = application.getSharedPreferences("settings", 0)
    val reminderScheduler = ReminderScheduler(application)
    val reminderSettings = MutableStateFlow(reminderScheduler.settings())
    val reminderCheckActive = reminderScheduler.workManager
        .getWorkInfosForUniqueWorkFlow(ReminderScheduler.CHECK_NAME)
        .map { work -> work.any { !it.state.isFinished } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    private val reminderListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key?.startsWith("reminder_") == true) reminderSettings.value = reminderScheduler.settings()
    }
    val routines = dao.routines().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val workouts = dao.workouts().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val sets = dao.sets().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val photos = dao.progressPhotos().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val error = MutableStateFlow<String?>(null)
    val theme = MutableStateFlow(preferences.getString("theme", "System") ?: "System")
    val restSeconds = MutableStateFlow(preferences.getInt("rest", 90))
    val handsFree = MutableStateFlow(preferences.getBoolean("handsFree", false))

    init {
        preferences.registerOnSharedPreferenceChangeListener(reminderListener)
        write { photoStorage.cleanOrphans() }
        write { reminderScheduler.ensureScheduled() }
    }

    override fun onCleared() {
        preferences.unregisterOnSharedPreferenceChangeListener(reminderListener)
        super.onCleared()
    }

    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (exception: Exception) {
                if (exception is kotlinx.coroutines.CancellationException) throw exception
                error.value = "Could not save your change. Please try again."
            }
        }
    }

    fun saveRoutine(id: Long, name: String, exercises: String, done: () -> Unit) = write {
        require(name.isNotBlank() && exercises.isNotBlank())
        dao.saveRoutine(Routine(id, name.trim(), exercises.trim()))
        done()
    }

    fun deleteRoutine(routine: Routine) = write { dao.deleteRoutine(routine) }
    fun start(name: String, done: (Long) -> Unit) = write { done(dao.startWorkout(name)) }
    fun finish(id: Long, done: () -> Unit) = write {
        dao.finishWorkout(id, System.currentTimeMillis())
        done()
    }
    fun saveSet(set: WorkoutSet, done: () -> Unit) = write {
        require(set.exercise.isNotBlank() && set.weight.isFinite() && set.weight >= 0 && set.reps > 0)
        dao.saveSet(set.copy(exercise = set.exercise.trim()))
        done()
    }
    fun deleteSet(set: WorkoutSet) = write { dao.deleteSet(set) }
    fun configureReminders(enabled: Boolean, hour: Int, minute: Int, done: () -> Unit) = write {
        reminderScheduler.configure(enabled, hour, minute)
        done()
    }
    fun checkReminderNow() = write { reminderScheduler.checkNow() }
    fun deletePhoto(photo: ProgressPhoto, done: () -> Unit) = write {
        photoStorage.delete(photo)
        done()
    }
    fun savePhoto(capture: File, caption: String, done: () -> Unit) = write {
        photoStorage.saveCapture(capture, caption)
        done()
    }
    fun renameWorkout(id: Long, name: String, done: () -> Unit) = write {
        require(name.isNotBlank())
        dao.renameWorkout(id, name.trim())
        done()
    }
    fun deleteWorkout(workout: Workout, done: () -> Unit) = write {
        dao.deleteWorkout(workout)
        done()
    }

    fun changeTheme(value: String) {
        preferences.edit().putString("theme", value).apply()
        theme.value = value
    }
    fun changeRest(value: Int) {
        preferences.edit().putInt("rest", value).apply()
        restSeconds.value = value
    }
    fun changeHandsFree(value: Boolean) {
        preferences.edit().putBoolean("handsFree", value).apply()
        handsFree.value = value
    }
}
