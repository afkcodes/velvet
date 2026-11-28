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
    // FFmpeg's audio decoder (AC-3, E-AC-3, TrueHD, DTS) for devices without them. Media3's renderers factory finds it
    // on the classpath by name, so nothing here compiles against it; the AAR comes from third_party/ffmpeg (ADR 0011).
    runtimeOnly(libs.androidx.media3.decoder.ffmpeg)
    // libdovi through Velvet's own JNI bridge, which turns Dolby Vision profile 7 into 8.1 while it plays; the AAR
    // comes from third_party/libdovi (ADR 0011).
    implementation(libs.velvet.libdovi)
    // HLS (.m3u8), which some add-ons serve. Media3's media source factory also finds it on the classpath by name.
    runtimeOnly(libs.androidx.media3.exoplayer.hls)
    // DASH (.mpd), which some add-ons serve for ClearKey DRM content. Also found on the classpath by name.
    runtimeOnly(libs.androidx.media3.exoplayer.dash)

    // The data layer's request mapping, so a test pins that the warm-up and the player file a release under one key.
    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.media3.decoder.ffmpeg)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.media3.test.utils)
    testImplementation(libs.androidx.media3.test.utils.robolectric)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
}
