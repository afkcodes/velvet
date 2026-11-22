plugins { `kotlin-dsl` }

dependencies {
    implementation(libs.android.gradle)
    // AGP's built-in Kotlin compiles with this version.
    implementation(libs.kotlin.gradle)
    implementation(libs.compose.compiler.gradle)
    implementation(libs.kotlin.serialization.gradle)
    implementation(libs.spotless.gradle)
    implementation(libs.detekt.gradle)
    implementation(libs.roborazzi.gradle)
    testImplementation(libs.junit)
}
