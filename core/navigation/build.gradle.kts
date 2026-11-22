plugins {
    id("velvet.android.library")
    id("velvet.serialization")
}

android { namespace = "codes.afk.velvet.core.navigation" }

// The keys implement NavKey and are saved with the back stack, so consumers see Navigation 3's runtime and the
// serialization configuration that saves them.
dependencies {
    api(libs.androidx.navigation3.runtime)
    api(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
