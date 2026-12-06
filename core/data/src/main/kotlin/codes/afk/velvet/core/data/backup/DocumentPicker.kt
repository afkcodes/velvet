package codes.afk.velvet.core.data.backup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import codes.afk.velvet.core.common.IoDispatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

// The types the Backup page launches the picker with: a backup is offered as any file, and any file is asked for.
private const val BACKUP_TYPE = "application/octet-stream"
private const val ANY_TYPE = "*/*"

/**
 * Activities that answer for a document picker on a device that has none: Android TV's framework stubs take
 * `ACTION_CREATE_DOCUMENT` (a Sony Bravia on Android TV 9) and do nothing with it.
 */
private val Stubs = setOf("com.google.android.tv.frameworkpackagestubs")

/**
 * Whether this device has the system's document picker: an activity, other than a stub, for both opening a document
 * (`ACTION_OPEN_DOCUMENT`) and creating one (`ACTION_CREATE_DOCUMENT`), as the Backup page asks for them. Phones have
 * one; many TVs (Fire OS, Android TV) have neither or only a stub. The manifest's `<queries>` lets the answer see the
 * picker on Android 11 and later.
 */
internal class DocumentPicker
@Inject
constructor(@ApplicationContext private val context: Context, @IoDispatcher private val io: CoroutineDispatcher) {
    /** Asked of the package manager, off the main thread. */
    suspend fun available(): Boolean =
        withContext(io) {
            Intent(Intent.ACTION_OPEN_DOCUMENT).setType(ANY_TYPE).hasRealHandler() &&
                Intent(Intent.ACTION_CREATE_DOCUMENT).setType(BACKUP_TYPE).hasRealHandler()
        }

    private fun Intent.hasRealHandler(): Boolean = handlers(this).any { it.activityInfo.packageName !in Stubs }

    private fun handlers(intent: Intent): List<ResolveInfo> {
        val packages = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packages.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
            )
        } else {
            // The flags as an Int are deprecated from Android 13, which has the call above; Fire OS is below it.
            @Suppress("DEPRECATION") packages.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        }
    }
}
