package com.example.gymworkouttracker

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProgressPhotosScreen(model: GymViewModel, openCamera: () -> Unit) {
    val photos by model.photos.collectAsStateWithLifecycle(initialValue = emptyList())
    val error by model.error.collectAsStateWithLifecycle()
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { Text("Progress photos", style = MaterialTheme.typography.headlineMedium) }
        item { Button(onClick = openCamera) { Text("Take progress photo") } }
        if (photos.isEmpty()) item { Text("Your saved photo check-ins will appear here.") }
        items(photos, key = { it.id }) { photo ->
            OutlinedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SavedPhoto(model.photoStorage.photoFile(photo), photo.caption.ifBlank { "Progress photo" })
                    if (photo.caption.isNotBlank()) Text(photo.caption)
                    Text(SimpleDateFormat("d MMM yyyy · HH:mm", Locale.getDefault()).format(Date(photo.capturedAt)))
                    TextButton(onClick = { deletingId = photo.id }) { Text("Delete photo") }
                }
            }
        }
    }
    val selected = photos.find { it.id == deletingId }
    if (selected != null) AlertDialog(
        onDismissRequest = { if (!deleting) deletingId = null },
        title = { Text("Delete photo?") },
        text = { Text("This removes the photo from this device. This cannot be undone.") },
        confirmButton = {
            TextButton(enabled = !deleting, onClick = {
                deleting = true
                model.deletePhoto(selected) { deletingId = null; deleting = false }
            }) { Text("Delete") }
        },
        dismissButton = {
            TextButton(enabled = !deleting, onClick = { deletingId = null }) { Text("Cancel") }
        }
    )
    LaunchedEffect(error) { if (error != null) deleting = false }
}

@Composable
fun SavedPhoto(file: File, description: String) {
    var loading by remember(file.path) { mutableStateOf(true) }
    val image by produceState<Bitmap?>(null, file.path) {
        loading = true
        value = withContext(Dispatchers.IO) { readPhoto(file) }
        loading = false
    }
    val bitmap = image
    when {
        loading -> Text("Loading photo…")
        bitmap == null -> Text("This photo file is unavailable. You can remove its entry.")
        else -> Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = description,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)
        )
    }
}

// Decode off the main thread at a bounded size, applying the JPEG's orientation.
private fun readPhoto(file: File): Bitmap? {
    if (!file.isFile) return null
    try {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1600) {
            options.inSampleSize *= 2
        }
        options.inJustDecodeBounds = false
        val bitmap = BitmapFactory.decodeFile(file.path, options) ?: return null
        val orientation = ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val transform = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> transform.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> transform.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> transform.setScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> { transform.setRotate(90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_90 -> transform.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> { transform.setRotate(-90f); transform.postScale(-1f, 1f) }
            ExifInterface.ORIENTATION_ROTATE_270 -> transform.setRotate(270f)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, transform, true)
    } catch (exception: IOException) {
        return null
    }
}
