package codes.afk.velvet.feature.home

import codes.afk.velvet.core.common.tracedAsync
import codes.afk.velvet.core.data.MetaRepository
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.MetaSummary
import codes.afk.velvet.core.model.WatchProgress
import codes.afk.velvet.core.ui.episodeOf
import javax.inject.Inject

/** What Home needs to know about one title beyond its card: what its detail says. */
internal data class TitleInfo(val summary: MetaSummary)

/**
 * Looks titles up for the heroes and the continue-watching cards, each read without its episodes
 * ([MetaRepository.summary]: a series' episodes are the bulk of its detail, and only its page shows them), with the
 * episode being watched where there is one. No logo is read here: a hero's logo is baked once as it is drawn, with its
 * light lettering when it is dark (`HomeLogo`), and a card shows none. What has been looked up is kept for the life of
 * the screen's ViewModel, so focus or a screen coming back shows it at once and asks nobody; the repository keeps the
 * summaries for the whole app.
 */
internal class TitleDetails @Inject constructor(private val meta: MetaRepository) {
    private val heroes = mutableMapOf<String, TitleInfo>()
    private val cards = mutableMapOf<String, MetaSummary>()

    /** What a hero about [target] needs if it has been looked up already, without asking anyone. */
    fun known(target: HeroTarget): TitleInfo? = heroes[key(target.type, target.id, videoOf(target))]

    /** What the card of [progress] shows of its title if it has been looked up already, without asking anyone. */
    fun knownCard(progress: WatchProgress): MetaSummary? = cards[cardKey(progress)]

    /**
     * What the card of [progress] shows of its title and its episode; null when no add-on can say. A look-up is traced
     * as `home.continue.card`.
     */
    suspend fun card(progress: WatchProgress): MetaSummary? {
        val key = cardKey(progress)
        return cards[key]
            ?: tracedAsync("home.continue.card") {
                    meta.summary(progress.title.type, progress.title.id, episodeId(progress.videoId))
                }
                ?.also { cards[key] = it }
    }

    /**
     * What a hero about [target] needs: its title's summary; null when no add-on can say. A look-up is traced as
     * `home.hero.info`.
     */
    suspend fun info(target: HeroTarget): TitleInfo? {
        val video = videoOf(target)
        val key = key(target.type, target.id, video)
        return heroes[key]
            ?: tracedAsync("home.hero.info") { meta.summary(target.type, target.id, video)?.let(::TitleInfo) }
                ?.also { heroes[key] = it }
    }

    /** The episode a resumed hero tells about (its plot is the hero's); none for a title from a catalog. */
    private fun videoOf(target: HeroTarget): String? = (target as? HeroTarget.Resume)?.card?.videoId?.let(::episodeId)

    private fun cardKey(progress: WatchProgress): String =
        key(progress.title.type, progress.title.id, episodeId(progress.videoId))

    private fun key(type: ContentType, id: String, videoId: String?) = "${type.value}:$id/${videoId.orEmpty()}"
}

/** [videoId] when it names an episode, which has a still and a plot of its own; null for a movie. */
private fun episodeId(videoId: String): String? = videoId.takeIf { episodeOf(it) != null }
