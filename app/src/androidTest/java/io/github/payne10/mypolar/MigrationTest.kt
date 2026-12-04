package io.github.payne10.mypolar

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.payne10.mypolar.data.MIGRATION_3_4
import io.github.payne10.mypolar.data.MoodDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MoodDatabase::class.java,
    )

    @Test
    fun migrate3to4AddsColumnsTablesAndPromotesLegacyAlcohol() {
        val db = helper.createDatabase(DB_NAME, 3)
        // v3 tags had no kind/unit; seed a legacy boolean "Alcohol" tag plus a regular one.
        db.execSQL(
            "INSERT INTO `tags` (`id`, `name`, `active`) " +
                "VALUES (1, 'Alcohol', 1), (2, 'Exercise', 1)",
        )
        helper.closeWhenFinished(db)

        // Applies MIGRATION_3_4 and validates the result against the exported v4 schema.
        val migrated = helper.runMigrationsAndValidate(DB_NAME, 4, true, MIGRATION_3_4)
        helper.closeWhenFinished(migrated)

        assertTrue(columnNames(migrated, "tags").containsAll(listOf("kind", "unit")))
        assertEquals(
            "SUBSTANCE",
            scalar(migrated, "SELECT `kind` FROM `tags` WHERE `name` = 'Alcohol'"),
        )
        assertEquals(
            "units",
            scalar(migrated, "SELECT `unit` FROM `tags` WHERE `name` = 'Alcohol'"),
        )
        assertEquals(
            "ACTIVITY",
            scalar(migrated, "SELECT `kind` FROM `tags` WHERE `name` = 'Exercise'"),
        )
        assertEquals(
            "",
            scalar(migrated, "SELECT `unit` FROM `tags` WHERE `name` = 'Exercise'"),
        )
        assertTrue(tableNames(migrated).containsAll(listOf("substance_logs", "health_metrics")))

        InstrumentationRegistry.getInstrumentation().targetContext.deleteDatabase(DB_NAME)
    }

    private fun columnNames(db: SupportSQLiteDatabase, table: String): Set<String> {
        val names = mutableSetOf<String>()
        db.query("PRAGMA table_info(`$table`)").use { c ->
            while (c.moveToNext()) names += c.getString(1)
        }
        return names
    }

    private fun tableNames(db: SupportSQLiteDatabase): Set<String> {
        val names = mutableSetOf<String>()
        db.query("SELECT name FROM sqlite_master WHERE type = 'table'").use { c ->
            while (c.moveToNext()) names += c.getString(0)
        }
        return names
    }

    private fun scalar(db: SupportSQLiteDatabase, sql: String): String {
        db.query(sql).use { c ->
            assertTrue(c.moveToFirst())
            return c.getString(0)
        }
    }

    private companion object {
        const val DB_NAME = "migration-test.db"
    }
}
