plugins {
    id("velvet.android.library")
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
