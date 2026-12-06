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
import codes.afk.velvet.core.model.MetaPreview
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.ResourceSupport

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

/** A title's detail as its add-on wrote it (cut to what Velvet reads): the text a meta row keeps. */
fun metaText(id: String = "tt0903747") =
    """{"id":"$id","type":"series","name":"Breaking Bad","logo":null,"genres":["Crime","Drama"],""" +
        """"videos":[{"id":"$id:1:1","name":"Pilot","season":1,"episode":1,"overview":"The \"first\" one"}]}"""
