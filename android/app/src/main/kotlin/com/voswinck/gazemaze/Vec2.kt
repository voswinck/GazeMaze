package com.voswinck.gazemaze

import kotlin.math.sqrt

data class Vec2(val x: Float, val y: Float) {
    val length: Float get() = sqrt(x * x + y * y)

    operator fun plus(other: Vec2) = Vec2(x + other.x, y + other.y)
    operator fun minus(other: Vec2) = Vec2(x - other.x, y - other.y)
    operator fun times(factor: Float) = Vec2(x * factor, y * factor)
    operator fun div(divisor: Float) = Vec2(x / divisor, y / divisor)
    infix fun dot(other: Vec2) = x * other.x + y * other.y

    /** Shortens the vector to [maxLength] when it is longer. */
    fun clampLength(maxLength: Float): Vec2 {
        val current = length
        return if (current > maxLength) this * (maxLength / current) else this
    }

    /**
     * Maps the vector to a steering input: anything shorter than [deadZone] is ignored and the
     * rest is rescaled so the output still spans 0..1.
     */
    fun withDeadZone(deadZone: Float): Vec2 {
        val current = length
        if (current <= deadZone) {
            return Zero
        }
        val scaled = (current.coerceAtMost(1f) - deadZone) / (1f - deadZone)
        return this * (scaled / current)
    }

    companion object {
        val Zero = Vec2(0f, 0f)
    }
}
