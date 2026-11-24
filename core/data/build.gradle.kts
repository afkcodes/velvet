plugins {
    id("velvet.android.library")
    // A backup's payload is JSON (ADR 0017).
    id("velvet.serialization")
    id("velvet.hilt")
    // Only so the Hilt graph test can assemble a component from every core module's bindings.
    id("com.google.dagger.hilt.android")
}

android { namespace = "codes.afk.velvet.core.data" }

// The repositories speak in model types, Outcome, Flow and the add-on response types, so consumers see all of them.
dependencies {
    api(projects.core.addons)
    api(projects.core.common)
    api(projects.core.model)
    api(libs.kotlinx.coroutines.core)
    implementation(projects.core.database)
    implementation(projects.core.datastore)
    implementation(libs.kotlinx.serialization.json)
    // `toUri` for the documents a backup is read from and written to.
    implementation(libs.androidx.core.ktx)

    testImplementation(projects.core.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.robolectric)
    testImplementation(libs.hilt.android.testing)
    testImplementation(libs.turbine)
    kspTest(libs.hilt.compiler)
}
