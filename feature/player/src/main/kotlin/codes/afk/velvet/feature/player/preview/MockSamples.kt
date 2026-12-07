package codes.afk.velvet.feature.player.preview

import codes.afk.velvet.core.playback.Chapter
import codes.afk.velvet.feature.player.ChaptersUi
import codes.afk.velvet.feature.player.Headline
import codes.afk.velvet.feature.player.PlaybackUi
import codes.afk.velvet.feature.player.PlayerUiState
import codes.afk.velvet.feature.player.ReleaseAboutUi
import codes.afk.velvet.feature.player.chapterRowsOf
import kotlinx.collections.immutable.persistentListOf

private const val SECOND = 1_000L
private const val MINUTE = 60 * SECOND
private const val HOUR = 60 * MINUTE

/** A whole, in the hundredths the mocks write their seek bars' shares in. */
private const val WHOLE = 100

/** Each chapter's share of the length, in hundredths, as the mocks cut their seek bars. */
private val TvCuts = listOf(7, 9, 8, 10, 9, 8, 11, 8, 9, 7, 8, 6)
private val PhoneCuts = listOf(6, 9, 8, 11, 7, 10, 12, 9, 13, 15)

/** Chapters with no names, cut as [shares] (hundredths of [lengthMs]) say. */
private fun unnamed(shares: List<Int>, lengthMs: Long): List<Chapter> =
    shares.runningFold(0) { at, share -> at + share }.dropLast(1).map { Chapter(lengthMs * it / WHOLE) }

/**
 * The approved mocks' own states (`docs/design/hanji/mocks`): the TV's episode of Dune: Prophecy 38:12 in with 26:48
 * left, in its sixth of twelve chapters; the phone's Dune: Part Two at 1:12:40 with 1:34:21 left, in 2160p, Dolby
 * Vision and Atmos. For the screenshots measured against the mocks, over a picture, white and colour bars.
 */
internal object MockSamples {
    private const val TV_POSITION_MS = 38 * MINUTE + 12 * SECOND
    private const val TV_LENGTH_MS = 65 * MINUTE
    private const val TV_CHAPTER = 5

    /** How much of each film is buffered, in hundredths: the TV's into the next chapter, the phone's a little ahead. */
    private const val TV_BUFFERED = 70
    private const val PHONE_BUFFERED = 60

    private const val PHONE_POSITION_MS = HOUR + 12 * MINUTE + 40 * SECOND
    private const val PHONE_LENGTH_MS = 2 * HOUR + 47 * MINUTE + SECOND

    val tv =
        PlayerUiState(
            title = "Dune: Prophecy",
            episode = "S1 · E4 · Twice Born",
            playback = PlaybackUi.Playing,
            durationMs = TV_LENGTH_MS,
            audioLabel = "English 5.1",
            subtitleLabel = "English",
            chapters = ChaptersUi(chapterRowsOf(unnamed(TvCuts, TV_LENGTH_MS)), current = TV_CHAPTER),
            art = "https://img.example.net/dune-prophecy.jpg",
        )

    /** The TV mock's film: 38:12 of 65:00, buffered into the next chapter. */
    fun tvLive(card: TestCard? = null): PreviewLive =
        PreviewLive(TV_POSITION_MS, TV_LENGTH_MS * TV_BUFFERED / WHOLE, TV_LENGTH_MS, lamps = true, card = card)

    val phone =
        PlayerUiState(
            title = "Dune: Part Two",
            headline = Headline("Dune: Part Two", null),
            playback = PlaybackUi.Playing,
            durationMs = PHONE_LENGTH_MS,
            audioWord = "Atmos",
            subtitleWord = "English",
            chapters = ChaptersUi(chapterRowsOf(unnamed(PhoneCuts, PHONE_LENGTH_MS)), current = 5),
            about =
                ReleaseAboutUi(
                    persistentListOf("2160p", "Dolby Vision", "Atmos"),
                    fileName = null,
                    size = null,
                    service = null,
                    addon = null,
                ),
        )

    /** The phone mock's film: 1:12:40 of 2:47:01. Upright, a 16:9 frame in the middle of black. */
    fun phoneLive(card: TestCard? = null, upright: Boolean = false): PreviewLive =
        PreviewLive(
            PHONE_POSITION_MS,
            PHONE_LENGTH_MS * PHONE_BUFFERED / WHOLE,
            PHONE_LENGTH_MS,
            lamps = true,
            bars = WholeFrame.takeIf { upright },
            card = card,
        )
}
