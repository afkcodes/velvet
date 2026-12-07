package codes.afk.velvet.core.ui

import codes.afk.velvet.core.model.CardAction
import codes.afk.velvet.core.model.CardMenu
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.VideoUnderWay
import codes.afk.velvet.core.model.WatchedTitle
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val IMG = "https://img.example.net"

/** The menus the card-menu tests open: the mock's Severance, under way from Continue Watching, and a film not begun. */
internal object CardMenuSamples {
    private val severance = WatchedTitle("tt11280740", ContentType.Series, "Severance", "$IMG/severance.jpg")
    private val harbour = WatchedTitle("tt1", ContentType.Movie, "Harbour Lights", "$IMG/tt1.jpg")

    /** `m-sheet.html`: S2 · E3 "Who Is Alive?" with 31 minutes left, in My List, opened from its still. */
    val episodeUnderWay: CardMenu =
        CardMenu(
            severance,
            listOf(
                CardAction.Resume(ContentType.Series, "tt11280740:2:3"),
                CardAction.GoToTitle(ContentType.Series, "tt11280740"),
                CardAction.PlayNext(ContentType.Series, "tt11280740:2:4"),
                CardAction.MarkWatched(severance, "tt11280740:2:3", 49.minutes),
                CardAction.RemoveFromList(ContentType.Series, "tt11280740"),
                CardAction.RemoveFromContinue("tt11280740:2:3"),
            ),
            underWay = VideoUnderWay("tt11280740:2:3", "Who Is Alive?", 18.minutes, 49.minutes),
            still = "$IMG/severance-2-3.jpg",
        )

    /** A film's poster, never played and not in My List. */
    val filmNotBegun: CardMenu =
        CardMenu(
            harbour,
            listOf(
                CardAction.Play(ContentType.Movie, "tt1"),
                CardAction.GoToTitle(ContentType.Movie, "tt1"),
                CardAction.MarkWatched(harbour, "tt1", Duration.ZERO),
                CardAction.AddToList(harbour),
            ),
        )
}
