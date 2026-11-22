package codes.afk.velvet

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import codes.afk.velvet.core.designsystem.theme.FormFactor

/** A television is a device in television UI mode or one that declares Leanback (Fire TV and Android TV both do). */
internal fun formFactorOf(uiModeType: Int, hasLeanback: Boolean): FormFactor =
    if (uiModeType == Configuration.UI_MODE_TYPE_TELEVISION || hasLeanback) FormFactor.Tv else FormFactor.Phone

/** The layout to host, decided once when the activity starts: a device does not change from TV to phone. */
internal fun Context.detectFormFactor(): FormFactor {
    val uiMode = getSystemService(UiModeManager::class.java)?.currentModeType ?: Configuration.UI_MODE_TYPE_NORMAL
    return formFactorOf(uiMode, packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK))
}
