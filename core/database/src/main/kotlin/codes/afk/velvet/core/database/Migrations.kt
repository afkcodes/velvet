package codes.afk.velvet.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 1 to 2: the watchlist table replaces `library`. Nothing ever wrote to `library` (no screen saved to it), so
 * there is nothing to carry over; the new table starts empty.
 */
internal val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `watchlist` (`type` TEXT NOT NULL, `id` TEXT NOT NULL, " +
                    "`name` TEXT NOT NULL, `poster` TEXT, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`type`, `id`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_watchlist_addedAt` ON `watchlist` (`addedAt`)")
            db.execSQL("DROP TABLE IF EXISTS `library`")
        }
    }

/** Every migration, oldest first. A version without one here would wipe the user's data, so none may be missing. */
internal val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
