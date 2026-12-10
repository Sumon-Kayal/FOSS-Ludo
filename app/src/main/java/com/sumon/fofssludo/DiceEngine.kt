package com.sumon.fofssludo

import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/** Fair six-sided dice. Keep one instance per game session. */
class DiceEngine {
    private val random = SecureRandom()
    private val rolling = AtomicBoolean(false)

    val isRolling: Boolean get() = rolling.get()

    private fun nextFace(): Int = random.nextInt(6) + 1

    /** Instant roll; rejects overlap with any other active roll. */
    fun roll(): Int {
        check(rolling.compareAndSet(false, true)) { "Dice is already rolling" }
        return try {
            nextFace()
        } finally {
            rolling.set(false)
        }
    }

    /**
     * Generates one final result before the animation. Preview faces are cosmetic.
     * Call from the main dispatcher for UI callbacks. The animation is cancellable.
     * onResult commits the result to game state before any animation delay.
     */
    suspend fun rollAnimated(
        onResult: (Int) -> Unit,
        onFace: (Int) -> Unit
    ): Int {
        check(rolling.compareAndSet(false, true)) { "Dice is already rolling" }
        try {
            val result = nextFace()
            onResult(result)
            repeat(10) {
                onFace(nextFace())
                delay(80L)
            }
            repeat(2) {
                onFace(nextFace())
                delay(100L)
            }
            onFace(result)
            delay(200L)
            return result
        } finally {
            rolling.set(false)
        }
    }
}
