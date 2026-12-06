package codes.afk.velvet.feature.home

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.ui.ArtworkAnalysis
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** What Home needs to know about one title beyond its card: its detail, and whether its logo needs a silhouette. */
internal data class TitleInfo(val detail: MetaDetail, val logoIsDark: Boolean)

/**
 * Looks titles up for the hero and the continue-watching cards: the add-on's detail (backdrop, logo, plot, episodes),
 * and for a hero what its artwork says (a dark logo). A card shows no logo, so its title's logo is not read: reading
 * one decodes it, and Home has a card for everything being watched. Answers are kept for the life of the screen's
 * ViewModel, so moving focus back to a title never asks again; the repository's own cache keeps them across launches.
 */
internal class TitleDetails
@Inject
constructor(private val meta: MetaRepository, private val analysis: ArtworkAnalysis) {
    private val details = mutableMapOf<String, MetaDetail>()
    private val known = mutableMapOf<String, TitleInfo>()

    /** What a hero needs of title [id] if it has been looked up already, without asking anyone. */
    fun known(type: ContentType, id: String): TitleInfo? = known[key(type, id)]

    /** The add-on's detail of title [id], for a card; null when no add-on can say (nothing cached, nobody answered). */
    suspend fun detail(type: ContentType, id: String): MetaDetail? {
        val key = key(type, id)
        return details[key] ?: load(type, id)?.also { details[key] = it }
    }

    /** What a hero needs of title [id]: its detail and whether its logo is dark; null when no add-on can say. */
    suspend fun info(type: ContentType, id: String): TitleInfo? {
        val key = key(type, id)
        return known[key]
            ?: detail(type, id)
                ?.let { detail ->
                    TitleInfo(detail, logoIsDark = detail.logo?.let { analysis.isDarkLogo(it) } ?: false)
                }
                ?.also { known[key] = it }
    }

    private suspend fun load(type: ContentType, id: String): MetaDetail? =
        (meta.meta(type, id).first() as? Outcome.Success)?.value

    private fun key(type: ContentType, id: String) = "${type.value}:$id"
}
