package com.luna.budgetapp.data.firebase

import com.luna.budgetapp.data.firebase.models.Budget
import com.luna.budgetapp.data.firebase.models.BudgetVersionDoc
import com.luna.budgetapp.data.firebase.models.CategoryFilter
import com.luna.budgetapp.data.firebase.models.Expense
import com.luna.budgetapp.data.firebase.models.ExpensePreset
import com.luna.budgetapp.data.local.entity.BudgetEntity
import com.luna.budgetapp.data.local.entity.CategoryFilterEntity
import com.luna.budgetapp.data.local.entity.ExpenseEntity
import com.luna.budgetapp.data.local.entity.ExpensePresetEntity
import com.luna.budgetapp.domain.model.BUDGET_HISTORY_EPOCH
import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.getDateFilter
import com.luna.budgetapp.domain.model.toCategory
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Date

fun LocalDateTime.toDate(): Date {
    return Date.from(this.atZone(ZoneId.systemDefault()).toInstant())
}

fun Date.toLocalDateTime(): LocalDateTime {
    return this.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime()
}

fun LocalDate.toDate(): Date {
    return Date.from(this.atStartOfDay(ZoneId.systemDefault()).toInstant())
}

fun Date.toLocalDate(): LocalDate {
    return this.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
}

fun ExpenseEntity.toFirestoreModel(): Expense {
    return Expense(
        name = this.name,
        amount = this.amount,
        category = this.category.name,
        type = this.type,
        date = this.date.toDate() 
    )
}

fun Expense.toEntity(): ExpenseEntity {
    return ExpenseEntity(
        remoteId = this.id.ifBlank { null },
        name = this.name,
        amount = this.amount,
        category = this.category.toCategory(),
        type = this.type,
        date = this.date.toLocalDateTime()
    )
}

fun ExpensePresetEntity.toFirestoreModel(): ExpensePreset {
    return ExpensePreset(
        amount = this.amount,
        category = this.category.name,
        type = this.type,
        createdAt = this.createdAt.toDate(),
        position = this.position
    )
}

fun ExpensePreset.toEntity(): ExpensePresetEntity {
    return ExpensePresetEntity(
        id = 0,
        remoteId = this.id.ifBlank { null },
        amount = this.amount,
        category = this.category.toCategory(),
        type = this.type,
        createdAt = this.createdAt.toLocalDateTime()
    )
}

fun CategoryFilterEntity.toFirestoreModel(): CategoryFilter {
    return CategoryFilter(
        profileName = this.profileName,
        category = this.category.name,
        active = this.isActive
    )
}

fun CategoryFilter.toEntity(): CategoryFilterEntity {
    return CategoryFilterEntity(
        profileName = this.profileName,
        category = this.category.toCategory(),
        isActive = this.active
    )
}

fun BudgetVersion.toFirestoreModel(): BudgetVersionDoc {
    return BudgetVersionDoc(
        startEpochDay = this.startDate.toEpochDay(),
        limit = this.limit,
        interactors = this.interactors
    )
}

fun BudgetVersionDoc.toModel(): BudgetVersion {
    return BudgetVersion(
        startDate = LocalDate.ofEpochDay(this.startEpochDay),
        limit = this.limit,
        interactors = this.interactors
    )
}

/** A document saved before history existed gets its current setup as the only entry. */
fun Budget.historyOrSeed(): List<BudgetVersion> {
    return history.map { it.toModel() }
        .sortedBy { it.startDate }
        .ifEmpty { listOf(BudgetVersion(BUDGET_HISTORY_EPOCH, limit, interactors)) }
}

fun BudgetEntity.toFirestoreModel(interactors: List<Category>, history: List<BudgetVersion>): Budget {
    return Budget(
        limit = this.limit,
        name = this.name,
        frequency = this.frequency.getFriendlyName(),
        interactors = interactors,
        startDate = this.startDate.toDate(),
        endDate = this.endDate?.toDate(),
        history = history.map { it.toFirestoreModel() }
    )
}

fun Budget.toEntity(): BudgetEntity {
    return BudgetEntity(
        remoteId = this.id.ifBlank { null },
        limit = this.limit,
        name = this.name,
        frequency = this.frequency.getDateFilter(),
        startDate = this.startDate.toLocalDate(),
        endDate = this.endDate?.toLocalDate()
    )
}
