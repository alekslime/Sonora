package com.sonora.playback

import kotlin.math.exp
import kotlin.random.Random

/** A needle in a groove: faint hiss and a few pops a second. Pure. */
internal class NeedleNoise(private val rate: Int) {
    private val random = Random(33)
    private val popFade = exp(-1.0 / (rate * POP_SECS)).toFloat()
    private val ease = (1.0 / (rate * EASE_SECS)).toFloat()
    private var level = 0f
    private var pop = 0f
    private var last = 0f

    val heard: Boolean get() = level > 0f

    fun stop() {
        level = 0f
        pop = 0f
    }

    /** The next sample; eases in while [on], out when not. [speed] 0..1: a slower record crackles less. */
    fun next(on: Boolean, speed: Float): Float {
        level = (if (on) level + ease else level - ease).coerceIn(0f, 1f)
        if (level == 0f) return 0f
        if (random.nextFloat() * rate < POPS_PER_SEC * speed) {
            pop = (random.nextFloat() * 0.8f + 0.2f) * POP * (if (random.nextBoolean()) 1 else -1)
        }
        pop *= popFade
        val white = random.nextFloat() * 2f - 1f
        // The difference of neighbours keeps the hiss thin rather than rumbling.
        val hiss = (white - last) * HISS * speed
        last = white
        return (hiss + pop) * level
    }

    private companion object {
        const val POPS_PER_SEC = 14f
        const val POP = 0.16f
        const val POP_SECS = 0.0007
        const val HISS = 0.004f
        const val EASE_SECS = 0.15
    }
}
