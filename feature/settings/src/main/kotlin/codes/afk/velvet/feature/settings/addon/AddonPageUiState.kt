package codes.afk.velvet.feature.settings.addon

import androidx.compose.runtime.Immutable
import java.time.Instant
import kotlin.time.Duration
import kotlinx.collections.immutable.ImmutableList

/** What an add-on provides, as the page's chips say it. */
internal enum class AddonOffer {
    Streams,
    Catalogs,
    Details,
    Subtitles,
    Search,
}

/** Whether the add-on is answering, in the words of the page's status line. */
internal enum class AddonConnection {
    /** The last call was answered. */
    Connected,

    /** The last call was not answered: it failed or took too long. */
    NotAnswering,

    /** It was never asked yet. */
    NotChecked,

    /** The user switched it off. */
    Off,
}

/**
 * One add-on's page. The link is a secret: [maskedLink] is the only form of it here (scheme, first label of the host,
 * bullets, `/manifest.json`), and nothing else of it is kept in the state. [lastAnswerAt] and [lastAnswerTook] are
 * about the latest call that was answered; [answeredPercent] and [usualAnswer] cover the last seven days (null when
 * there was no call). [isChecking] is true while "Check it now" is waiting for the add-on.
 */
@Immutable
internal data class AddonPage(
    val name: String,
    val description: String?,
    val logo: String?,
    val offers: ImmutableList<AddonOffer>,
    val connection: AddonConnection,
    val lastAnswerAt: Instant?,
    val lastAnswerTook: Duration?,
    val isEnabled: Boolean,
    val maskedLink: String,
    val answeredPercent: Int?,
    val usualAnswer: Duration?,
    val isChecking: Boolean,
    val isAiostreams: Boolean,
)

@Immutable
internal sealed interface AddonPageContent {
    data object Loading : AddonPageContent

    /** The add-on is no longer installed (it was removed here, or elsewhere): the screen goes back. */
    data object Gone : AddonPageContent

    data class Loaded(val page: AddonPage) : AddonPageContent
}

/** Something that did not work and that the screen should say. */
internal enum class AddonPageProblem {
    /** The choice could not be saved on the device. */
    CouldNotSave
}

@Immutable
internal data class AddonPageUiState(
    val content: AddonPageContent = AddonPageContent.Loading,
    val problem: AddonPageProblem? = null,
)
