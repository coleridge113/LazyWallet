package com.luna.budgetapp.data.local.repository

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.luna.budgetapp.data.firebase.toFirestoreModel
import com.luna.budgetapp.data.local.dao.BudgetDao
import com.luna.budgetapp.data.local.entity.BudgetEntity
import com.luna.budgetapp.data.mapper.toEntity
import com.luna.budgetapp.data.mapper.toModel
import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.model.withSaved
import kotlinx.coroutines.flow.Flow
import com.luna.budgetapp.domain.repository.BudgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import java.time.LocalDate
import java.util.UUID

class BudgetRepositoryImpl(
    private val dao: BudgetDao,
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : BudgetRepository {

    override fun getBudgets(): Flow<List<Budget>> {
        return dao.getBudgetsWithInteractors()
            .map { list ->
                list.map { it.toModel() }
            }.flowOn(Dispatchers.IO)
    }

    override fun getBudgetByName(name: String): Flow<Budget> {
        return dao.getBudgetWithInteractorsByName(name)
            .mapNotNull { compoundObj ->
                compoundObj?.toModel()
            }.flowOn(Dispatchers.IO)
    }

    override fun getBudgetById(budgetId: Long): Flow<Budget> {
        return dao.getBudgetWithInteractorsById(budgetId)
            .mapNotNull { it?.toModel() }
            .flowOn(Dispatchers.IO)
    }

    override fun getBudgetHistory(budgetId: Long): Flow<List<BudgetVersion>> {
        return dao.getVersions(budgetId)
            .map { list -> list.map { it.toModel() } }
            .flowOn(Dispatchers.IO)
    }

    override suspend fun insertBudget(budget: Budget, versionStart: LocalDate) {
        val userId = auth.currentUser?.uid
        val remoteId = UUID.randomUUID().toString()

        val generatedId = dao.insertBudgetWithVersions(
            budget = budget.toEntity().copy(remoteId = remoteId),
            interactors = budget.interactors,
            versions = emptyList<BudgetVersion>().withSaved(budget.toVersion(versionStart))
        )

        if (userId != null) {
            try {
                val budgetWithInteractors = dao.getBudgetWithInteractorsByIdOnce(generatedId)
                val firestoreModel = budgetWithInteractors?.budget
                    ?.toFirestoreModel(budget.interactors, savedVersions(generatedId))
                if (firestoreModel != null) {
                    firestore.collection("users").document(userId)
                        .collection("budgets").document(remoteId)
                        .set(firestoreModel)
                }
            } catch (e: Exception) {
                Log.e("Sync", "Failed to sync added budget", e)
            }
        }
    }

    override suspend fun updateBudget(budget: Budget, versionStart: LocalDate) {
        val oldWithChildren = dao.getBudgetWithInteractorsByIdOnce(budget.id)
            ?: throw IllegalArgumentException("Budget not found")

        val remoteId = oldWithChildren.budget.remoteId
        val userId = auth.currentUser?.uid

        val updatedParent = BudgetEntity(
            id = budget.id,
            remoteId = remoteId,
            limit = budget.limit,
            name = budget.name,
            frequency = budget.frequency,
            startDate = budget.startDate,
            endDate = budget.endDate
        )

        val versions = dao.getVersionsOnce(budget.id)
            .map { it.toModel() }
            .withSaved(budget.toVersion(versionStart))

        dao.updateBudgetWithVersions(updatedParent, budget.interactors, versions)

        if (userId != null && remoteId != null) {
            try {
                val firestoreModel =
                    updatedParent.toFirestoreModel(budget.interactors, savedVersions(budget.id))
                firestore.collection("users").document(userId)
                    .collection("budgets").document(remoteId)
                    .set(firestoreModel)
            } catch (e: Exception) {
                Log.e("Sync", "Failed to sync updated budget", e)
            }
        }
    }

    override suspend fun deleteBudget(budget: Budget) {
        val userId = auth.currentUser?.uid
        val entity = dao.getBudgetByIdOnce(budget.id) ?: return
        val remoteId = entity.remoteId

        dao.deleteBudget(budget.toEntity().copy(remoteId = remoteId))

        if (userId != null && remoteId != null) {
            try {
                firestore.collection("users").document(userId)
                    .collection("budgets").document(remoteId)
                    .delete()
            } catch (e: Exception) {
                Log.e("Sync", "Failed to sync deleted budget", e)
            }
        }
    }

    private suspend fun savedVersions(budgetId: Long): List<BudgetVersion> =
        dao.getVersionsOnce(budgetId).map { it.toModel() }

    private fun Budget.toVersion(startDate: LocalDate) =
        BudgetVersion(startDate, limit, interactors)
}
