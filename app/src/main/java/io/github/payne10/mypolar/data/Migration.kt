package io.github.payne10.mypolar.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 -> v2: add medication, warning-sign, tag, safety-plan and settings tables. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `medications` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `dose` TEXT NOT NULL,
                `schedule` TEXT NOT NULL,
                `active` INTEGER NOT NULL,
                `reminderEnabled` INTEGER NOT NULL,
                `reminderMinutes` INTEGER
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `medication_logs` (
                `medicationId` INTEGER NOT NULL,
                `date` INTEGER NOT NULL,
                `taken` INTEGER NOT NULL,
                PRIMARY KEY(`medicationId`, `date`),
                FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_logs_medicationId` ON `medication_logs` (`medicationId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_logs_date` ON `medication_logs` (`date`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `warning_signs` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `text` TEXT NOT NULL,
                `active` INTEGER NOT NULL,
                `kind` TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `entry_warnings` (
                `date` INTEGER NOT NULL,
                `warningId` INTEGER NOT NULL,
                PRIMARY KEY(`date`, `warningId`),
                FOREIGN KEY(`warningId`) REFERENCES `warning_signs`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_warnings_warningId` ON `entry_warnings` (`warningId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tags` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `active` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `entry_tags` (
                `date` INTEGER NOT NULL,
                `tagId` INTEGER NOT NULL,
                PRIMARY KEY(`date`, `tagId`),
                FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`)
                    ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_entry_tags_tagId` ON `entry_tags` (`tagId`)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `safety_plan` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `reasonsForLiving` TEXT NOT NULL,
                `personalWarningSigns` TEXT NOT NULL,
                `copingStrategies` TEXT NOT NULL,
                `peopleToContact` TEXT NOT NULL,
                `professionalContact` TEXT NOT NULL,
                `emergencyNumber` TEXT NOT NULL,
                `hospital` TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `settings` (
                `id` INTEGER PRIMARY KEY NOT NULL,
                `dailyLogEnabled` INTEGER NOT NULL,
                `dailyLogMinutes` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

/**
 * v2 -> v3: record when each medication was started/stopped so historical adherence is
 * computed against the medications expected on that day, not today's list.
 * Existing rows have no reliable history; their first/last log dates are the best estimate.
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `medications` ADD COLUMN `startedOn` INTEGER")
        db.execSQL("ALTER TABLE `medications` ADD COLUMN `stoppedOn` INTEGER")
        db.execSQL(
            "UPDATE `medications` SET `startedOn` = " +
                "(SELECT MIN(`date`) FROM `medication_logs` WHERE `medicationId` = `medications`.`id`)"
        )
        db.execSQL(
            "UPDATE `medications` SET `stoppedOn` = " +
                "(SELECT MAX(`date`) FROM `medication_logs` WHERE `medicationId` = `medications`.`id`) " +
                "WHERE `active` = 0"
        )
    }
}

/**
 * v3 -> v4: quantify substance tags (kind/unit on tags + substance_logs amounts)
 * and add Health Connect metric storage (health_metrics).
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `tags` ADD COLUMN `kind` TEXT NOT NULL DEFAULT 'ACTIVITY'")
        db.execSQL("ALTER TABLE `tags` ADD COLUMN `unit` TEXT NOT NULL DEFAULT ''")
        // Demo datasets seeded before v4 carry a boolean "Alcohol" tag; promote it to a quantified substance.
        db.execSQL("UPDATE `tags` SET `kind` = 'SUBSTANCE', `unit` = 'units' WHERE LOWER(`name`) = 'alcohol'")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `substance_logs` (
                `date` INTEGER NOT NULL,
                `tagId` INTEGER NOT NULL,
                `amount` REAL NOT NULL,
                PRIMARY KEY(`date`, `tagId`),
                FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_substance_logs_tagId` ON `substance_logs` (`tagId`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `health_metrics` (
                `date` INTEGER NOT NULL,
                `sleepMinutes` INTEGER,
                `steps` INTEGER,
                PRIMARY KEY(`date`)
            )
            """.trimIndent(),
        )
    }
}
