package com.luna.budgetapp.presentation.screen.analysis

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.screen.analysis.components.showLegend
import com.luna.budgetapp.presentation.screen.analysis.model.buildDonut
import org.junit.Test

class DonutLegendTest {
    @Test
    fun `empty period without selection has no legend`() {
        assertThat(showLegend(buildDonut(emptyList(), null))).isFalse()
    }

    @Test
    fun `empty period with kept selection shows the zero legend item`() {
        val state = buildDonut(emptyList(), Category.FOOD)
        assertThat(showLegend(state)).isTrue()
        assertThat(state.slices.single().amount).isEqualTo(0L)
    }
}
