package codes.afk.velvet.core.designsystem.phone

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType

/**
 * The keyboard for an add-on's link, on the phone's and the TV's fields: the URL layout, no auto-capitalisation or
 * correction, and a Go key that submits.
 */
public val LinkKeyboard: KeyboardOptions =
    KeyboardOptions(
        capitalization = KeyboardCapitalization.None,
        autoCorrectEnabled = false,
        keyboardType = KeyboardType.Uri,
        imeAction = ImeAction.Go,
    )
