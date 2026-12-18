package com.example.gymworkouttracker

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

class PhotoStorage(context: Context, private val dao: WorkoutDao) {
    private val photos = File(context.filesDir, "progress-photos")
    private val captures = File(context.cacheDir, "progress-captures")
    private val mutex = Mutex()

    fun createCaptureFile(): File {
        check(captures.mkdirs() || captures.isDirectory) { "Could not create camera storage" }
        return File.createTempFile("capture-", ".jpg", captures)
    }

    fun photoFile(photo: ProgressPhoto): File {
        require(photo.fileName.matches(Regex("[a-zA-Z0-9-]+\\.jpg")))
        return File(photos, photo.fileName)
    }

    suspend fun saveCapture(bitmap: Bitmap, caption: String): Long = withContext(Dispatchers.IO + NonCancellable) {
        val capture = createCaptureFile()
        try {
            capture.outputStream().use { output ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, output)) {
                    throw IOException("Could not encode the captured photo")
                }
            }
            saveCapture(capture, caption)
        } finally {
            capture.delete()
        }
    }

    // Complete the file/row hand-off even if navigation cancels the caller.
    // A process interruption can leave an orphan, which cleanup removes on a later launch.
    suspend fun saveCapture(source: File, caption: String): Long = withContext(Dispatchers.IO + NonCancellable) {
        mutex.withLock {
            require(source.parentFile?.canonicalFile == captures.canonicalFile)
            require(source.isFile && source.length() > 0) { "The camera did not produce an image" }
            check(photos.mkdirs() || photos.isDirectory) { "Could not create photo storage" }
            val name = "${UUID.randomUUID()}.jpg"
            val destination = File(photos, name)
            try {
                source.copyTo(destination)
                dao.insertPhoto(ProgressPhoto(fileName = name, caption = caption.trim()))
            } catch (exception: Exception) {
                destination.delete()
                throw exception
            } finally {
                source.delete()
            }
        }
    }

    suspend fun delete(photo: ProgressPhoto) = withContext(Dispatchers.IO + NonCancellable) {
        mutex.withLock {
            val image = photoFile(photo)
            dao.deletePhoto(photo)
            if (image.exists() && !image.delete()) {
                throw IOException("Photo record removed, but image cleanup must be retried")
            }
        }
    }

    suspend fun cleanOrphans() = withContext(Dispatchers.IO) {
        mutex.withLock {
            val referenced = dao.progressPhotos().first().map { it.fileName }.toSet()
            // The grace period also protects captures in flight during process recovery.
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
            photos.listFiles()?.filter { it.isFile && it.name !in referenced && it.lastModified() < cutoff }
                ?.forEach { it.delete() }
            captures.listFiles()?.filter { it.isFile && it.lastModified() < cutoff }
                ?.forEach { it.delete() }
        }
    }
}
