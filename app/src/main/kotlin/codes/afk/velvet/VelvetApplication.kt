package codes.afk.velvet

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.StrictMode
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider

/**
 * Builds the dependency graph and nothing else: every other start-up cost waits until something needs it. Coil asks the
 * application for the app's one image loader, which Hilt builds on first use from the app's one HTTP client. Velvet's
 * trace sections go to the system trace from the start ([installSystemTracing]), recorded only while a trace asks.
 */
@HiltAndroidApp
class VelvetApplication : Application(), SingletonImageLoader.Factory {
    // Field injection is how Hilt reaches an Application. A Provider keeps the loader from being built at start-up.
    @Inject lateinit var imageLoader: Provider<ImageLoader>

    override fun onCreate() {
        super.onCreate()
        installSystemTracing()
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) enableStrictMode()
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}

/**
 * Debug builds report main-thread disk and network work and leaked resources (ENGINEERING_STANDARDS.md). The VM policy
 * lists its detections instead of using `detectAll`, which would include untagged sockets: Velvet tags no traffic with
 * `TrafficStats`, so that check reports every OkHttp socket and floods the log.
 */
private fun enableStrictMode() {
    StrictMode.setThreadPolicy(
        StrictMode.ThreadPolicy.Builder().detectAll().penaltyLog().penaltyDeathOnNetwork().build()
    )
    StrictMode.setVmPolicy(
        StrictMode.VmPolicy.Builder()
            .detectActivityLeaks()
            .detectLeakedClosableObjects()
            .detectLeakedRegistrationObjects()
            .detectLeakedSqlLiteObjects()
            .detectFileUriExposure()
            .detectCleartextNetwork()
            .detectContentUriWithoutPermission()
            .detectNonSdkApiUsage()
            .detectApiSpecificViolations()
            .penaltyLog()
            .build()
    )
}

/** What the platform adds since API 28, each only where it exists. */
private fun StrictMode.VmPolicy.Builder.detectApiSpecificViolations(): StrictMode.VmPolicy.Builder = apply {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        detectCredentialProtectedWhileLocked()
        detectImplicitDirectBoot()
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        detectIncorrectContextUse()
        detectUnsafeIntentLaunch()
    }
}
