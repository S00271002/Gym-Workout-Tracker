package com.example.gymworkouttracker

import java.time.LocalDateTime
import java.time.LocalTime

fun reminderIsDue(now: LocalDateTime, scheduledTime: LocalTime, lastSentDate: String): Boolean =
    !now.toLocalTime().isBefore(scheduledTime) && lastSentDate != now.toLocalDate().toString()
