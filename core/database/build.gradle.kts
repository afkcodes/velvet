plugins {
    id("velvet.android.library")
    id("velvet.serialization")
    id("velvet.room")
    id("velvet.hilt")
}

android { namespace = "codes.afk.velvet.core.database" }

// The stores speak in model types and Flow, so consumers see both.
dependencies {
    api(projects.core.model)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.turbine)
}
