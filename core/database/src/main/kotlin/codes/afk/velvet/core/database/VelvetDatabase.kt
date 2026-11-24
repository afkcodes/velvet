package codes.afk.velvet.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import codes.afk.velvet.core.model.AddonKey

private const val DATABASE_NAME = "velvet.db"

@Database(
    entities = [ManifestRow::class, CatalogPageRow::class, MetaRow::class, WatchlistRow::class, ProgressRow::class],
    version = 2,
    exportSchema = true,
)
internal abstract class VelvetRoomDatabase : RoomDatabase() {
    abstract fun manifests(): ManifestDao

    abstract fun catalogPages(): CatalogPageDao

    abstract fun metas(): MetaDao

    abstract fun watchlist(): WatchlistDao

    abstract fun progress(): ProgressDao

    abstract fun library(): LibraryDao
}

/**
 * Velvet's local database: cached add-on data, the watchlist and watch progress. It holds nothing secret: add-ons are
 * named by [AddonKey], never by URL. Every call is main-safe; Room runs queries off the main thread.
 */
public class VelvetDatabase private constructor(private val room: VelvetRoomDatabase) {
    public val manifests: ManifestStore = ManifestStore(room.manifests())
    public val catalogs: CatalogStore = CatalogStore(room.catalogPages())
    public val metas: MetaStore = MetaStore(room.metas())
    public val watchlist: WatchlistStore = WatchlistStore(room.watchlist())
    public val progress: ProgressStore = ProgressStore(room.progress())
    public val library: LibraryStore = LibraryStore(room.library())

    /** Drops everything cached from [addon] (its manifest, catalog pages and metas) when the user removes it. */
    public suspend fun forgetAddon(addon: AddonKey) {
        manifests.remove(addon)
        catalogs.removeAddon(addon)
        metas.removeAddon(addon)
    }

    /** Closes the database; only tests need this. */
    public fun close() {
        room.close()
    }

    public companion object {
        /** The database on disk. */
        public fun open(context: Context): VelvetDatabase =
            VelvetDatabase(
                Room.databaseBuilder(context, VelvetRoomDatabase::class.java, DATABASE_NAME)
                    .addMigrations(*MIGRATIONS)
                    .build()
            )

        /** A database that lives in memory and is gone when closed, for tests. */
        public fun inMemory(context: Context): VelvetDatabase =
            VelvetDatabase(Room.inMemoryDatabaseBuilder(context, VelvetRoomDatabase::class.java).build())
    }
}
