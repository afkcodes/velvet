package codes.afk.velvet.core.addons

import codes.afk.velvet.core.addons.protocol.SearchResponseDto
import codes.afk.velvet.core.addons.protocol.toModel
import codes.afk.velvet.core.common.DomainError
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.flatMap
import codes.afk.velvet.core.model.AiostreamsAccount
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.network.HttpFetcher
import java.util.Base64

/**
 * Asks AIOStreams' Search API for the structured details of every release of a title, so the app can show resolution,
 * HDR and audio without guessing from text. The API is optional: any failure is an [Outcome.Failure] and the caller
 * falls back to the streams alone.
 */
public class AiostreamsSearchClient(
    private val fetcher: HttpFetcher,
    private val timeouts: AddonTimeouts = AddonTimeouts(),
) {
    /** The releases AIOStreams finds for [id] (a movie id or an episode id such as `tt0903747:1:1`), in its order. */
    public suspend fun search(account: AiostreamsAccount, type: ContentType, id: String): Outcome<List<SearchResult>> =
        withDeadline(timeouts.search) {
            fetcher
                .getJson(
                    searchUrl(account, type, id),
                    SearchResponseDto.serializer(),
                    mapOf(AUTHORIZATION to basic(account)),
                    label = "aio.search",
                )
                .flatMap { response ->
                    val data = response.data
                    if (response.success && data != null) {
                        Outcome.Success(data.results.map { it.toModel() })
                    } else {
                        Outcome.Failure(DomainError.Parse("The Search API reported an error"))
                    }
                }
        }

    private fun searchUrl(account: AiostreamsAccount, type: ContentType, id: String): String =
        "${account.serverUrl.trimEnd('/')}/api/v1/search?type=${percentEncode(type.value)}&id=${percentEncode(id)}"

    private fun basic(account: AiostreamsAccount): String {
        val credentials = "${account.uuid}:${account.password}".toByteArray(Charsets.UTF_8)
        return "Basic " + Base64.getEncoder().encodeToString(credentials)
    }

    private companion object {
        const val AUTHORIZATION = "Authorization"
    }
}
