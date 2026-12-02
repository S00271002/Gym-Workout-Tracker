package com.example.gymworkouttracker

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class ProgressPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val caption: String = "",
    val capturedAt: Long = System.currentTimeMillis()
)
