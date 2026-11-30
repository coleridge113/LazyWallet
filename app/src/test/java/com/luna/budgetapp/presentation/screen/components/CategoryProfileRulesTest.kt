package com.luna.budgetapp.presentation.screen.components

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import org.junit.Test

class CategoryProfileRulesTest {
    @Test fun `All and Custom are not saved profiles`() {
        assertThat(isSavedProfile("All")).isFalse()
        assertThat(isSavedProfile("Custom")).isFalse()
        assertThat(isSavedProfile("Work")).isTrue()
    }

    @Test fun `blank name is EMPTY`() {
        assertThat(profileNameError("", listOf("Work"))).isEqualTo(ProfileNameError.EMPTY)
        assertThat(profileNameError("   ", listOf("Work"))).isEqualTo(ProfileNameError.EMPTY)
    }

    @Test fun `existing name in any case or spacing is TAKEN`() {
        listOf("Work", "work", " WORK ", "work ").forEach {
            assertThat(profileNameError(it, listOf("All", "Work"))).isEqualTo(ProfileNameError.TAKEN)
        }
    }

    @Test fun `All and Custom are TAKEN even when not in the list`() {
        assertThat(profileNameError("all", emptyList())).isEqualTo(ProfileNameError.TAKEN)
        assertThat(profileNameError("Custom", emptyList())).isEqualTo(ProfileNameError.TAKEN)
    }

    @Test fun `new name is allowed`() {
        assertThat(profileNameError("Weekends", listOf("All", "Work"))).isNull()
    }

    @Test fun `isEdited treats missing keys as ticked`() {
        val full = Category.entries.associateWith { true }
        assertThat(isEdited(full, emptyMap())).isFalse()
        assertThat(isEdited(full, full + (Category.FOOD to false))).isTrue()
    }

    @Test fun `anyCategoryTicked`() {
        assertThat(anyCategoryTicked(Category.entries.associateWith { false })).isFalse()
        assertThat(anyCategoryTicked(Category.entries.associateWith { false } + (Category.FOOD to true))).isTrue()
        assertThat(anyCategoryTicked(emptyMap())).isTrue()
    }
}
