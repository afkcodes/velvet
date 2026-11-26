plugins { id("velvet.android.feature") }

android { namespace = "codes.afk.velvet.feature.settings" }

// The Backup page asks the system's document picker where a backup goes and which one to restore.
dependencies {
    // The storage buffer's size and Clear (Settings › Playback), through its public StorageBuffer API.
    implementation(projects.core.playback)
    implementation(libs.androidx.activity.compose)
}
