package io.github.payne10.mypolar.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MockDataTest {

    private lateinit var db: MoodDatabase

    @Before fun setup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, MoodDatabase::class.java).allowMainThreadQueries().build()
    }

    @After fun teardown() = db.close()

    @Test fun seedsSixMonths() = runBlocking {
        MockData.seed(db)
        val entries = db.moodDao().allEntries()
        assertEquals(180, entries.size)

        // chronological + complete
        assertEquals(entries.size, entries.map { it.date }.distinct().size)
        assertTrue(entries.all { it.mood in -3..3 })
        assertTrue(entries.all { it.energy in 1..5 })
        assertTrue(entries.all { it.sleepHours in 0f..12f })

        assertEquals(1, db.medicationDao().allMedications().size)
        assertEquals(180, db.medicationDao().allLogs().size)
        assertEquals(4, db.tagDao().allTags().size)
        assertEquals(3, db.warningSignDao().allWarnings().size)
        assertTrue(db.tagDao().allEntryTags().isNotEmpty())
        assertTrue(db.warningSignDao().allEntryWarnings().isNotEmpty())

        // some variation exists (not a flat line)
        assertTrue(entries.map { it.mood }.distinct().size > 3)
        assertTrue(entries.map { it.sleepHours }.distinct().size > 3)
    }
}
