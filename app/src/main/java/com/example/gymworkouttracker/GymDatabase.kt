package com.example.gymworkouttracker

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val exercises: String
)

@Entity
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null
)

@Entity(
    foreignKeys = [ForeignKey(
        entity = Workout::class, parentColumns = ["id"], childColumns = ["workoutId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("workoutId")]
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exercise: String,
    val weight: Double,
    val reps: Int
)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM Routine ORDER BY name")
    fun routines(): Flow<List<Routine>>

    @Upsert suspend fun saveRoutine(routine: Routine)
    @Delete suspend fun deleteRoutine(routine: Routine)

    @Query("SELECT * FROM Workout ORDER BY startedAt DESC")
    fun workouts(): Flow<List<Workout>>

    @Query("SELECT * FROM WorkoutSet ORDER BY id")
    fun sets(): Flow<List<WorkoutSet>>

    // The transaction prevents two taps from creating concurrent active sessions.
    @Transaction
    suspend fun startWorkout(name: String): Long {
        return activeWorkout()?.id ?: insertWorkout(Workout(name = name))
    }

    @Query("SELECT * FROM Workout WHERE finishedAt IS NULL LIMIT 1")
    suspend fun activeWorkout(): Workout?

    @Insert suspend fun insertWorkout(workout: Workout): Long
    @Upsert suspend fun saveSet(set: WorkoutSet)
    @Delete suspend fun deleteSet(set: WorkoutSet)

    @Query("UPDATE Workout SET finishedAt = :time WHERE id = :id")
    suspend fun finishWorkout(id: Long, time: Long)

    @Query("UPDATE Workout SET name = :name WHERE id = :id")
    suspend fun renameWorkout(id: Long, name: String)

    @Delete suspend fun deleteWorkout(workout: Workout)
}

@Database(entities = [Routine::class, Workout::class, WorkoutSet::class], version = 1, exportSchema = true)
abstract class GymDatabase : RoomDatabase() {
    abstract fun workouts(): WorkoutDao

    companion object {
        @Volatile private var instance: GymDatabase? = null

        fun get(context: Context): GymDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, GymDatabase::class.java, "gym.db"
            ).build().also { instance = it }
        }
    }
}
