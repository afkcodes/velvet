package codes.afk.velvet.core.database

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import codes.afk.velvet.core.model.AddonBehaviorHints
import codes.afk.velvet.core.model.AddonKey
import codes.afk.velvet.core.model.AddonManifest
import codes.afk.velvet.core.model.AddonUrl
import codes.afk.velvet.core.model.CatalogDefinition
import codes.afk.velvet.core.model.CatalogExtra
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport
import codes.afk.velvet.core.model.Video
import java.time.Instant

fun context(): Context = ApplicationProvider.getApplicationContext()

/** A Room database in memory, for the tests that need the raw tables as well as the public stores. */
internal fun inMemoryRoom(): VelvetRoomDatabase =
    Room.inMemoryDatabaseBuilder(context(), VelvetRoomDatabase::class.java).allowMainThreadQueries().build()

fun keyOf(name: String): AddonKey =
    AddonKey.of(checkNotNull(AddonUrl.parse("https://$name.example.net/fake-config/manifest.json")))

fun preview(id: String, name: String = "Title $id") =
    MetaPreview(id, ContentType.Movie, name, "https://img.example.net/$id.jpg", "2024", 7.5, listOf("Drama", "Sci-Fi"))

fun manifest(name: String = "Cinemeta") =
    AddonManifest(
        id = "org.example.$name",
        name = name,
        version = "3.1.0",
        description = "A test add-on",
        logo = "https://img.example.net/logo.png",
        types = listOf(ContentType.Movie, ContentType.Series),
        resources =
            listOf(
                ResourceSupport(ResourceKind.Catalog, listOf(ContentType.Movie), emptyList()),
                ResourceSupport(ResourceKind.Stream, listOf(ContentType.Movie, ContentType.Series), listOf("tt")),
            ),
        catalogs =
            listOf(
                CatalogDefinition(
                    ContentType.Movie,
                    "top",
                    "Popular",
                    listOf(CatalogExtra("skip", false, emptyList()), CatalogExtra("genre", false, listOf("Drama"))),
                )
            ),
        behaviorHints = AddonBehaviorHints(configurable = true, configurationRequired = false),
    )

fun detail(id: String = "tt0903747") =
    MetaDetail(
        id = id,
        type = ContentType.Series,
        name = "Breaking Bad",
        poster = "https://img.example.net/p.jpg",
        background = "https://img.example.net/b.jpg",
        logo = null,
        description = "A chemistry teacher...",
        releaseInfo = "2008-2013",
        runtime = "49 min",
        released = Instant.parse("2008-01-20T00:00:00Z"),
        imdbRating = 9.5,
        genres = listOf("Crime", "Drama"),
        cast = listOf("Bryan Cranston"),
        directors = listOf("Vince Gilligan"),
        videos =
            listOf(Video("$id:1:1", "Pilot", 1, 1, Instant.parse("2008-01-20T00:00:00Z"), null, "The first episode")),
        writers = listOf("Vince Gilligan", "Peter Gould"),
        trailerYoutubeId = "VFkjBy2b50Q",
    )
