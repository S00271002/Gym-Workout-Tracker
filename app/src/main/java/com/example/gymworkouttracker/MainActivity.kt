package com.example.gymworkouttracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.gymworkouttracker.ui.theme.GymWorkoutTrackerTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateOf

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GymWorkoutTrackerTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    ActiveWorkoutScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun Reps(exercise: String, reps: Int, modifier: Modifier = Modifier) {
    val message =
        if(reps > 0){
            "$exercise: $reps reps"
            }
        else{
        "No reps logged"
        }
    Text(
        text = message,
        modifier = modifier
    )
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(
        text = "Hello $name!",
        modifier = modifier
    )
}
@Preview(showBackground = true)
@Composable
fun ActiveWorkoutScreen(modifier: Modifier = Modifier) {

    val repCount = rememberSaveable { mutableIntStateOf(0) }
    val weight = rememberSaveable { mutableStateOf("") }
    val loggedSet = rememberSaveable { mutableStateOf("") }
    val weightKg = weight.value.trim().toDoubleOrNull()
    Column(modifier = modifier){

        Greeting("Fraser")

        Reps(exercise = "Bench Press", reps = repCount.intValue)

        OutlinedTextField(
            value = weight.value,
            onValueChange = { newText -> weight.value = newText },
            label = { Text("Weight (kg)") },
            singleLine = true
        )

        Button(onClick = { repCount.intValue += 1 }) {
            Text("Add rep")
        }
        Button(
            enabled = weightKg != null && weightKg.isFinite() &&
                    weightKg >= 0 && repCount.intValue > 0,
            onClick = {
                loggedSet.value = "${weightKg} kg × ${repCount.intValue} reps"
                repCount.intValue = 0


            }
        ) {
            Text("Log set")
        }

        if (loggedSet.value.isNotEmpty()) {
            Text("Last set · ${loggedSet.value}")
        }
        Button(onClick = { repCount.intValue = 0 }) {
            Text("Reset")
        }
        Reps("Squats", reps = 0)
    }
}


