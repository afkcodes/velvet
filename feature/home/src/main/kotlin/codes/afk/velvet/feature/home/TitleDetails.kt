package codes.afk.velvet.feature.home

import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.designsystem.theme.TitleTint
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaDetail
import codes.afk.velvet.core.ui.ArtworkAnalysis
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** What Home needs to know about one title beyond its card: its detail, and whether its logo needs a silhouette. */
internal data class TitleInfo(val detail: MetaDetail, val logoIsDark: Boolean)

/**
 * Looks titles up for the hero and the continue-watching cards: the add-on's detail (backdrop, logo, plot, episodes)
 * and what the artwork says (the title's tint, a dark logo). Answers are kept for the life of the screen's ViewModel,
 * so moving focus back to a title never asks again; the repository's own cache keeps them across launches.
 */
internal class TitleDetails
@Inject
constructor(private val meta: MetaRepository, private val analysis: ArtworkAnalysis) {
    private val known = mutableMapOf<String, TitleInfo>()

    /** The detail of title [id], or null when no add-on can say (nothing cached and nobody answered). */
    suspend fun info(type: ContentType, id: String): TitleInfo? {
        val key = "${type.value}:$id"
        return known[key] ?: load(type, id)?.also { known[key] = it }
    }

    private suspend fun load(type: ContentType, id: String): TitleInfo? {
        val detail = (meta.meta(type, id).first() as? Outcome.Success)?.value ?: return null
        return TitleInfo(detail, logoIsDark = detail.logo?.let { analysis.isDarkLogo(it) } ?: false)
    }

    /** The accent of [artwork], sampled off the main thread and remembered per picture. */
    suspend fun tintOf(artwork: String?): TitleTint = artwork?.let { analysis.tintOf(it) } ?: TitleTint.Default
}
