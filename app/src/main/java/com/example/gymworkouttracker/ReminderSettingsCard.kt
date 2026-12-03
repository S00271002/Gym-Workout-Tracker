package com.example.gymworkouttracker

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSettingsCard(model: GymViewModel) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val settings by model.reminderSettings.collectAsStateWithLifecycle()
    val checking by model.reminderCheckActive.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf(false) }
    var editingTime by rememberSaveable { mutableStateOf(false) }
    var notificationsAllowed by remember { mutableStateOf(false) }

    fun hasPermission(): Boolean = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    fun refreshNotifications() {
        val channel = context.getSystemService(NotificationManager::class.java)
            .getNotificationChannel(TrainingReminderWorker.CHANNEL_ID)
        notificationsAllowed = hasPermission() && NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            channel?.importance != NotificationManager.IMPORTANCE_NONE
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refreshNotifications() }
    DisposableEffect(owner) {
        refreshNotifications()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshNotifications()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val time = String.format(Locale.getDefault(), "%02d:%02d", settings.hour, settings.minute)
    InfoCard("Training reminders", if (settings.enabled) "Daily after $time" else "Reminders are off") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Daily training reminder", modifier = Modifier.weight(1f))
            Switch(
                checked = settings.enabled,
                enabled = !saving,
                modifier = Modifier.semantics { contentDescription = "Daily training reminder" },
                onCheckedChange = { enabled ->
                    saving = true
                    model.configureReminders(enabled, settings.hour, settings.minute) {
                        saving = false
                        if (enabled && !hasPermission()) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            )
        }
        OutlinedButton(enabled = !saving, onClick = { editingTime = true }) { Text("Change reminder time · $time") }
        if (settings.enabled && !notificationsAllowed) {
            Text("Notifications are off. Reminder checks still record their result below.")
            TextButton(onClick = {
                if (!hasPermission()) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                }
            }) { Text("Enable notifications") }
        }
        Text("Checks run about every 15 minutes after your chosen time, when the battery is not low. A completed workout skips today's reminder.")
        OutlinedButton(enabled = !saving && !checking, onClick = { model.checkReminderNow() }) {
            Text(if (checking) "Reminder check queued or running…" else "Check reminder now")
        }
        Text(settings.status)
        if (settings.checkedAt > 0) {
            val checked = SimpleDateFormat("d MMM · HH:mm", Locale.getDefault()).format(Date(settings.checkedAt))
            Text("Last completed check · $checked")
        }
    }

    if (editingTime) {
        val picker = rememberTimePickerState(initialHour = settings.hour, initialMinute = settings.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { if (!saving) editingTime = false },
            title = { Text("Daily reminder time") },
            text = { TimeInput(state = picker) },
            confirmButton = {
                TextButton(enabled = !saving, onClick = {
                    saving = true
                    model.configureReminders(settings.enabled, picker.hour, picker.minute) {
                        saving = false
                        editingTime = false
                    }
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(enabled = !saving, onClick = { editingTime = false }) { Text("Cancel") }
            }
        )
    }
    LaunchedEffect(error) { if (error != null) saving = false }
}
