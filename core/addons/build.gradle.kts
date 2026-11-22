plugins {
    id("velvet.jvm.library")
    id("velvet.serialization")
    id("velvet.hilt")
}

// The public API speaks in Outcome, model types and the network edge, so consumers see all three.
dependencies {
    api(projects.core.common)
    api(projects.core.model)
    api(projects.core.network)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
