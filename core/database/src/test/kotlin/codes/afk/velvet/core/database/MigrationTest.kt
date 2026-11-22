package codes.afk.velvet.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val DATABASE = "migration-test.db"

/** The migrations are checked against the exact schema that each version exported (`schemas/`). */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), VelvetRoomDatabase::class.java)

    @Test
    fun `version 2 adds the watchlist, drops the unused library and keeps the rest`() {
        helper.createDatabase(DATABASE, 1).use { db ->
            db.execSQL("INSERT INTO library (type, id, json, savedAt) VALUES ('movie', 'tt1', '{}', 5)")
            db.execSQL(
                "INSERT INTO watch_progress " +
                    "(videoId, titleId, type, title, poster, positionMs, durationMs, updatedAt) VALUES ('tt2', 'tt2', 'movie', 'Two', NULL, 10, 100, 7)"
            )
            db.execSQL("INSERT INTO manifests (addonKey, json, fetchedAt) VALUES ('k', '{}', 1)")
        }

        helper.runMigrationsAndValidate(DATABASE, 2, true, MIGRATION_1_2).use { db ->
            assertEquals(0, db.count("watchlist"))
            db.query("SELECT videoId FROM watch_progress").use {
                assertTrue(it.moveToFirst())
                assertEquals("tt2", it.getString(0))
            }
            assertEquals(1, db.count("manifests"))
            assertEquals(0, db.count("sqlite_master WHERE name = 'library'"))
        }
    }

    @Test
    fun `the watchlist table accepts what the store writes after migrating`() {
        helper.createDatabase(DATABASE, 1).close()

        helper.runMigrationsAndValidate(DATABASE, 2, true, MIGRATION_1_2).use { db ->
            db.execSQL(
                "INSERT INTO watchlist (type, id, name, poster, addedAt) VALUES ('movie', 'tt1', 'One', NULL, 3)"
            )
            db.query("SELECT name FROM watchlist").use {
                assertTrue(it.moveToFirst())
                assertEquals("One", it.getString(0))
            }
        }
    }

    @Test
    fun `every version has a migration to the next`() {
        // Room fails the build on a schema change without a version bump; this guards the list that the app opens with.
        assertEquals(listOf(1 to 2), MIGRATIONS.map { it.startVersion to it.endVersion })
    }
}

private fun SupportSQLiteDatabase.count(from: String): Int =
    query("SELECT COUNT(*) FROM $from").use {
        it.moveToFirst()
        it.getInt(0)
    }
