package com.luna.budgetapp.presentation.screen.analysis

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.presentation.screen.analysis.components.sliceIndexAt
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

class DonutGeometryTest {
    private fun hit(x: Float, y: Float, fractions: List<Float>) =
        sliceIndexAt(x, y, 200f, 200f, 40f, fractions)

    @Test
    fun `top of ring hits first slice`() {
        assertThat(hit(100f, 5f, listOf(0.5f, 0.5f))).isEqualTo(0)
    }

    @Test
    fun `clockwise order`() {
        assertThat(hit(195f, 100f, listOf(0.25f, 0.75f))).isEqualTo(1)
        assertThat(hit(100f, 195f, listOf(0.6f, 0.4f))).isEqualTo(0)
    }

    @Test
    fun `hole and outside miss`() {
        assertThat(hit(100f, 100f, listOf(1f))).isNull()
        assertThat(hit(100f, 50f, listOf(1f))).isNull()
        assertThat(hit(0f, 0f, listOf(1f))).isNull()
    }

    @Test
    fun `single slice hit anywhere on ring`() {
        assertThat(hit(5f, 100f, listOf(1f))).isEqualTo(0)
        assertThat(hit(100f, 195f, listOf(1f))).isEqualTo(0)
    }

    @Test
    fun `tiny slice is hit on its raw arc`() {
        val angle = Math.toRadians(-90.0 - 0.9)
        val x = (100 + 80 * cos(angle)).toFloat()
        val y = (100 + 80 * sin(angle)).toFloat()
        assertThat(hit(x, y, listOf(0.995f, 0.005f))).isEqualTo(1)
    }

    @Test
    fun `zero slices are never hit`() {
        assertThat(hit(100f, 5f, listOf(0f, 1f))).isEqualTo(1)
    }
}
