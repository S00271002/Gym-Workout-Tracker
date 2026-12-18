package com.example.gymworkouttracker

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor

@Composable
fun PhotoCameraScreen(
    error: String?,
    onSavePhoto: (Bitmap, String, () -> Unit) -> Unit,
    close: () -> Unit
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val latestClose by rememberUpdatedState(close)
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    var permission by remember { mutableStateOf(false) }
    var caption by rememberSaveable { mutableStateOf("") }
    var front by rememberSaveable { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var attached by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permission = it }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            // Keep the native camera texture inside its viewport when the form scrolls.
            outlineProvider = android.view.ViewOutlineProvider.BOUNDS
            clipToOutline = true
        }
    }
    val preview = remember { Preview.Builder().build() }
    val capture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    // Refresh permission after the user returns from app settings or a system prompt.
    DisposableEffect(owner) {
        fun refreshPermission() {
            permission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        }
        refreshPermission()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshPermission()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(owner, permission, front) {
        var active = true
        var provider: ProcessCameraProvider? = null
        ready = false
        attached = true
        cameraError = null
        if (permission) {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (active) {
                    try {
                        val cameraProvider = future.get()
                        provider = cameraProvider
                        val selector = if (front) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        if (!cameraProvider.hasCamera(selector)) {
                            cameraError = "This camera is unavailable. Try switching cameras."
                        } else {
                            preview.surfaceProvider = previewView.surfaceProvider
                            cameraProvider.bindToLifecycle(owner, selector, preview, capture)
                            ready = true
                        }
                    } catch (exception: Exception) {
                        cameraError = "Could not open the camera. Check camera access and try again."
                    }
                }
            }, ContextCompat.getMainExecutor(context))
        }
        onDispose {
            active = false
            attached = false
            ready = false
            provider?.unbind(preview, capture)
        }
    }

    Screen {
        Text("Photo check-in", style = MaterialTheme.typography.headlineMedium)
        if (!permission) {
            Text("Allow camera access to preview and capture your progress photo.")
            Button(onClick = { request.launch(Manifest.permission.CAMERA) }) { Text("Allow camera") }
            TextButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
            }) { Text("Open app settings") }
        } else {
            AndroidView(factory = { previewView }, modifier = Modifier.fillMaxWidth().height(300.dp))
            cameraError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            OutlinedTextField(
                value = caption, onValueChange = { caption = it },
                label = { Text("Caption (optional)") },
                enabled = !busy, modifier = Modifier.fillMaxWidth()
            )
            OutlinedButton(enabled = !busy, onClick = { front = !front }) { Text("Switch camera") }
            Button(enabled = ready && !busy, onClick = {
                busy = true
                cameraError = null
                try {
                    val savedCaption = caption
                    capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                    capture.takePicture(
                        Dispatchers.Default.asExecutor(),
                        object : ImageCapture.OnImageCapturedCallback() {
                            override fun onCaptureSuccess(image: ImageProxy) {
                                val bitmap = try {
                                    image.toUprightBitmap()
                                } catch (_: Exception) {
                                    mainExecutor.execute {
                                        busy = false
                                        cameraError = "Could not process the photo. Please try again."
                                    }
                                    return
                                }

                                mainExecutor.execute {
                                    onSavePhoto(bitmap, savedCaption) {
                                        busy = false
                                        if (attached) latestClose()
                                    }
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                mainExecutor.execute {
                                    busy = false
                                    cameraError = "Could not capture the photo. Please try again."
                                }
                            }
                        }
                    )
                } catch (exception: Exception) {
                    busy = false
                    cameraError = "Could not start photo capture. Please try again."
                }
            }) { Text(if (busy) "Saving photo…" else "Capture and save") }
        }
    }
    LaunchedEffect(error) { if (error != null) busy = false }
}

private fun ImageProxy.toUprightBitmap(): Bitmap {
    val rotation: Int
    val bitmap = try {
        rotation = imageInfo.rotationDegrees
        toBitmap()
    } finally {
        close()
    }
    if (rotation == 0) return bitmap

    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}
