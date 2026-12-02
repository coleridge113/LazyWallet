package com.luna.budgetapp.presentation.screen.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FloatingNavBarTest {
    private val primary = Color(0xFFE78A4E)
    private val background = Color(0xFF282828)

    @Test
    fun containerColorIsOpaque() {
        assertThat(floatingNavContainerColor(primary, background).alpha).isEqualTo(1f)
    }

    @Test
    fun containerColorBlendsTwelvePercent() {
        val result = floatingNavContainerColor(primary, background)
        fun expected(p: Float, b: Float) = b + (p - b) * 0.12f
        assertThat(result.red).isWithin(0.002f).of(expected(primary.red, background.red))
        assertThat(result.green).isWithin(0.002f).of(expected(primary.green, background.green))
        assertThat(result.blue).isWithin(0.002f).of(expected(primary.blue, background.blue))
    }

    @Test
    fun contentPaddingCoversBarGapAndBreathingRoom() {
        assertThat(FloatingNavDefaults.ContentPadding)
            .isEqualTo(FloatingNavDefaults.BarHeight + FloatingNavDefaults.BottomGap + 16.dp)
    }
}
