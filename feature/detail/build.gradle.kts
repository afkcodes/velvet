plugins { id("velvet.android.feature") }

android { namespace = "codes.afk.velvet.feature.detail" }

// The page gets Play's start ready before the tap through the warm-up's interface (StartWarmer); Media3 stays inside
// :core:playback.
dependencies { implementation(projects.core.playback) }
