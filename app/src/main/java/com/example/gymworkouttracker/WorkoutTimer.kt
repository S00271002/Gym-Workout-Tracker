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
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.math.ceil

private enum class TimerPhase { Idle, Armed, Countdown, TimedSet, Rest, Done }

@Composable
fun WorkoutTimer(model: GymViewModel, restTrigger: Int = 0) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val accelerometer = remember { manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) }
    val proximity = remember { manager.getDefaultSensor(Sensor.TYPE_PROXIMITY) }
    val settings by model.settings.collectAsStateWithLifecycle()
    val handsFree = settings.handsFree
    val rest = settings.restSeconds
    var phase by rememberSaveable { mutableStateOf(TimerPhase.Idle) }
    var deadline by rememberSaveable { mutableLongStateOf(0) }
    var seconds by remember { mutableIntStateOf(0) }
    var setDuration by rememberSaveable { mutableIntStateOf(30) }

    fun startTimer(nextPhase: TimerPhase, duration: Int) {
        deadline = SystemClock.elapsedRealtime() + duration * 1000L
        seconds = duration
        phase = nextPhase
    }

    var handledTrigger by rememberSaveable { mutableIntStateOf(restTrigger) }
    LaunchedEffect(restTrigger) {
        if (restTrigger != handledTrigger) {
            handledTrigger = restTrigger
            startTimer(TimerPhase.Rest, rest)
        }
    }

    // Absolute monotonic deadlines keep elapsed time correct across rotation/backgrounding.
    LaunchedEffect(phase, deadline) {
        if (deadline == 0L) return@LaunchedEffect
        while (true) {
            seconds = ceil((deadline - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceAtLeast(0)
            if (seconds == 0) {
                if (phase == TimerPhase.Countdown) {
                    startTimer(TimerPhase.TimedSet, setDuration)
                } else {
                    deadline = 0L
                    phase = TimerPhase.Done
                }
                break
            }
            delay(200)
        }
    }

    // Only listen while this screen is resumed and a gesture can perform an action.
    val activeSensor = if (handsFree) {
        when (phase) {
            TimerPhase.Armed -> accelerometer
            TimerPhase.Rest -> proximity
            else -> null
        }
    } else null

    if (activeSensor != null) {
        LifecycleResumeEffect(activeSensor) {
            val stillness = StillnessDetector()
            val coverGesture = CoverGestureDetector()
            val listener = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

                override fun onSensorChanged(event: SensorEvent) {
                    val now = SystemClock.elapsedRealtime()
                    if (phase == TimerPhase.Armed && event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        if (stillness.update(event.values[0], event.values[1], event.values[2], now)) {
                            startTimer(TimerPhase.Countdown, 5)
                        }
                    }
                    if (phase == TimerPhase.Rest && event.sensor.type == Sensor.TYPE_PROXIMITY) {
                        val near = event.values[0] < minOf(event.sensor.maximumRange, 5f)
                        if (coverGesture.update(near, now)) {
                            deadline = 0L
                            seconds = 0
                            phase = TimerPhase.Done
                        }
                    }
                }
            }
            manager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
            onPauseOrDispose { manager.unregisterListener(listener) }
        }
    }

    InfoCard("Workout timer", when (phase) {
        TimerPhase.Armed -> "Place the phone down and leave it still."
        TimerPhase.Countdown -> "Get ready · $seconds s"
        TimerPhase.TimedSet -> "Timed set · $seconds s"
        TimerPhase.Rest -> "Rest · $seconds s"
        TimerPhase.Done -> "Timer finished"
        TimerPhase.Idle -> "Choose a timed set or start your rest."
    }) {
        if (phase == TimerPhase.Idle || phase == TimerPhase.Done) {
            Row(horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(30, 45, 60).forEach { duration ->
                    FilterChip(selected = setDuration == duration, onClick = { setDuration = duration }, label = { Text("$duration s") })
                }
            }
            Button(onClick = { startTimer(TimerPhase.Countdown, 5) }) { Text("Start timed set") }
            if (handsFree && accelerometer != null) {
                OutlinedButton(onClick = { phase = TimerPhase.Armed }) { Text("Arm hands-free start") }
            }
            OutlinedButton(onClick = { startTimer(TimerPhase.Rest, rest) }) { Text("Start rest · $rest s") }
        } else {
            TextButton(onClick = {
                deadline = 0L
                seconds = 0
                phase = TimerPhase.Idle
            }) {
                Text(if (phase == TimerPhase.Rest) "End rest" else "Cancel timer")
            }
        }
        if (handsFree && accelerometer == null) Text("Accelerometer unavailable. Use Start timed set.")
        if (handsFree && proximity == null) Text("Proximity sensor unavailable. Use End rest.")
        if (handsFree && phase == TimerPhase.Rest && proximity != null) Text("Cover and uncover the proximity sensor to end rest.")
    }
}
