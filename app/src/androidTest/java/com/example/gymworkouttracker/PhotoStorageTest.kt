package com.example.gymworkouttracker

import android.content.ContextWrapper
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

class PhotoStorageTest {
    @Test
    fun saveAndDeleteKeepFileAndRecordTogether() = runBlocking {
        val target = InstrumentationRegistry.getInstrumentation().targetContext
        val root = File(target.cacheDir, "photo-test-${UUID.randomUUID()}")
        val context = object : ContextWrapper(target) {
            override fun getFilesDir(): File = File(root, "files")
            override fun getCacheDir(): File = File(root, "cache")
        }
        val database = Room.inMemoryDatabaseBuilder(target, GymDatabase::class.java).build()
        try {
            val dao = database.workouts()
            val storage = PhotoStorage(context, dao)
            val capture = storage.createCaptureFile()
            val bytes = byteArrayOf(1, 2, 3, 4)
            capture.writeBytes(bytes)
            storage.saveCapture(capture, "  First check-in  ")
            val photo = dao.progressPhotos().first().single()
            assertEquals("First check-in", photo.caption)
            assertFalse(capture.exists())
            assertArrayEquals(bytes, storage.photoFile(photo).readBytes())

            val orphan = File(storage.photoFile(photo).parentFile, "orphan.jpg")
            orphan.writeBytes(bytes)
            orphan.setLastModified(System.currentTimeMillis() - 48 * 60 * 60 * 1000L)
            val recent = File(orphan.parentFile, "recent.jpg")
            recent.writeBytes(bytes)
            storage.cleanOrphans()
            assertFalse(orphan.exists())
            assertTrue(recent.exists())
            assertTrue(storage.photoFile(photo).exists())

            storage.delete(photo)
            assertTrue(dao.progressPhotos().first().isEmpty())
            assertFalse(storage.photoFile(photo).exists())

            // A failed Room insert must remove the copied image and temporary capture.
            database.close()
            val failedCapture = storage.createCaptureFile()
            failedCapture.writeBytes(bytes)
            val failure = runCatching { storage.saveCapture(failedCapture, "Cannot save") }
            assertTrue(failure.isFailure)
            assertFalse(failedCapture.exists())
            assertEquals(listOf("recent.jpg"), recent.parentFile!!.listFiles()!!.map { it.name })
        } finally {
            database.close()
            root.deleteRecursively()
        }
    }
}
