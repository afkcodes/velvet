package codes.afk.velvet.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle

/**
 * The player's words on the phone, number for number from its mock (`player.css`, `player2.css`): sizes, line heights,
 * weights and spacing as the stylesheet writes them, each in the colour the mock gives it. Lines are laid out as CSS
 * does, and `line-height: normal` is Figtree's 1.2. Labels set uppercase are uppercased by the caller.
 */
@Immutable
public class PlayerTypography internal constructor() {
    // ---- The controls.

    /** The title in the top row: 17/21 bold, -0.2 dp. */
    public val title: TextStyle = cut(BOLD, 17f, VelvetColors.fg, spacing = -.2f / 17f, lineHeight = 21f / 17f)

    /** The series and episode under it: 13/17 medium, secondary. */
    public val subtitle: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg2, lineHeight = 17f / 13f)

    /** The time played, over the scrub bar: 13 semibold. */
    public val elapsed: TextStyle = cut(SEMI_BOLD, 13f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** The time left: 13 semibold, secondary. */
    public val remaining: TextStyle = cut(SEMI_BOLD, 13f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** A button of the options bar ("Subtitles"): 13 medium, the chrome's ink. */
    public val option: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** What an option is set to ("English", "1×"): 13 medium, the chrome's quieter ink. */
    public val optionValue: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome2, lineHeight = NORMAL_LINE)

    // ---- Panels and popovers.

    /** A panel's heading ("Subtitles & Audio"): 20 bold, -0.3 dp. */
    public val panelTitle: TextStyle = cut(BOLD, 20f, VelvetColors.fg, spacing = -.3f / 20f, lineHeight = NORMAL_LINE)

    /** A list's or a popover's label ("SUBTITLES", "SPEED"): 10.5 semibold, +0.1 em, tertiary. */
    public val label: TextStyle = cut(SEMI_BOLD, 10.5f, VelvetColors.fg3, spacing = .1f, lineHeight = NORMAL_LINE)

    /** A choice in a panel: 14 medium, secondary. */
    public val choice: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** The current choice in a panel: 14 semibold, primary. */
    public val choiceOn: TextStyle = cut(SEMI_BOLD, 14f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** What a switch in a panel does, under its name ("Evens out loud scenes"): 12/16, tertiary. */
    public val choiceNote: TextStyle = cut(REGULAR, 12f, VelvetColors.fg3, lineHeight = 16f / 12f)

    /** A track's tag ("ATMOS", "SDH"): 9.5/17 bold, +0.03 em, secondary. */
    public val tag: TextStyle = cut(BOLD, 9.5f, VelvetColors.fg2, spacing = .03f, lineHeight = 17f / 9.5f)

    /** A link under a list ("Audio delay"): 13 semibold, secondary. */
    public val link: TextStyle = cut(SEMI_BOLD, 13f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** An episode's title: 14/18 medium. */
    public val episodeTitle: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg, lineHeight = 18f / 14f)

    /** An episode's number before its title: 14/18 medium, tertiary. */
    public val episodeNumber: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg3, lineHeight = 18f / 14f)

    /** An episode's length: 12/16, tertiary. */
    public val episodeMeta: TextStyle = cut(REGULAR, 12f, VelvetColors.fg3, lineHeight = 16f / 12f)

    /** The episode playing's line ("Playing · 31 min left"): 12/16 semibold, primary. */
    public val episodeMetaOn: TextStyle = cut(SEMI_BOLD, 12f, VelvetColors.fg, lineHeight = 16f / 12f)

    /** A speed: 13.5 medium, the chrome's ink. */
    public val speed: TextStyle = cut(MEDIUM, 13.5f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** The speed chosen, on its Bone pill: 13.5 semibold, near-black. */
    public val speedOn: TextStyle = cut(SEMI_BOLD, 13.5f, VelvetColors.onAction, lineHeight = NORMAL_LINE)

    /** A row of a popover ("Sleep timer"): 14 medium, the chrome's ink. */
    public val menuRow: TextStyle = cut(MEDIUM, 14f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** The row chosen: 14 semibold. */
    public val menuRowOn: TextStyle = cut(SEMI_BOLD, 14f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** What a popover's row says on its right ("Off", "+120 ms"): 13 medium, the chrome's quieter ink. */
    public val menuValue: TextStyle = cut(MEDIUM, 13f, VelvetColors.chrome2, lineHeight = NORMAL_LINE)

    /** A group of the stats ("VIDEO", "NETWORK"): the label's smaller sibling, 9.5 semibold, +0.1 em, tertiary. */
    public val statSection: TextStyle = cut(SEMI_BOLD, 9.5f, VelvetColors.fg3, spacing = .1f, lineHeight = NORMAL_LINE)

    /** A line of the stats: its name, 12/16 medium, tertiary. */
    public val statName: TextStyle = cut(MEDIUM, 12f, VelvetColors.fg3, lineHeight = 16f / 12f)

    /** What it says, in DM Mono 11.5/16. */
    public val statValue: TextStyle = cut(REGULAR, 11.5f, VelvetColors.fg, lineHeight = 16f / 11.5f, family = DmMono)

    // ---- The moments.

    /** A moment's heading ("Who Is Alive?", "This release didn't play"): 24/29 bold, -0.4 dp. */
    public val momentTitle: TextStyle = cut(BOLD, 24f, VelvetColors.fg, spacing = -.4f / 24f, lineHeight = 29f / 24f)

    /** What a moment says under it: 14/20 medium, secondary. */
    public val momentBody: TextStyle = cut(MEDIUM, 14f, VelvetColors.fg2, lineHeight = 20f / 14f)

    /** A quiet line under a moment's buttons ("Velvet picks up at 18:12."): 12.5 medium, tertiary. */
    public val momentNote: TextStyle = cut(MEDIUM, 12.5f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** A moment's pill ("Resume from 18:12"): 15 semibold. The colour comes from the pill. */
    public val pill: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** The up-next card's pills: 14 semibold. */
    public val pillSmall: TextStyle = cut(SEMI_BOLD, 14f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A release's file name: DM Mono 11, tertiary. */
    public val fileName: TextStyle = cut(REGULAR, 11f, VelvetColors.fg3, lineHeight = 1.3f, family = DmMono)

    /** A release's size ("14.2"): 14 semibold; its unit is [sizeUnit]. */
    public val size: TextStyle = cut(SEMI_BOLD, 14f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** The unit after a size ("GB"): 11, tertiary. */
    public val sizeUnit: TextStyle = cut(SEMI_BOLD, 11f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** The up-next card's kicker ("UP NEXT · E4"): 10.5 semibold, +0.1 em, secondary. */
    public val upNextKicker: TextStyle =
        cut(SEMI_BOLD, 10.5f, VelvetColors.fg2, spacing = .1f, lineHeight = NORMAL_LINE)

    /** The next episode's title: 15/19 semibold. */
    public val upNextTitle: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.fg, lineHeight = 19f / 15f)

    /** Its length and release ("49 min · same release"): 12.5 medium, tertiary. */
    public val upNextMeta: TextStyle = cut(MEDIUM, 12.5f, VelvetColors.fg3, lineHeight = NORMAL_LINE)

    /** "Credits", beside the credits' bar: 13 medium, secondary. */
    public val credits: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** "Skip intro": 14.5 semibold, the chrome's ink. */
    public val skip: TextStyle = cut(SEMI_BOLD, 14.5f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** "Hold to unlock": 13.5 medium, the chrome's ink. */
    public val hint: TextStyle = cut(MEDIUM, 13.5f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** A level under its bar ("64"): 12 semibold, the chrome's ink. */
    public val level: TextStyle = cut(SEMI_BOLD, 12f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** How far a double tap jumped ("+20 s"): 15 semibold, the chrome's ink. */
    public val jump: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.chrome, lineHeight = NORMAL_LINE)

    /** What is starting ("S2, E3 · Who Is Alive?"): 15/20 semibold. */
    public val starting: TextStyle = cut(SEMI_BOLD, 15f, VelvetColors.fg, lineHeight = 20f / 15f)

    /** Where it comes from ("· RealDebrid"): 13 medium, secondary. */
    public val source: TextStyle = cut(MEDIUM, 13f, VelvetColors.fg2, lineHeight = NORMAL_LINE)

    /** The start's percentage, inside its ring: 12.5 semibold. */
    public val startPercent: TextStyle = cut(SEMI_BOLD, 12.5f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    /** The buffer's percentage, inside its glass: 13 semibold. */
    public val bufferPercent: TextStyle = cut(SEMI_BOLD, 13f, VelvetColors.fg, lineHeight = NORMAL_LINE)

    // ---- Subtitles.

    /**
     * A subtitle (the subtitle style page's `.cue`): semibold on lines of 25 for 19; the size and colour are the
     * viewer's, set by the one renderer of subtitles.
     */
    public val cue: TextStyle = cut(SEMI_BOLD, 19f, VelvetColors.subtitleWhite, lineHeight = 25f / 19f)
}
