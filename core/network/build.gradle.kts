plugins {
    id("velvet.jvm.library")
    id("velvet.serialization")
    id("velvet.hilt")
}

// These types appear in this module's public API, so consumers see them without declaring them again.
dependencies {
    api(projects.core.common)
    api(libs.kotlinx.coroutines.core)
    api(libs.kotlinx.serialization.json)
    api(libs.okhttp)
    implementation(libs.okhttp.coroutines)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
}
