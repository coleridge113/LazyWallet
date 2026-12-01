package com.luna.budgetapp.data.firebase.models

import com.google.firebase.firestore.DocumentId
import com.luna.budgetapp.domain.model.Category
import java.util.Date

data class Budget(
    @DocumentId val id: String = "",
    val limit: Long = 0L,
    val name: String = "",
    val frequency: String = "Monthly",
    val interactors: List<Category> = emptyList(),
    val startDate: Date = Date(),
    val endDate: Date? = null,
    val history: List<BudgetVersionDoc> = emptyList(),
)

/** One history entry inside a budget's document. The defaults give `toObjects` its no-arg constructor. */
data class BudgetVersionDoc(
    val startEpochDay: Long = 0L,
    val limit: Long = 0L,
    val interactors: List<Category> = emptyList(),
)
