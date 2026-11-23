plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.screenshot")
}

android { namespace = "codes.afk.velvet.core.designsystem" }

dependencies {
    // The public API is made of Compose types (Modifier, Painter, ImageVector), so consumers get them transitively.
    api(libs.androidx.compose.foundation)
    // Lists in the public API are immutable, so the composables taking them stay skippable (the tab bar's items).
    api(libs.kotlinx.collections.immutable)
    // TV primitives (focus, click and long-press handling) stay an implementation detail of the TV components.
    implementation(libs.androidx.tv.material)
    // The sheet hears Back while it is up, as every page does.
    implementation(libs.androidx.navigationevent.compose)
    // Bitmap.createBitmap and scale (frost). Only debug had it, through ui-tooling, so release did not compile.
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(projects.core.testing)
    // The test host activity must be the one that carries NavigationEvent's dispatcher, which the sheet hears Back on.
    testImplementation(libs.androidx.activity.compose)
}
