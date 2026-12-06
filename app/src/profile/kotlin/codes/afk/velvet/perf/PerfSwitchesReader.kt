package codes.afk.velvet.perf

import android.annotation.SuppressLint
import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.util.Log
import codes.afk.velvet.core.designsystem.perf.PerfSwitch
import codes.afk.velvet.core.designsystem.perf.PerfSwitches

/** Where `adb shell setprop` names the parts to leave out: "shades,cardClip". It lasts until the TV restarts. */
private const val PROPERTY = "debug.velvet.perf.off"
private const val TAG = "VelvetPerf"

/**
 * The profile build's TV Home bisect (tools/tv-home-bisect.md): as the app starts, before its first frame, switches off
 * the parts of TV Home that [PROPERTY] names, and logs what it switched off. Only the profile build has it (its source
 * set and manifest), so debug and release builds never switch anything off.
 *
 * A content provider because the platform creates it as the app starts, before any activity, with no call from the
 * app's own code; it answers no queries. Temporary, a measuring tool: it goes, with [PerfSwitches], once the cost of a
 * TV Home frame is found.
 */
internal class PerfSwitchesReader : ContentProvider() {
    override fun onCreate(): Boolean {
        val names = systemProperty(PROPERTY)
        val unknown = PerfSwitches.switchOff(names)
        val off = PerfSwitch.entries.filterNot(PerfSwitches::isOn).map(PerfSwitch::key)
        Log.i(TAG, "TV Home bisect: off $off (from $PROPERTY='$names')")
        if (unknown.isNotEmpty()) {
            val switches = PerfSwitch.entries.map(PerfSwitch::key)
            Log.w(TAG, "TV Home bisect: no switch is named $unknown; the switches are $switches")
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        0
}

/**
 * The system property [name], or "" when it is not set or cannot be read. Android has no public API for system
 * properties; `android.os.SystemProperties.get` is on the list of hidden methods apps may still call.
 */
@SuppressLint("PrivateApi")
private fun systemProperty(name: String): String = runCatching {
    Class.forName("android.os.SystemProperties").getMethod("get", String::class.java).invoke(null, name) as? String
}
    .onFailure { Log.w(TAG, "TV Home bisect: cannot read $name, nothing is switched off", it) }
    .getOrNull()
    .orEmpty()
