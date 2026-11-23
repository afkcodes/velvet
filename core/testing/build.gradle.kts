plugins {
    id("velvet.android.library")
    id("velvet.compose")
}

android { namespace = "codes.afk.velvet.core.testing" }

// Consumers use the fakes together with the test libraries they are written for, so those come along as `api`: JUnit,
// Turbine and coroutines test for ViewModels; Compose UI test, Robolectric and Roborazzi for the screenshot base
// classes.
dependencies {
    // The Compose test libraries below have no version of their own; consumers get the BOM that supplies it.
    api(platform(libs.androidx.compose.bom))
    api(projects.core.common)
    api(projects.core.data)
    api(projects.core.datastore)
    api(projects.core.model)
    api(projects.core.playback)
    api(libs.junit)
    api(libs.kotlinx.coroutines.test)
    api(libs.turbine)
    api(libs.androidx.compose.ui.test.junit4)
    api(libs.robolectric)
    api(libs.roborazzi)
    api(libs.roborazzi.compose)
    implementation(libs.coil.compose)
    // The POCO screenshot base overrides the window's insets with `WindowInsetsCompat`, which the Compose test
    // libraries reach only at an old androidx.core; the activity brings the one every screen runs on.
    implementation(libs.androidx.activity.compose)
}
