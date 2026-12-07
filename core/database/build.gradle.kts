plugins {
    id("velvet.android.library")
    id("velvet.serialization")
    id("velvet.room")
    id("velvet.hilt")
}

android {
    namespace = "codes.afk.velvet.core.database"
    // The migration test opens the database at an older version from its exported schema.
    sourceSets.getByName("test").assets.directories += "$projectDir/schemas"
}

// The stores speak in model types and Flow, so consumers see both.
dependencies {
    api(projects.core.model)
    api(libs.kotlinx.coroutines.core)
    // Its reads and writes are traced (ENGINEERING_STANDARDS.md, "Tracing on a device").
    implementation(projects.core.common)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.turbine)
}
