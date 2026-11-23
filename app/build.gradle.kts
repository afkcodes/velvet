plugins {
    id("velvet.android.application")
    id("velvet.compose")
    id("velvet.hilt")
    // Assembles the Hilt component from every module's bindings and the application's.
    id("com.google.dagger.hilt.android")
    id("velvet.serialization")
}

android {
    namespace = "codes.afk.velvet"
    defaultConfig {
        applicationId = "codes.afk.velvet"
        versionCode = 1
        versionName = "0.1.0"
    }
    buildFeatures.buildConfig = true
}

// The app wires everything together, so it sees every module; Hilt gathers each one's bindings from its classpath.
dependencies {
    implementation(projects.core.common)
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.model)
    implementation(projects.core.navigation)
    implementation(projects.core.network)
    implementation(projects.core.playback)
    implementation(projects.core.ui)
    implementation(projects.feature.detail)
    implementation(projects.feature.home)
    implementation(projects.feature.library)
    implementation(projects.feature.player)
    implementation(projects.feature.search)
    implementation(projects.feature.settings)
    implementation(projects.feature.setup)
    implementation(projects.feature.streams)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.hilt.android)
    implementation(libs.kotlinx.collections.immutable)
    implementation(libs.okhttp)

    testImplementation(projects.core.testing)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
