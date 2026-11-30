package com.luna.budgetapp.presentation.screen.analysis.components

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Index of the donut slice under a touch point, or null for the hole / outside the ring.
 * Angles start at 12 o'clock and run clockwise; [fractions] are each slice's share of the total
 * (0 for slices with no spend, which are never hit). Uses the raw sweep, without the drawn gaps.
 */
internal fun sliceIndexAt(
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    ringWidth: Float,
    fractions: List<Float>,
): Int? {
    val dx = x - width / 2f
    val dy = y - height / 2f
    val outer = min(width, height) / 2f
    val distance = hypot(dx, dy)
    if (distance > outer || distance < outer - ringWidth) return null

    val degrees = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble()))
    val wrapped = (((degrees + 90.0) % 360.0) + 360.0) % 360.0
    // atan2 rounding can put exactly 12 o'clock a hair under 360 instead of 0.
    val clockwiseFromTop = if (wrapped > 360.0 - 1e-4) 0.0 else wrapped

    var end = 0.0
    var lastHittable: Int? = null
    fractions.forEachIndexed { index, fraction ->
        if (fraction <= 0f) return@forEachIndexed
        end += fraction * 360.0
        lastHittable = index
        if (clockwiseFromTop < end) return index
    }
    // Rounding can leave a sliver past the last slice's end.
    return lastHittable
}
