plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.screenshot")
}

android { namespace = "codes.afk.velvet.core.designsystem" }

dependencies {
    // The public API is made of Compose types (Modifier, Painter, ImageVector), so consumers get them transitively.
    api(libs.androidx.compose.foundation)
    // TV primitives (focus, click and long-press handling) stay an implementation detail of the TV components.
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(projects.core.testing)
}
