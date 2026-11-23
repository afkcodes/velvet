plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.screenshot")
}

android { namespace = "codes.afk.velvet.core.ui" }

// The components speak in design-system and model types, and in immutable lists, so consumers see all three.
dependencies {
    api(projects.core.designsystem)
    api(projects.core.model)
    api(libs.kotlinx.collections.immutable)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    // The card menu's tests raise the sheet, which hears Back: the test host activity must carry that dispatcher.
    testImplementation(libs.androidx.activity.compose)
}
