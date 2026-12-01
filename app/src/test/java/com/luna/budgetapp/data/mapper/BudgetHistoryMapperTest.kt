package com.luna.budgetapp.data.mapper

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.data.firebase.historyOrSeed
import com.luna.budgetapp.data.firebase.models.Budget
import com.luna.budgetapp.data.firebase.models.BudgetVersionDoc
import com.luna.budgetapp.data.firebase.toFirestoreModel
import com.luna.budgetapp.data.firebase.toModel
import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.model.Category
import org.junit.Test
import java.time.LocalDate

class BudgetHistoryMapperTest {

    @Test fun `a doc without history seeds one entry from the budget at the epoch`() {
        val doc = Budget(limit = 1_500_000, interactors = listOf(Category.BILLS))

        assertThat(doc.historyOrSeed()).containsExactly(
            BudgetVersion(LocalDate.ofEpochDay(0), 1_500_000, listOf(Category.BILLS))
        )
    }

    @Test fun `history items are returned ascending by start date`() {
        val november = BudgetVersion(LocalDate.of(2026, 11, 1), 1_500_000, listOf(Category.BILLS))
        val december = BudgetVersion(LocalDate.of(2026, 12, 1), 1_000_000, listOf(Category.FOOD))
        val doc = Budget(
            limit = 1_000_000,
            interactors = listOf(Category.FOOD),
            history = listOf(december.toFirestoreModel(), november.toFirestoreModel())
        )

        assertThat(doc.historyOrSeed()).containsExactly(november, december).inOrder()
    }

    @Test fun `a version survives the round trip through the Firestore model`() {
        val version = BudgetVersion(LocalDate.of(2026, 12, 1), 1_000_000, listOf(Category.BILLS))

        assertThat(version.toFirestoreModel().toModel()).isEqualTo(version)
    }

    // toObjects() builds nested items through the no-arg constructor.
    @Test fun `the version doc has a no-arg constructor`() {
        assertThat(BudgetVersionDoc::class.java.getConstructor().newInstance())
            .isEqualTo(BudgetVersionDoc(0L, 0L, emptyList()))
    }
}
