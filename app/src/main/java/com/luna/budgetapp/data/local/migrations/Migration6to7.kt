package com.luna.budgetapp.data.local.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the budget history, seeding each budget's current setup from epoch day 0. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `budget_version` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `budget_id` INTEGER NOT NULL, `start_date` INTEGER NOT NULL, `limit` INTEGER NOT NULL, FOREIGN KEY(`budget_id`) REFERENCES `budget`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_version_budget_id` ON `budget_version` (`budget_id`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `budget_version_categories` (`versionId` INTEGER NOT NULL, `category` TEXT NOT NULL, PRIMARY KEY(`versionId`, `category`), FOREIGN KEY(`versionId`) REFERENCES `budget_version`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_budget_version_categories_versionId` ON `budget_version_categories` (`versionId`)")

        db.execSQL(
            "INSERT INTO `budget_version` (`budget_id`, `start_date`, `limit`) " +
                "SELECT `id`, 0, `limit` FROM `budget`"
        )
        db.execSQL(
            "INSERT INTO `budget_version_categories` (`versionId`, `category`) " +
                "SELECT v.`id`, c.`category` FROM `budget_version` v " +
                "JOIN `budget_interactor_categories` c ON c.`budgetId` = v.`budget_id`"
        )
    }
}
