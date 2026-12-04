package io.github.payne10.mypolar.data

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val dbName = "migration-test"

    @Before
    fun setUp() {
        context.deleteDatabase(dbName)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(dbName)
    }

    private fun openHelper(version: Int, onCreate: (SupportSQLiteDatabase) -> Unit): SupportSQLiteDatabase {
        val config = androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(version) {
                override fun onCreate(db: SupportSQLiteDatabase) = onCreate(db)
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
            })
            .build()
        return FrameworkSQLiteOpenHelperFactory().create(config).writableDatabase
    }

    private fun createV1() {
        openHelper(1) { db ->
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `mood_entries` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `date` INTEGER NOT NULL,
                    `mood` INTEGER NOT NULL,
                    `energy` INTEGER NOT NULL,
                    `anxiety` INTEGER NOT NULL,
                    `irritability` INTEGER NOT NULL,
                    `sleepHours` REAL NOT NULL,
                    `note` TEXT NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_mood_entries_date` ON `mood_entries` (`date`)")
        }.close()
    }

    @Test
    fun migrate1To2_createsNewTablesAndPreservesMoodEntries() {
        createV1()
        val db = openHelper(1) {}.apply {
            execSQL("INSERT INTO mood_entries (date,mood,energy,anxiety,irritability,sleepHours,note) VALUES (20000,1,3,1,1,7.5,'ok')")
        }
        MIGRATION_1_2.migrate(db)
        MIGRATION_2_3.migrate(db)

        db.query("SELECT COUNT(*) FROM mood_entries").use { c ->
            c.moveToFirst()
            assertEquals(1, c.getInt(0))
        }
        for (table in listOf("medications", "medication_logs", "warning_signs", "entry_warnings", "tags", "entry_tags", "safety_plan", "settings")) {
            db.query("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table)).use { c ->
                assertTrue("missing table $table", c.moveToFirst())
            }
        }
        db.close()
    }

    @Test
    fun migrate2To3_addsMedicationDateColumnsAndBackfills() {
        createV1()
        val db = openHelper(1) {}
        MIGRATION_1_2.migrate(db)
        db.execSQL("INSERT INTO medications (name,dose,schedule,active,reminderEnabled,reminderMinutes) VALUES ('Lithium','100mg','am',1,0,NULL)")
        db.execSQL("INSERT INTO medications (name,dose,schedule,active,reminderEnabled,reminderMinutes) VALUES ('Old','5mg','pm',0,0,NULL)")
        db.execSQL("INSERT INTO medication_logs (medicationId,date,taken) VALUES (1,20000,1)")
        db.execSQL("INSERT INTO medication_logs (medicationId,date,taken) VALUES (1,20005,1)")
        db.execSQL("INSERT INTO medication_logs (medicationId,date,taken) VALUES (2,19990,1)")
        db.execSQL("INSERT INTO medication_logs (medicationId,date,taken) VALUES (2,19995,0)")

        MIGRATION_2_3.migrate(db)

        db.query("SELECT id, startedOn, stoppedOn, active FROM medications ORDER BY id").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1L, c.getLong(0))
            assertEquals(20000L, c.getLong(1))
            assertTrue(c.isNull(2))
            assertEquals(1, c.getInt(3))

            assertTrue(c.moveToNext())
            assertEquals(2L, c.getLong(0))
            assertEquals(19990L, c.getLong(1))
            assertEquals(19995L, c.getLong(2))
            assertEquals(0, c.getInt(3))
        }
        db.close()
    }
}
