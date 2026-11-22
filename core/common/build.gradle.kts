plugins {
    id("velvet.jvm.library")
    id("velvet.hilt")
}

// The qualifiers and the dispatchers they name are this module's public API, so consumers see them directly.
dependencies {
    api(libs.javax.inject)
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
