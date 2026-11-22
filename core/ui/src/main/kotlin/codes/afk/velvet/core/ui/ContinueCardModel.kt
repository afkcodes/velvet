package codes.afk.velvet.core.ui

import androidx.compose.runtime.Immutable
import codes.afk.velvet.core.model.ContentType

/**
 * What a continue-watching card shows. [videoId] is the movie or episode to resume (and the card's key in a list);
 * [titleId] and [type] are the title it belongs to. [label] is "S2 · E5 · 31 min left" (see [continueLabel]),
 * [timeLeft] is its last part alone ("31 min left", null when unknown), [fraction] how far in (0 to 1). [artwork] is a
 * wide picture and [logo] the title's logo, when the add-on has them; [logoIsDark] says the logo needs a white
 * silhouette.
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
    val logo: String?,
    val logoIsDark: Boolean,
)
