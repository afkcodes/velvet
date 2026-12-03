plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.screenshot")
}

android { namespace = "codes.afk.velvet.core.ui" }

// The components speak in design-system and model types, in immutable lists and (a list of sources) in releases, so
// consumers see all four.
dependencies {
    api(projects.core.addons)
    api(projects.core.designsystem)
    api(projects.core.model)
    api(libs.kotlinx.collections.immutable)
    implementation(libs.coil.compose)
    implementation(libs.kotlinx.coroutines.core)
    // A tile's logo is baked into a new bitmap (`CardLogoBake`): the catalog's core-ktx, as the design system has it.
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
    // The card menu's tests raise the sheet, which hears Back: the test host activity must carry that dispatcher.
    testImplementation(libs.androidx.activity.compose)
}
