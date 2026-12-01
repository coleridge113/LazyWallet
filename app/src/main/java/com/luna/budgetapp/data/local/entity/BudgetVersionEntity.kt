package com.luna.budgetapp.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.luna.budgetapp.domain.model.Category
import java.time.LocalDate

@Entity(
    tableName = "budget_version",
    foreignKeys = [
        ForeignKey(
            entity = BudgetEntity::class,
            parentColumns = ["id"],
            childColumns = ["budget_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["budget_id"])]
)
data class BudgetVersionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "budget_id") val budgetId: Long,
    @ColumnInfo(name = "start_date") val startDate: LocalDate,
    @ColumnInfo(name = "limit") val limit: Long
)

@Entity(
    tableName = "budget_version_categories",
    primaryKeys = ["versionId", "category"],
    foreignKeys = [
        ForeignKey(
            entity = BudgetVersionEntity::class,
            parentColumns = ["id"],
            childColumns = ["versionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["versionId"])]
)
data class BudgetVersionCategoryEntity(
    val versionId: Long,
    val category: Category
)

data class BudgetVersionWithCategories(
    @Embedded val version: BudgetVersionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "versionId"
    )
    val categories: List<BudgetVersionCategoryEntity>
)
