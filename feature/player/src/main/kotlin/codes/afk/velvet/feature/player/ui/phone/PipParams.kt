package codes.afk.velvet.feature.player.ui.phone

import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.graphics.drawable.Icon
import android.os.Build
import android.util.Rational
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import codes.afk.velvet.core.designsystem.icon.VelvetGlyph
import codes.afk.velvet.core.designsystem.icon.toBitmap
import codes.afk.velvet.feature.player.R
import kotlin.math.roundToInt

/** The buttons of the picture-in-picture window: back 10 seconds, play or pause, forward 10 seconds. */
internal enum class PipControl {
    SeekBack,
    PlayPause,
    SeekForward,
}

/**
 * What the picture-in-picture window is: the picture's [aspect] (null until known: the platform's own shape), whether
 * the film is [playing] (the middle button, and whether going home takes the film into the window by itself), and the
 * part of the screen the picture fills now ([source], for the animation into the window; null before it is laid out).
 */
internal data class PipSpec(val aspect: Rational?, val playing: Boolean, val source: Rect? = null)

// The platform takes a window between 1:2.39 and 2.39:1; a wider film is shown at 2.39:1, cropped a little at its
// sides, rather than refused.
private const val WIDEST = 2.39f
private const val ASPECT_DENOMINATOR = 10_000

/** The window's shape for a picture of [aspect] (width over height), within what the platform takes. */
internal fun pipAspectOf(aspect: Float?): Rational? {
    if (aspect == null || aspect <= 0f || aspect.isNaN()) return null
    val shape = aspect.coerceIn(1f / WIDEST, WIDEST)
    return Rational((shape * ASPECT_DENOMINATOR).roundToInt(), ASPECT_DENOMINATOR)
}

/** The window's glyphs are drawn this big, at the screen's density; the platform shows them at about 24 dp. */
private val PipIconSize = 32.dp

/** The window's buttons as the platform draws them, drawn once: the transport's glyphs, white, always the solid. */
internal class PipIcons(context: Context) {
    private val size = with(Density(context)) { PipIconSize.roundToPx() }
    val seekBack: Icon = icon(VelvetGlyph.Replay10)
    val play: Icon = icon(VelvetGlyph.Play)
    val pause: Icon = icon(VelvetGlyph.Pause)
    val seekForward: Icon = icon(VelvetGlyph.Forward10)

    private fun icon(glyph: VelvetGlyph): Icon = Icon.createWithBitmap(glyph.toBitmap(size, Color.White, active = true))
}

/** What [PipControlReceiver] hears: one of the window's buttons, named by [EXTRA_CONTROL]. */
internal const val ACTION_PIP_CONTROL = "codes.afk.velvet.action.PIP_CONTROL"
internal const val EXTRA_CONTROL = "control"

/**
 * The window's three buttons for [playing]: back 10 seconds, pause (or play), forward 10 seconds. Each sends a
 * broadcast to this app alone, which [PipControlReceiver] hears while the player is open.
 */
internal fun pipActionsOf(context: Context, playing: Boolean, icons: PipIcons): List<RemoteAction> =
    listOf(
        remoteAction(context, PipControl.SeekBack, icons.seekBack, R.string.player_seek_back),
        if (playing) remoteAction(context, PipControl.PlayPause, icons.pause, R.string.player_pause)
        else remoteAction(context, PipControl.PlayPause, icons.play, R.string.player_play),
        remoteAction(context, PipControl.SeekForward, icons.seekForward, R.string.player_seek_forward),
    )

private fun remoteAction(context: Context, control: PipControl, icon: Icon, title: Int): RemoteAction {
    val intent = Intent(ACTION_PIP_CONTROL).setPackage(context.packageName).putExtra(EXTRA_CONTROL, control.name)
    val pending =
        PendingIntent.getBroadcast(
            context,
            control.ordinal,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    val words = context.getString(title)
    return RemoteAction(icon, words, words, pending)
}

/**
 * The window for [spec]: its shape, its buttons, and, from Android 12, going into it by itself when the viewer goes
 * home while the film plays, resized as a video is (a cross-fade, not the picture stretched live).
 */
internal fun pipParamsOf(context: Context, spec: PipSpec, icons: PipIcons): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder().setActions(pipActionsOf(context, spec.playing, icons))
    spec.aspect?.let(builder::setAspectRatio)
    spec.source?.let(builder::setSourceRectHint)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        builder.setAutoEnterEnabled(spec.playing).setSeamlessResizeEnabled(false)
    }
    return builder.build()
}

/** The window as the player leaves it: no buttons, and nothing going into it by itself from another page. */
internal fun pipParamsOff(): PictureInPictureParams {
    val builder = PictureInPictureParams.Builder().setActions(emptyList())
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) builder.setAutoEnterEnabled(false)
    return builder.build()
}

/** Hears the window's buttons ([pipActionsOf]) and hands each to [onControl]; anything else it ignores. */
internal class PipControlReceiver(private val onControl: (PipControl) -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PIP_CONTROL) return
        val name = intent.getStringExtra(EXTRA_CONTROL) ?: return
        PipControl.entries.firstOrNull { it.name == name }?.let(onControl)
    }
}
