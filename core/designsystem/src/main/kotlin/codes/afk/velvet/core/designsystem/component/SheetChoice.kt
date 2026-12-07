package codes.afk.velvet.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.VelvetIcon
import codes.afk.velvet.core.designsystem.phone.Swatch
import codes.afk.velvet.core.designsystem.phone.pressable
import codes.afk.velvet.core.designsystem.phone.rowPress
import codes.afk.velvet.core.designsystem.theme.VelvetColors
import codes.afk.velvet.core.designsystem.theme.VelvetShapes
import codes.afk.velvet.core.designsystem.theme.VelvetTheme
import kotlinx.collections.immutable.ImmutableList

/**
 * One choice of a setting on its sheet (the mock's `.pick`): its [label], a [tag] beside it when it has one
 * ("Default"), what it means under it ([meaning]), how many it holds at the row's end ([value]: "8 episodes", "3"), and
 * the tick when it is the one [selected]. A null [onClick] is a line only to be read (a licence): it is not pressed,
 * has no radio role and lowers nothing. A choice of a colour shows it as a [swatch] before its label, as the row that
 * opened the sheet does. A service's own [mark] stands under its notice, where its terms ask for one.
 */
@Immutable
public class SheetChoice(
    public val label: String,
    public val onClick: (() -> Unit)?,
    public val meaning: String? = null,
    public val tag: String? = null,
    public val selected: Boolean = false,
    public val value: String? = null,
    public val swatch: Color? = null,
    public val mark: (@Composable () -> Unit)? = null,
)

/**
 * A setting's name at the head of its sheet, set as a section's, and what it does under it ([line]): the mock's
 * `.sheet2 h3` and `.sub`. At the head of a sheet shown in the place of the one it was opened from, the way [back] to
 * it (the sheet's own, [SheetContent.back]) stands before the name: a 36 dp circle over the rows' glyphs, the name then
 * as far in as the rows' words.
 */
@Composable
public fun SheetTitle(title: String, modifier: Modifier = Modifier, line: String? = null, back: SheetBack? = null) {
    val type = VelvetTheme.typography

    Row(
        modifier
            .fillMaxWidth()
            .padding(start = if (back != null) SheetDims.BackStart else SheetDims.TitleSide, end = SheetDims.TitleSide)
            .padding(top = SheetDims.TitleTop, bottom = SheetDims.TitleFoot),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (back != null) {
            SheetBackButton(back)
            Spacer(Modifier.width(SheetDims.BackTitleGap))
        }
        Column(Modifier.weight(1f)) {
            BasicText(title, style = type.sectionTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            line?.let {
                BasicText(
                    it,
                    Modifier.padding(top = SheetDims.TitleGap),
                    style = type.sheetExplainer.copy(color = SheetInk.quiet),
                )
            }
        }
    }
}

/** The way back: the heading's round button (`VelvetColors.line`) with the left chevron, as the pages' Back has it. */
@Composable
private fun SheetBackButton(back: SheetBack) {
    Box(
        Modifier.pressable(back.onClick, contentDescription = back.label)
            .size(SheetDims.BackSize)
            .background(VelvetColors.line, VelvetShapes.circle)
            .testTag("sheet:back"),
        contentAlignment = Alignment.Center,
    ) {
        VelvetIcon(VelvetGlyph.ChevronLeft, null, Modifier.size(SheetDims.BackGlyph), tint = VelvetColors.chrome)
    }
}

/**
 * A setting's choices on its sheet, straight on its glass as a sheet's actions are (`.pick`), and the sheet's foot
 * under them. Choosing one calls it and lowers the sheet. More than the sheet holds (a catalog's genres, a language)
 * scroll, and open with the [SheetChoice.selected] one in the middle of the view.
 */
@Composable
public fun SheetChoices(choices: ImmutableList<SheetChoice>, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val place = remember { SelectedPlace() }
    LaunchedEffect(place.known) { if (place.known) scroll.scrollTo(place.centred()) }
    Column(
        modifier.fillMaxWidth().onSizeChanged { place.viewport = it.height }.scrollFade(scroll).verticalScroll(scroll)
    ) {
        ChoiceGroup(choices, onSelectedPlace = place::row)
        Spacer(Modifier.height(sheetFoot()))
    }
}

/**
 * A setting's choices as [SheetChoices] draws them, for a body that shows more than one setting (the player's
 * subtitles, then its audio): they neither scroll nor end with the sheet's foot, which the body does once for all it
 * shows. Choosing one calls it and lowers the sheet.
 */
@Composable
public fun SheetChoiceGroup(choices: ImmutableList<SheetChoice>, modifier: Modifier = Modifier) {
    ChoiceGroup(choices, modifier)
}

/**
 * The choices' rows, a hairline between them. Choosing one calls it and lowers the sheet; [onSelectedPlace] is told
 * where the selected one stands among them (its top and height, in pixels) as it is placed.
 */
@Composable
private fun ChoiceGroup(
    choices: ImmutableList<SheetChoice>,
    modifier: Modifier = Modifier,
    onSelectedPlace: ((top: Float, height: Int) -> Unit)? = null,
) {
    val sheet = LocalSheet.current
    Column(modifier.fillMaxWidth()) {
        choices.forEachIndexed { index, choice ->
            ChoiceRow(
                choice,
                ruled = index > 0,
                onClick =
                    choice.onClick?.let { pick ->
                        {
                            pick()
                            sheet?.dismiss()
                        }
                    },
                modifier =
                    if (choice.selected && onSelectedPlace != null) {
                        Modifier.onPlaced { onSelectedPlace(it.positionInParent().y, it.size.height) }
                    } else {
                        Modifier
                    },
            )
        }
    }
}

@Composable
private fun ChoiceRow(choice: SheetChoice, ruled: Boolean, onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = SheetDims.PickMinHeight)
            .then(if (ruled) Modifier.sheetRule(SheetDims.RowSide) else Modifier)
            .then(
                if (onClick == null) Modifier
                else
                    Modifier.rowPress(onClick, role = Role.RadioButton, contentInset = SheetDims.RowSide).semantics {
                        selected = choice.selected
                    }
            )
            .padding(horizontal = SheetDims.RowSide, vertical = SheetDims.PickPaddingVertical)
            .testTag("sheet:choice:${choice.label}"),
        horizontalArrangement = Arrangement.spacedBy(SheetDims.PickGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChoiceWords(choice, Modifier.weight(1f))
        choice.value?.let { BasicText(it, style = type.sheetValue.copy(color = SheetInk.quiet), maxLines = 1) }
        if (choice.selected) {
            VelvetIcon(
                VelvetGlyph.Check,
                null,
                Modifier.size(SheetDims.PickTick),
                active = true,
                tint = VelvetColors.fg,
            )
        } else if (choice.value != null) {
            // The tick's place, so the values stand in one column whichever row is chosen.
            Spacer(Modifier.size(SheetDims.PickTick))
        }
    }
}

/** A choice's name with its tag, what it means, and a service's mark. */
@Composable
private fun ChoiceWords(choice: SheetChoice, modifier: Modifier = Modifier) {
    val type = VelvetTheme.typography
    Column(modifier) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(SheetDims.TagGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val label =
                if (choice.selected) type.sheetAction.copy(fontWeight = FontWeight.SemiBold) else type.sheetAction
            choice.swatch?.let { Swatch(it) }
            // A name is read whole: it wraps onto more lines, and leaves the tag its place beside it.
            BasicText(choice.label, Modifier.weight(1f, fill = false), style = label)
            choice.tag?.let { ChoiceTag(it) }
        }
        choice.meaning?.let {
            BasicText(
                it,
                Modifier.padding(top = SheetDims.PickMeaningGap),
                style = type.rowDetail.copy(color = SheetInk.quiet),
            )
        }
        choice.mark?.let { Box(Modifier.padding(top = SheetDims.PickMarkGap)) { it() } }
    }
}

/** Where the ticked choice stands in the scrolled list, once it and the sheet's view are measured. */
private class SelectedPlace {
    var viewport by mutableIntStateOf(0)
    private var top by mutableIntStateOf(-1)
    private var height = 0

    /** Whether both are measured, so the list can be put where the choice shows. */
    val known: Boolean
        get() = top >= 0 && viewport > 0

    fun row(top: Float, height: Int) {
        if (this.top < 0) {
            this.height = height
            this.top = top.toInt()
        }
    }

    /** The scroll that puts the choice in the middle of the view (the start of the list when it is near it). */
    fun centred(): Int = (top + height / 2 - viewport / 2).coerceAtLeast(0)
}

/** `.pick b em`: a word beside a choice's name ("Default"), on a capsule of the chrome as tall as its 18 dp line. */
@Composable
private fun ChoiceTag(text: String) {
    BasicText(
        text,
        Modifier.background(SheetDims.TagFill, RoundedCornerShape(SheetDims.TagHeight / 2))
            .padding(horizontal = SheetDims.TagPadding),
        style = VelvetTheme.typography.sheetTag,
        maxLines = 1,
    )
}
