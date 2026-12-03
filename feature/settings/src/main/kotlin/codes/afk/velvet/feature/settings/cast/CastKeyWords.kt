package codes.afk.velvet.feature.settings.cast

import androidx.annotation.StringRes
import codes.afk.velvet.core.data.TmdbKeyAnswer
import codes.afk.velvet.feature.settings.R

/** The one sentence that says why a token was not taken, and what to do; null for one that was. */
@get:StringRes
internal val TmdbKeyAnswer.sentence: Int?
    get() =
        when (this) {
            TmdbKeyAnswer.Saved -> null
            TmdbKeyAnswer.NotAToken -> R.string.cast_key_not_a_token
            TmdbKeyAnswer.ShortKey -> R.string.cast_key_short
            TmdbKeyAnswer.Refused -> R.string.cast_key_refused
            TmdbKeyAnswer.Unreachable -> R.string.cast_key_unreachable
            TmdbKeyAnswer.NotStored -> R.string.cast_key_not_stored
        }

/** What the sheet or dialog says under its name: what the token is for and where it is, or that there is one. */
@get:StringRes
internal val CastKeyUi.explainer: Int
    get() = if (hasKey) R.string.cast_key_on else R.string.cast_key_what_for
