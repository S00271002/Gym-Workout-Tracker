package com.example.gymworkouttracker

import kotlin.math.abs
import kotlin.math.sqrt

class StillnessDetector {
    private var lastX = Float.NaN
    private var lastY = Float.NaN
    private var lastZ = Float.NaN
    private var stillSince: Long? = null

    fun update(x: Float, y: Float, z: Float, timeMillis: Long): Boolean {
        val magnitude = sqrt((x * x + y * y + z * z).toDouble())
        val dx = x - lastX
        val dy = y - lastY
        val dz = z - lastZ
        val change = sqrt((dx * dx + dy * dy + dz * dz).toDouble())
        val stable = abs(magnitude - 9.80665) < 0.5 && lastX.isFinite() && change < 0.15
        lastX = x
        lastY = y
        lastZ = z
        if (!stable) {
            stillSince = null
            return false
        }
        val started = stillSince
        if (started == null || timeMillis < started) {
            stillSince = timeMillis
            return false
        }
        return timeMillis - started >= 1500
    }

    fun reset() {
        lastX = Float.NaN
        lastY = Float.NaN
        lastZ = Float.NaN
        stillSince = null
    }
}

class CoverGestureDetector {
    private var sawUncovered = false
    private var coveredAt: Long? = null

    fun update(near: Boolean, timeMillis: Long): Boolean {
        if (near) {
            if (sawUncovered && coveredAt == null) coveredAt = timeMillis
            return false
        }
        val started = coveredAt
        coveredAt = null
        sawUncovered = true
        return started != null && timeMillis - started in 150..2000
    }

    fun reset() {
        sawUncovered = false
        coveredAt = null
    }
}
