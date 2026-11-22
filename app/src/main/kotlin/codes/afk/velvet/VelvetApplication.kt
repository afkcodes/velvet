package codes.afk.velvet

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode

class VelvetApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) enableStrictMode()
    }
}

/** Debug builds report main-thread disk and network work and leaked resources (ENGINEERING_STANDARDS.md). */
private fun enableStrictMode() {
    StrictMode.setThreadPolicy(
        StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().penaltyDeathOnNetwork().build()
    )
    StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectAll().penaltyLog().build())
}
