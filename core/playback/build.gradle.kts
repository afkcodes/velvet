plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.hilt")
}

android { namespace = "codes.afk.velvet.core.playback" }

// Media3 types never reach a public signature (features see only PlayerController), so they stay implementation. The
// player's surface is a composable that takes the controller; its Compose side (media3-ui-compose) stays in here too.
dependencies {
    api(projects.core.common)
    api(projects.core.model)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.session)
    implementation(libs.androidx.media3.ui.compose)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.media3.test.utils)
    testImplementation(libs.androidx.media3.test.utils.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
