package codes.afk.velvet.feature.detail

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.CastRepository
import codes.afk.velvet.core.data.CatalogRepository
import codes.afk.velvet.core.data.GenreTitles
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.data.TitleArtRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.ui.ArtworkAnalysis
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.onStart

/** Where loading a title stands. */
internal sealed interface TitleLoad {
    data object Loading : TitleLoad

    data object Failed : TitleLoad

    /** [logoIsDark] is null while the logo is still being looked at. */
    data class Loaded(val detail: MetaDetail, val logoIsDark: Boolean?) : TitleLoad
}

/**
 * What is known about the page's title: what the add-ons say of it (cached first, then refreshed), whether its logo
 * needs a light silhouette, who is in it, and other titles of its genre.
 */
internal class TitleLoader
@Inject
constructor(
    private val meta: MetaRepository,
    private val analysis: ArtworkAnalysis,
    private val catalogs: CatalogRepository,
    private val art: TitleArtRepository,
    private val casts: CastRepository,
) {
    /** What each logo was found to be, so a refreshed meta never draws its logo as unknown again. */
    private val darkLogos = ConcurrentHashMap<String, Boolean>()

    /**
     * Title [id]: loading until an add-on (or the cache) answers, then each meta as it comes; failed when none can be
     * shown. The page never waits for the logo's picture: it is looked at after the meta is shown.
     */
    @OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a refreshed meta replaces the one before
    fun title(type: ContentType, id: String): Flow<TitleLoad> =
        meta
            .meta(type, id)
            .flatMapLatest { outcome ->
                when (outcome) {
                    is Outcome.Success -> withLogo(outcome.value)
                    is Outcome.Failure -> flowOf(TitleLoad.Failed)
                }
            }
            .onStart { emit(TitleLoad.Loading) }

    private fun withLogo(detail: MetaDetail): Flow<TitleLoad> {
        val logo = detail.logo
        val known = if (logo == null) false else darkLogos[logo]
        return if (logo == null || known != null) {
            flowOf(TitleLoad.Loaded(detail, known))
        } else {
            flow {
                emit(TitleLoad.Loaded(detail, logoIsDark = null))
                emit(TitleLoad.Loaded(detail, analysis.isDarkLogo(logo).also { darkLogos[logo] = it }))
            }
        }
    }

    /**
     * Who is in title [id]: loading until TMDB answers, then the people; null without a token, when TMDB lists nobody
     * and when it cannot be asked (the page then says who stars in it as the add-on does).
     */
    @OptIn(ExperimentalCoroutinesApi::class) // flatMapLatest: a token given or taken away starts over
    fun cast(type: ContentType, id: String): Flow<CastUi?> =
        casts.available.flatMapLatest { available ->
            if (!available) {
                flowOf(null)
            } else {
                flow {
                    emit(CastUi.Loading)
                    val people = (casts.cast(type, id) as? Outcome.Success)?.value.orEmpty()
                    emit(if (people.isEmpty()) null else CastUi.People(people.toImmutableList()))
                }
            }
        }

    /** Titles of [genre] of [type] from the add-ons' catalogs; null when none offers it or the add-on failed. */
    suspend fun inGenre(type: ContentType, genre: String): GenreTitles? =
        (catalogs.titlesInGenre(type, genre) as? Outcome.Success)?.value?.let { found ->
            found.copy(titles = art.withArt(found.titles).last())
        }
}
