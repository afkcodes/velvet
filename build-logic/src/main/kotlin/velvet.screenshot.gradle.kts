import com.android.build.api.dsl.LibraryExtension

// Applied after an Android library convention: Roborazzi screenshot tests on Robolectric (ADR 0007). Baselines live in
// the module's src/test/screenshots; `check` verifies them and `./gradlew recordRoborazziDebug` records them.
plugins { id("io.github.takahirom.roborazzi") }

extensions.configure<LibraryExtension> { testOptions.unitTests.isIncludeAndroidResources = true }

roborazzi { outputDir.set(layout.projectDirectory.dir("src/test/screenshots")) }

// A plain test run (and so `check`) compares every screenshot with its baseline; the Roborazzi record, compare and
// verify tasks pass their own mode, which is left alone.
val explicitMode =
    listOf("record", "compare", "verify").any { providers.gradleProperty("roborazzi.test.$it").isPresent }

if (!explicitMode) {
    tasks.withType<Test>().configureEach { systemProperty("roborazzi.test.verify", "true") }
}

dependencies {
    "testImplementation"(catalog.libraryOf("junit"))
    "testImplementation"(catalog.libraryOf("robolectric"))
    "testImplementation"(catalog.libraryOf("roborazzi"))
    "testImplementation"(catalog.libraryOf("roborazzi-compose"))
    "testImplementation"(catalog.libraryOf("roborazzi-junit-rule"))
    "testImplementation"(catalog.libraryOf("androidx-compose-ui-test-junit4"))
    "debugImplementation"(catalog.libraryOf("androidx-compose-ui-test-manifest"))
}
