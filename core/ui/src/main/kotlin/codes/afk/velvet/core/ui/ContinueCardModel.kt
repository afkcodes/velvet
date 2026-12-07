package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.CardSubject
import codes.afk.velvet.core.model.ContentType
import codes.afk.velvet.core.model.WatchedTitle

/**
 * What a continue-watching card shows. [videoId] is the movie or episode to resume (and the card's key in a list);
 * [titleId] and [type] are the title it belongs to. [label] is "S2 · E5 · 31 min left" (see [continueLabel]),
 * [timeLeft] is its last part alone ("31 min left", null when unknown), [fraction] how far in (0 to 1). [artwork] is a
 * wide picture, when the add-on has one.
 */
@Immutable
public data class ContinueCardModel(
    val videoId: String,
    val titleId: String,
    val type: ContentType,
    val name: String,
    val label: String,
    val timeLeft: String?,
    val fraction: Float,
    val artwork: String?,
)

/**
 * The card as the subject of its long-press menu, the same on Home and in the Library: in Continue Watching, with the
 * still it shows for the menu's head. The poster is the one the progress remembers, which the menu looks up.
 */
public fun ContinueCardModel.toSubject(): CardSubject =
    CardSubject(WatchedTitle(titleId, type, name, poster = null), inContinue = true, still = artwork)
