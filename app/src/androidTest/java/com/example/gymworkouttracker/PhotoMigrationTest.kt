package com.example.gymworkouttracker

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class PhotoMigrationTest {
    @Test
    fun upgradePreservesWorkoutDataAndSupportsPhotos() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "photo-migration-${UUID.randomUUID()}.db"
        val path = context.getDatabasePath(name)
        path.parentFile!!.mkdirs()
        val schema = instrumentation.context.assets
            .open("com.example.gymworkouttracker.GymDatabase/1.json")
            .bufferedReader().use { JSONObject(it.readText()).getJSONObject("database") }

        // Create the actual exported v1 schema, then open it through Room's upgrade path.
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            val entities = schema.getJSONArray("entities")
            for (index in 0 until entities.length()) {
                val entity = entities.getJSONObject(index)
                old.execSQL(entity.getString("createSql").replace("\u0024{TABLE_NAME}", entity.getString("tableName")))
                val indices = entity.optJSONArray("indices") ?: JSONArray()
                for (item in 0 until indices.length()) {
                    old.execSQL(indices.getJSONObject(item).getString("createSql")
                        .replace("\u0024{TABLE_NAME}", entity.getString("tableName")))
                }
            }
            old.execSQL("INSERT INTO Routine VALUES (1, 'Push', 'Bench Press')")
            old.execSQL("INSERT INTO Workout VALUES (1, 'Monday', 100, 200)")
            old.execSQL("INSERT INTO WorkoutSet VALUES (1, 1, 'Bench Press', 60, 8)")
            old.version = 1
        }
        val database = Room.databaseBuilder(context, GymDatabase::class.java, name)
            .addMigrations(GymDatabase.MIGRATION_1_2).build()
        try {
            val dao = database.workouts()
            assertEquals("Push", dao.routines().first().single().name)
            assertEquals("Monday", dao.workouts().first().single().name)
            assertEquals(8, dao.sets().first().single().reps)
            val id = dao.insertPhoto(ProgressPhoto(fileName = "progress.jpg", caption = "First check-in"))
            val photo = dao.progressPhotos().first().single()
            assertEquals(id, photo.id)
            assertEquals("First check-in", photo.caption)
            dao.deletePhoto(photo)
            assertTrue(dao.progressPhotos().first().isEmpty())
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}
