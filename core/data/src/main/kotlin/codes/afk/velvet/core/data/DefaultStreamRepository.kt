package codes.afk.velvet.core.data

import codes.afk.velvet.core.addons.AddonClient
import codes.afk.velvet.core.addons.AddonResponses
import codes.afk.velvet.core.addons.AiostreamsSearchClient
import codes.afk.velvet.core.addons.StreamReader
import codes.afk.velvet.core.common.DefaultDispatcher
import codes.afk.velvet.core.common.Outcome
import codes.afk.velvet.core.common.map
import codes.afk.velvet.core.datastore.AiostreamsAccountStore
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.SearchResult
import codes.afk.velvet.core.model.Stream
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class DefaultStreamRepository
@Inject
constructor(
    private val addons: AddonRepository,
    private val accounts: AiostreamsAccountStore,
    private val client: AddonClient,
    private val search: AiostreamsSearchClient,
    private val countryFilter: CountryFilter,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : StreamRepository {
    override fun streams(type: ContentType, videoId: String): Flow<StreamResults> = channelFlow {
        val installed = addons.addons.first()
        val account = (storage { accounts.account.first() } as? Outcome.Success)?.value
        // Streams and details arrive separately; a snapshot goes out whenever either changes, once streams are known.
        var sources: AddonResponses<List<Stream>>? = null
        var details: SearchDetails = if (account == null) SearchDetails.NotConfigured else SearchDetails.Loading
        val lock = Mutex()
        // One for every snapshot of this request: each stream is read once however often the snapshots are ranked.
        val reader = StreamReader()

        suspend fun publish(update: () -> Unit) = lock.withLock {
            update()
            sources?.let { send(StreamResults(it, details, reader)) }
        }

        // Each answer is read on every core before its snapshot goes out (see StreamReader.readAhead), so ranking a
        // snapshot reads nothing; the Search API's details have AIOStreams' streams read again the same way.
        launch {
            client.streamsFromAddons(installed, type, videoId).collect { snapshot ->
                val here = snapshot.availableHere()
                reader.readAhead(here.answered, lock.withLock { details }.described, defaultDispatcher)
                publish { sources = here }
            }
        }
        if (account != null) {
            launch {
                val answer = search.search(account, type, videoId).toDetails()
                lock.withLock { sources }?.let { reader.readAhead(it.answered, answer.described, defaultDispatcher) }
                publish { details = answer }
            }
        }
    }

    private fun AddonResponses<List<Stream>>.availableHere(): AddonResponses<List<Stream>> =
        copy(
            answered =
                answered.map { response ->
                    response.copy(
                        outcome =
                            response.outcome.map { streams ->
                                streams.filter { countryFilter.allows(it.hints.countryWhitelist) }
                            }
                    )
                }
        )
}

private fun Outcome<List<SearchResult>>.toDetails(): SearchDetails =
    when (this) {
        is Outcome.Success -> SearchDetails.Loaded(value)
        is Outcome.Failure -> SearchDetails.Failed(error)
    }
