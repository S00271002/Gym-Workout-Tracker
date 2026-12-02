package com.example.gymworkouttracker

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class ReminderPolicyTest {
    private val scheduled = LocalTime.of(18, 30)

    @Test
    fun waitsUntilChosenTime() {
        assertFalse(reminderIsDue(LocalDateTime.of(2026, 12, 2, 18, 29), scheduled, ""))
        assertTrue(reminderIsDue(LocalDateTime.of(2026, 12, 2, 18, 30), scheduled, ""))
        assertTrue(reminderIsDue(LocalDateTime.of(2026, 12, 2, 23, 59), scheduled, ""))
    }

    @Test
    fun sendsAtMostOnceEachLocalDay() {
        assertFalse(reminderIsDue(LocalDateTime.of(2026, 12, 2, 20, 0), scheduled, "2026-12-02"))
        assertTrue(reminderIsDue(LocalDateTime.of(2026, 12, 3, 18, 30), scheduled, "2026-12-02"))
        assertFalse(reminderIsDue(LocalDateTime.of(2026, 12, 3, 0, 0), scheduled, "2026-12-02"))
    }
}
