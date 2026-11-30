package com.luna.budgetapp.presentation.model

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import org.junit.Test

class CategoryUiTest {
    @Test
    fun `every category has a colour and icon`() {
        Category.entries.forEach { category ->
            val option = CategoryOptions.valueOf(category.name)
            assertThat(category.color()).isEqualTo(option.chartColor)
            assertThat(category.icon()).isEqualTo(option.icon)
        }
    }
}
