plugins { id("velvet.android.feature") }

android { namespace = "codes.afk.velvet.feature.player" }

// The player talks to playback through PlayerController only (:core:playback keeps Media3 to itself). The activity's
// window is the screen's to set up: landscape and bars on the phone, the display mode on TV.
dependencies {
    implementation(projects.core.playback)
    implementation(libs.androidx.activity.compose)
}
