plugins { id("velvet.android.feature") }

android { namespace = "codes.afk.velvet.feature.settings" }

// The Backup page asks the system's document picker where a backup goes and which one to restore.
dependencies { implementation(libs.androidx.activity.compose) }
