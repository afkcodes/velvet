plugins {
    id("velvet.android.library")
    id("velvet.serialization")
    id("velvet.hilt")
}

android { namespace = "codes.afk.velvet.core.datastore" }

// The stores speak in model types and Flow, so consumers see both.
dependencies {
    api(projects.core.model)
    implementation(projects.core.common)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.tink.android)

    testImplementation(projects.core.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
}
