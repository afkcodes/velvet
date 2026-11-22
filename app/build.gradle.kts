plugins {
    id("velvet.android.application")
    id("velvet.compose")
}

android {
    namespace = "codes.afk.velvet"
    defaultConfig {
        applicationId = "codes.afk.velvet"
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
}
