package com.luna.budgetapp.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.luna.budgetapp.data.local.entity.BudgetEntity
import com.luna.budgetapp.data.local.entity.BudgetInteractorCategoryEntity
import com.luna.budgetapp.data.local.entity.BudgetVersionCategoryEntity
import com.luna.budgetapp.data.local.entity.BudgetVersionEntity
import com.luna.budgetapp.data.local.entity.BudgetVersionWithCategories
import com.luna.budgetapp.data.local.entity.BudgetWithInteractors
import com.luna.budgetapp.data.mapper.toEntity
import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.model.Category
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Dao
interface BudgetDao {

    @Query("SELECT * FROM budget")
    fun getBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budget where name = :name")
    fun getBudgetByName(name: String): Flow<BudgetEntity>

    @Query("SELECT * FROM budget where id = :budgetId")
    fun getBudgetById(budgetId: Long): Flow<BudgetEntity>

    @Query("SELECT * FROM budget where id = :budgetId")
    suspend fun getBudgetByIdOnce(budgetId: Long): BudgetEntity?

    @Transaction
    @Query("SELECT * FROM budget")
    fun getBudgetsWithInteractors(): Flow<List<BudgetWithInteractors>>

    @Transaction
    @Query("SELECT * FROM budget where id = :budgetId")
    fun getBudgetWithInteractorsById(budgetId: Long): Flow<BudgetWithInteractors?>

    @Transaction
    @Query("SELECT * FROM budget where id = :budgetId")
    suspend fun getBudgetWithInteractorsByIdOnce(budgetId: Long): BudgetWithInteractors?

    @Transaction
    @Query("SELECT * FROM budget where name = :name")
    fun getBudgetWithInteractorsByName(name: String): Flow<BudgetWithInteractors?>

    @Insert
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Insert
    suspend fun insertBudgets(budgets: List<BudgetEntity>): List<Long>

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInteractors(interactors: List<BudgetInteractorCategoryEntity>)

    @Transaction
    suspend fun insertBudgetsWithInteractors(budgetsWithInteractors: List<Pair<BudgetEntity, List<Category>>>) {
        budgetsWithInteractors.forEach { (entity, interactors) ->
            val id = insertBudget(entity)
            val childEntities = interactors.map { category ->
                BudgetInteractorCategoryEntity(budgetId = id, category = category)
            }
            insertInteractors(childEntities)
        }
    }
    
    @Query("DELETE FROM budget")
    suspend fun deleteAll()

    @Query("DELETE FROM budget_interactor_categories WHERE budgetId = :budgetId")
    suspend fun clearInteractors(budgetId: Long)

    @Transaction
    @Query("SELECT * FROM budget_version WHERE budget_id = :budgetId ORDER BY start_date")
    fun getVersions(budgetId: Long): Flow<List<BudgetVersionWithCategories>>

    @Transaction
    @Query("SELECT * FROM budget_version WHERE budget_id = :budgetId ORDER BY start_date")
    suspend fun getVersionsOnce(budgetId: Long): List<BudgetVersionWithCategories>

    @Insert
    suspend fun insertVersion(version: BudgetVersionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVersionCategories(categories: List<BudgetVersionCategoryEntity>)

    @Query("DELETE FROM budget_version WHERE budget_id = :budgetId")
    suspend fun deleteVersions(budgetId: Long)

    @Transaction
    suspend fun replaceVersions(budgetId: Long, versions: List<BudgetVersion>) {
        deleteVersions(budgetId)
        versions.forEach { version ->
            val versionId = insertVersion(version.toEntity(budgetId))
            insertVersionCategories(
                version.interactors.map { BudgetVersionCategoryEntity(versionId, it) }
            )
        }
    }

    @Transaction
    suspend fun insertBudgetWithVersions(
        budget: BudgetEntity,
        interactors: List<Category>,
        versions: List<BudgetVersion>
    ): Long {
        val id = insertBudget(budget)
        insertInteractors(interactors.map { BudgetInteractorCategoryEntity(id, it) })
        replaceVersions(id, versions)
        return id
    }

    @Transaction
    suspend fun updateBudgetWithVersions(
        budget: BudgetEntity,
        interactors: List<Category>,
        versions: List<BudgetVersion>
    ) {
        updateBudget(budget)
        clearInteractors(budget.id)
        insertInteractors(interactors.map { BudgetInteractorCategoryEntity(budget.id, it) })
        replaceVersions(budget.id, versions)
    }

    @Delete
    suspend fun deleteBudget(budget: BudgetEntity)

    @Query("""
        SELECT COALESCE(SUM(e.amount), 0.0) 
        FROM expenses e
        WHERE e.date = :targetDate
          AND e.category IN (
              SELECT category 
              FROM budget_interactor_categories 
              WHERE budgetId = :budgetId
          )
    """)
    fun getSpentAmountForBudgetOnDate(budgetId: Long, targetDate: LocalDate): Flow<Long>
}
