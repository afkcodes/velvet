package codes.afk.velvet.core.database

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): VelvetDatabase = VelvetDatabase.open(context)

    @Provides fun manifests(database: VelvetDatabase): ManifestStore = database.manifests

    @Provides fun catalogs(database: VelvetDatabase): CatalogStore = database.catalogs

    @Provides fun metas(database: VelvetDatabase): MetaStore = database.metas

    @Provides fun watchlist(database: VelvetDatabase): WatchlistStore = database.watchlist

    @Provides fun progress(database: VelvetDatabase): ProgressStore = database.progress
}
