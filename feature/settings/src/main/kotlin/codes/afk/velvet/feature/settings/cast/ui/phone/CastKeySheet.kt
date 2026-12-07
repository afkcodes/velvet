package codes.afk.velvet.feature.settings.cast.ui.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.component.LocalSheet
import codes.afk.velvet.core.designsystem.component.SheetAction
import codes.afk.velvet.core.designsystem.component.SheetActionGroup
import codes.afk.velvet.core.designsystem.component.SheetContent
import codes.afk.velvet.core.designsystem.component.SheetState
import codes.afk.velvet.core.designsystem.component.SheetTitle
import codes.afk.velvet.core.designsystem.component.sheetFoot
import codes.afk.velvet.core.designsystem.hanji.ButtonKind
import codes.afk.velvet.core.designsystem.hanji.ButtonSize
import codes.afk.velvet.core.designsystem.hanji.PillButton
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.PassphraseField
import codes.afk.velvet.core.designsystem.phone.PassphraseReveal
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import codes.afk.velvet.feature.settings.R
import codes.afk.velvet.feature.settings.cast.CastKeyActions
import codes.afk.velvet.feature.settings.cast.CastKeyUi
import codes.afk.velvet.feature.settings.cast.explainer
import codes.afk.velvet.feature.settings.cast.sentence
import kotlinx.collections.immutable.persistentListOf

/** What the sheet is about, so a test can tell whether it is up. */
internal const val CAST_KEY_SHEET = "cast-key"

// The backup's sheets: the field 12 dp under the words and 20 in, the hint 10 under it, the action 22 under that.
private val FieldTop = 12.dp
private val Side = 20.dp
private val HintTop = 10.dp
private val HintSide = 24.dp
private val HintGlyph = 14.dp
private val HintGap = 6.dp
private val ActionTop = 22.dp
private val ActionFoot = 6.dp

/**
 * How Settings raises "Cast and crew" as the app's one sheet: what the token is for, its field and Save, or, once there
 * is one, the way to remove it. The token stands in the field alone, hidden unless the viewer shows it: never in a
 * state, and never in saved state. Null where there is no sheet.
 */
@Composable
internal fun rememberShowCastKey(state: () -> CastKeyUi, actions: CastKeyActions): (() -> Unit)? {
    val sheet = LocalSheet.current ?: return null
    val current = rememberUpdatedState(state)
    val token = remember { TextFieldState() }
    return remember(sheet, actions) {
        {
            token.clearText()
            sheet.show(
                SheetContent(
                    head = {
                        SheetTitle(
                            stringResource(R.string.cast_key_title),
                            line = stringResource(current.value().explainer),
                        )
                    },
                    body = { CastKeyBody(token, { current.value() }, actions, sheet) },
                    tag = CAST_KEY_SHEET,
                    onDismissed = {
                        token.clearText()
                        actions.onCastKeyProblemShown()
                    },
                )
            )
        }
    }
}

/** The sheet's body; it goes away once the token is stored or removed. */
@Composable
private fun CastKeyBody(token: TextFieldState, state: () -> CastKeyUi, actions: CastKeyActions, sheet: SheetState) {
    val had = remember { state().hasKey }
    val has = state().hasKey
    LaunchedEffect(has) {
        if (has != had) sheet.dismiss()
    }
    Column(Modifier.fillMaxWidth()) {
        if (had) {
            SheetActionGroup(
                persistentListOf(
                    SheetAction(
                        VelvetGlyph.Delete,
                        stringResource(R.string.cast_key_remove),
                        actions::onForgetCastKey,
                    )
                ),
                Modifier.padding(top = FieldTop),
            )
            Problem(state())
            Spacer(Modifier.height(sheetFoot()))
        } else {
            Entry(token, state(), actions)
        }
    }
}

@Composable
private fun Entry(token: TextFieldState, state: CastKeyUi, actions: CastKeyActions) {
    var revealed by remember { mutableStateOf(false) }
    val save = { actions.onSaveCastKey(token.text.toString()) }
    Column(Modifier.fillMaxWidth()) {
        PassphraseField(
            token,
            stringResource(R.string.cast_key_placeholder),
            Modifier.padding(start = Side, end = Side, top = FieldTop).testTag("cast-key:token"),
            revealed = revealed,
            imeAction = ImeAction.Done,
            onImeAction = save,
        ) {
            PassphraseReveal(revealed, stringResource(R.string.cast_key_show), { revealed = !revealed })
        }
        Problem(state)
        Column(Modifier.fillMaxWidth().padding(start = Side, end = Side, top = ActionTop)) {
            PillButton(
                stringResource(R.string.cast_key_save),
                save,
                Modifier.fillMaxWidth().testTag("cast-key:save"),
                kind = ButtonKind.Primary,
                size = ButtonSize.Large,
                icon = VelvetGlyph.Check,
                busy = state.checking,
            )
            Spacer(Modifier.height(ActionFoot + sheetFoot()))
        }
    }
}

/** Why the last token was not taken, in the ink beside a warning in the warning's ink. */
@Composable
private fun Problem(state: CastKeyUi) {
    val sentence = state.problem?.sentence ?: return
    val colors = VelvetTheme.colors
    Row(
        Modifier.padding(start = HintSide, end = HintSide, top = HintTop).testTag("cast-key:problem"),
        horizontalArrangement = Arrangement.spacedBy(HintGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VelvetIcon(VelvetGlyph.Warning, null, Modifier.size(HintGlyph), tint = colors.warningText)
        BasicText(stringResource(sentence), style = VelvetTheme.type.sub, color = { colors.fg })
    }
}
