package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.serving
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.ResourceKind
import codes.afk.velvet.core.model.Subtitle
import javax.inject.Inject
import kotlinx.coroutines.flow.first

internal class DefaultSubtitleRepository
@Inject
constructor(private val addons: AddonRepository, private val client: AddonClient) : SubtitleRepository {
    override suspend fun subtitles(
        type: ContentType,
        videoId: String,
        extras: Map<String, String>,
    ): Outcome<Map<String, List<Subtitle>>> {
        val eligible = addons.addons.first().serving(ResourceKind.Subtitles, type, videoId)
        return merge(eligible.mapParallel { client.subtitles(it, type, videoId, extras) })
    }
}

/** The subtitles of every add-on that answered, merged; a failure only when there were add-ons and all failed. */
private fun merge(answers: List<Outcome<List<Subtitle>>>): Outcome<Map<String, List<Subtitle>>> {
    val failures = answers.filterIsInstance<Outcome.Failure>()
    return if (answers.isNotEmpty() && failures.size == answers.size) {
        failures.first()
    } else {
        val subtitles = answers.filterIsInstance<Outcome.Success<List<Subtitle>>>().flatMap { it.value }
        Outcome.Success(subtitles.byLanguage())
    }
}

/** Groups by language code, lowercase, in order of first appearance; a link offered twice is kept once. */
private fun List<Subtitle>.byLanguage(): Map<String, List<Subtitle>> {
    val unique = distinctBy { it.url }
    return unique.groupBy { it.language.trim().lowercase() }
}
