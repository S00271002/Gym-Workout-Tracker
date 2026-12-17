package com.example.gymworkouttracker

import android.app.Application
import android.content.SharedPreferences
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class SettingsUiState(
    val theme: String = "System",
    val restSeconds: Int = 90,
    val handsFree: Boolean = false
)

class GymViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = WorkoutRepository(application)
    private val preferences = application.getSharedPreferences("settings", 0)
    val reminderScheduler = ReminderScheduler(application)
    private val _reminderSettings = MutableStateFlow(reminderScheduler.settings())
    val reminderSettings = _reminderSettings.asStateFlow()
    val reminderCheckActive = reminderScheduler.workManager
        .getWorkInfosForUniqueWorkFlow(ReminderScheduler.CHECK_NAME)
        .map { work -> work.any { !it.state.isFinished } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    private val reminderListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key?.startsWith("reminder_") == true) _reminderSettings.value = reminderScheduler.settings()
    }
    val routines = repository.routines
    val workouts = repository.workouts
    val sets = repository.sets
    val photos = repository.photos
    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()
    private val _settings = MutableStateFlow(
        SettingsUiState(
            theme = preferences.getString("theme", "System") ?: "System",
            restSeconds = preferences.getInt("rest", 90),
            handsFree = preferences.getBoolean("handsFree", false)
        )
    )
    val settings = _settings.asStateFlow()

    fun dismissError() {
        _error.value = null
    }

    init {
        preferences.registerOnSharedPreferenceChangeListener(reminderListener)
        write { repository.cleanOrphanPhotos() }
        write { reminderScheduler.ensureScheduled() }
    }

    override fun onCleared() {
        preferences.unregisterOnSharedPreferenceChangeListener(reminderListener)
        super.onCleared()
    }

    private fun write(done: () -> Unit = {}, action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _error.value = "Could not save your change. Please try again."
                return@launch
            }
            done()
        }
    }

    fun saveRoutine(id: Long, name: String, exercises: String, done: () -> Unit) = write(done) {
        require(name.isNotBlank() && exercises.isNotBlank())
        repository.saveRoutine(Routine(id, name.trim(), exercises.trim()))
    }

    fun deleteRoutine(routine: Routine) = write { repository.deleteRoutine(routine) }
    fun start(name: String, done: (Long) -> Unit) = write { done(repository.startWorkout(name)) }
    fun finish(id: Long, done: () -> Unit) = write(done) {
        repository.finishWorkout(id, System.currentTimeMillis())
    }
    fun saveSet(set: WorkoutSet, done: () -> Unit) = write(done) {
        require(set.exercise.isNotBlank() && set.weight.isFinite() && set.weight >= 0 && set.reps > 0)
        repository.saveSet(set.copy(exercise = set.exercise.trim()))
    }
    fun deleteSet(set: WorkoutSet) = write { repository.deleteSet(set) }
    fun configureReminders(enabled: Boolean, hour: Int, minute: Int, done: () -> Unit) = write(done) {
        reminderScheduler.configure(enabled, hour, minute)
    }
    fun checkReminderNow() = write { reminderScheduler.checkNow() }
    fun createCaptureFile() = repository.createCaptureFile()
    fun photoFile(photo: ProgressPhoto) = repository.photoFile(photo)

    fun deletePhoto(photo: ProgressPhoto, done: () -> Unit) = write(done) {
        repository.deletePhoto(photo)
    }
    fun savePhoto(capture: File, caption: String, done: () -> Unit) = write(done) {
        repository.savePhoto(capture, caption)
    }
    fun renameWorkout(id: Long, name: String, done: () -> Unit) = write(done) {
        require(name.isNotBlank())
        repository.renameWorkout(id, name.trim())
    }
    fun deleteWorkout(workout: Workout, done: () -> Unit) = write(done) {
        repository.deleteWorkout(workout)
    }

    fun changeTheme(value: String) {
        preferences.edit().putString("theme", value).apply()
        _settings.update { it.copy(theme = value) }
    }
    fun changeRest(value: Int) {
        preferences.edit().putInt("rest", value).apply()
        _settings.update { it.copy(restSeconds = value) }
    }
    fun changeHandsFree(value: Boolean) {
        preferences.edit().putBoolean("handsFree", value).apply()
        _settings.update { it.copy(handsFree = value) }
    }
}
