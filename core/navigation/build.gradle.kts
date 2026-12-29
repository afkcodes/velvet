plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.serialization")
    id("velvet.screenshot")
}

android { namespace = "codes.afk.velvet.core.navigation" }

// The keys implement NavKey and are saved with the back stack, so consumers see Navigation 3's runtime and the
// serialization configuration that saves them. The phone's page stage (ADR 0016) moves pages on the design system's
// springs, keeps each entry's ViewModels, gives each page a lifecycle that stops while it is out of view, and hears
// the back gesture through NavigationEvent.
dependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.kotlinx.serialization.json)
    implementation(projects.core.designsystem)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    // Each page's own lifecycle, held at created while it is out of view.
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigationevent.compose)

    testImplementation(projects.core.testing)
    testImplementation(libs.androidx.test.core)
}
