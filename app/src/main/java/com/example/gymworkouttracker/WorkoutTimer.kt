package com.example.gymworkouttracker

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.sqrt

@Composable
fun WorkoutTimer(model: GymViewModel) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val accelerometer = remember { manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val proximity = remember { manager.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    val handsFree by model.handsFree.collectAsStateWithLifecycle()
    val rest by model.restSeconds.collectAsStateWithLifecycle()
    var phase by rememberSaveable { mutableStateOf("idle") }
    var deadline by rememberSaveable { mutableLongStateOf(0) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }
    var setDuration by rememberSaveable { mutableIntStateOf(30) }
    val owner = LocalLifecycleOwner.current

    // Absolute monotonic deadlines keep elapsed time correct across rotation/backgrounding.
    LaunchedEffect(phase, deadline) {
        if (phase !in listOf("countdown", "set", "rest")) return@LaunchedEffect
        while (true) {
            seconds = ceil((deadline - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceAtLeast(0)
            if (seconds == 0) {
                if (phase == "countdown") {
                    deadline = SystemClock.elapsedRealtime() + setDuration * 1000L
                    phase = "set"
                } else {
                    phase = "done"
                }
                break
            }
            delay(200)
        }
    }

    // Only listen while this screen is resumed and a gesture can perform an action.
    DisposableEffect(owner, manager, handsFree, phase) {
        var stillSince = 0L
        var lastMagnitude = Float.NaN
        var covered = false
        var sawFar = false
        var coveredAt = 0L
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

            override fun onSensorChanged(event: SensorEvent) {
                val now = SystemClock.elapsedRealtime()
                if (phase == "armed" && event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    val magnitude = sqrt(event.values.sumOf { (it * it).toDouble() }).toFloat()
                    val still = abs(magnitude - SensorManager.GRAVITY_EARTH) < 0.5f &&
                        lastMagnitude.isFinite() && abs(magnitude - lastMagnitude) < 0.15f
                    lastMagnitude = magnitude
                    if (!still) stillSince = 0
                    else if (stillSince == 0L) stillSince = now
                    else if (now - stillSince >= 1500) {
                        deadline = now + 5000
                        phase = "countdown"
                    }
                }
                if (phase == "rest" && event.sensor.type == Sensor.TYPE_PROXIMITY) {
                    val near = event.values[0] < minOf(event.sensor.maximumRange, 5f)
                    if (!near && !covered) sawFar = true
                    if (near && sawFar && !covered) {
                        covered = true
                        coveredAt = now
                    }
                    if (!near && covered) {
                        if (now - coveredAt in 150..2000) {
                            seconds = 0
                            phase = "done"
                        }
                        covered = false
                        sawFar = true
                    }
                }
            }
        }
        fun stop() {
            manager.unregisterListener(listener)
            stillSince = 0
            covered = false
            sawFar = false
        }
        fun start() {
            stop()
            if (!handsFree) return
            if (phase == "armed" && accelerometer != null) {
                manager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_UI)
            }
            if (phase == "rest" && proximity != null) {
                manager.registerListener(listener, proximity, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) start()
            if (event == Lifecycle.Event.ON_PAUSE) stop()
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose {
            stop()
            owner.lifecycle.removeObserver(observer)
        }
    }

    InfoCard("Workout timer", when (phase) {
        "armed" -> "Place the phone down and leave it still."
        "countdown" -> "Get ready · $seconds s"
        "set" -> "Timed set · $seconds s"
        "rest" -> "Rest · $seconds s"
        "done" -> "Timer finished"
        else -> "Choose a timed set or start your rest."
    }) {
        if (phase in listOf("idle", "done")) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(30, 45, 60).forEach { duration ->
                    FilterChip(selected = setDuration == duration, onClick = { setDuration = duration }, label = { Text("$duration s") })
                }
            }
            Button(onClick = {
                deadline = SystemClock.elapsedRealtime() + 5000
                phase = "countdown"
            }) { Text("Start timed set") }
            if (handsFree && accelerometer != null) {
                OutlinedButton(onClick = { phase = "armed" }) { Text("Arm hands-free start") }
            }
            OutlinedButton(onClick = {
                deadline = SystemClock.elapsedRealtime() + rest * 1000L
                phase = "rest"
            }) { Text("Start rest · $rest s") }
        } else {
            TextButton(onClick = { phase = "idle"; seconds = 0 }) {
                Text(if (phase == "rest") "End rest" else "Cancel timer")
            }
        }
        if (handsFree && accelerometer == null) Text("Accelerometer unavailable. Use Start timed set.")
        if (handsFree && proximity == null) Text("Proximity sensor unavailable. Use End rest.")
        if (handsFree && phase == "rest" && proximity != null) Text("Cover and uncover the proximity sensor to end rest.")
    }
}
