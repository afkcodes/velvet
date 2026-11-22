package codes.afk.velvet.core.playback

import android.content.Context
import android.hardware.display.DisplayManager
import android.view.Display

/** The modes the display offers and the one it is in. */
internal data class DisplayModes(val supported: List<DisplayModeInfo>, val current: DisplayModeInfo)

/** Reads the default display; null when the system has none to report (a headless test device). */
internal fun readDisplayModes(context: Context): DisplayModes? {
    val display = defaultDisplay(context) ?: return null
    return DisplayModes(display.supportedModes.map { it.toInfo() }, display.mode.toInfo())
}

/** The mode the display is in right now; cheaper than [readDisplayModes] when the list of modes isn't needed. */
internal fun currentDisplayMode(context: Context): DisplayModeInfo? = defaultDisplay(context)?.mode?.toInfo()

internal fun defaultDisplay(context: Context): Display? =
    context.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)

private fun Display.Mode.toInfo() = DisplayModeInfo(modeId, physicalWidth, physicalHeight, refreshRate)
