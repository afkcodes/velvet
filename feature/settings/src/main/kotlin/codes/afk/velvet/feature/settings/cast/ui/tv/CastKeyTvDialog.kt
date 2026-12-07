package codes.afk.velvet.feature.settings.cast.ui.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.TvPillButton
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.core.designsystem.tv.TvLinkField
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.cast.CastKeyActions
import codes.afk.velvet.feature.settings.cast.CastKeyUi
import codes.afk.velvet.feature.settings.cast.explainer
import codes.afk.velvet.feature.settings.cast.sentence
import codes.afk.velvet.feature.settings.ui.surfaceCard

// Hanji's surface 520 wide, 24 dp in, its parts 12 apart.
private val DialogWidth = 520.dp
private val DialogPadding = 24.dp
private val DialogGap = 12.dp

/**
 * "Cast and crew" on TV: what the token is for, its field (as an add-on's link is entered) and Save, or, once there is
 * one, the way to remove it. Focus starts on the field or on Remove; Back closes it, and it closes by itself once the
 * token is stored or removed. The token stands in the field alone.
 */
@Composable
internal fun CastKeyTvDialog(state: CastKeyUi, actions: CastKeyActions, onDismiss: () -> Unit) {
    val close = {
        actions.onCastKeyProblemShown()
        onDismiss()
    }
    val had = remember { state.hasKey }
    LaunchedEffect(state.hasKey) {
        if (state.hasKey != had) close()
    }
    val token = remember { TextFieldState() }
    val colors = VelvetTheme.colors
    val type = VelvetTheme.type
    Dialog(onDismissRequest = close) {
        val start = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            // The dialog's own content is laid out a frame after it opens: one frame later there is something to focus.
            withFrameNanos {}
            start.requestFocus()
        }
        Column(
            Modifier.width(DialogWidth).surfaceCard(colors).padding(DialogPadding).testTag("cast-key:dialog"),
            verticalArrangement = Arrangement.spacedBy(DialogGap),
        ) {
            BasicText(stringResource(R.string.cast_key_title), style = type.title, color = { colors.fg })
            BasicText(stringResource(state.explainer), style = type.story, color = { colors.fgDim })
            state.problem?.sentence?.let {
                BasicText(
                    stringResource(it),
                    Modifier.testTag("cast-key:problem"),
                    style = type.story,
                    color = { colors.warningText },
                )
            }
            if (had) {
                TvPillButton(
                    stringResource(R.string.cast_key_remove),
                    actions::onForgetCastKey,
                    Modifier.focusRequester(start).testTag("cast-key:remove"),
                )
            } else {
                val save = { actions.onSaveCastKey(token.text.toString()) }
                TvLinkField(
                    token,
                    stringResource(R.string.cast_key_placeholder),
                    save,
                    Modifier.focusRequester(start).testTag("cast-key:token"),
                )
                TvPillButton(
                    stringResource(if (state.checking) R.string.cast_key_checking else R.string.cast_key_save),
                    save,
                    Modifier.testTag("cast-key:save"),
                    kind = ButtonKind.Primary,
                )
            }
        }
    }
}
