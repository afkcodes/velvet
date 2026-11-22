import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

// One screen family (docs/ARCHITECTURE.md): an Android library with Compose, Hilt ViewModels, Roborazzi screenshot
// tests
// and the dependencies every feature shares. Features never depend on each other (checkModuleGraph); they reach the
// rest of the app through the callbacks their route composable takes.
plugins {
    id("velvet.android.library")
    id("velvet.compose")
    id("velvet.hilt")
    id("velvet.screenshot")
}

dependencies {
    "implementation"(project(":core:designsystem"))
    "implementation"(project(":core:ui"))
    "implementation"(project(":core:data"))
    "implementation"(project(":core:model"))
    "implementation"(project(":core:common"))
    "implementation"(catalog.libraryOf("androidx-compose-ui-tooling-preview"))
    "implementation"(catalog.libraryOf("androidx-lifecycle-runtime-compose"))
    "implementation"(catalog.libraryOf("androidx-hilt-lifecycle-viewmodel-compose"))
    "implementation"(catalog.libraryOf("androidx-navigationevent-compose"))
    "implementation"(catalog.libraryOf("kotlinx-collections-immutable"))
    "debugImplementation"(catalog.libraryOf("androidx-compose-ui-tooling"))

    "testImplementation"(project(":core:testing"))
    "testImplementation"(catalog.libraryOf("androidx-test-core"))
    // The test host activity must be the app's version of ComponentActivity, which carries NavigationEvent's
    // dispatcher.
    "testImplementation"(catalog.libraryOf("androidx-activity-compose"))
}

// The Compose compiler writes what it decided about every composable (skippable, stable or unstable parameters) while
// the debug sources compile. `checkScreenStability` reads it, so a screen that would recompose needlessly fails `check`
// (ADR 0010). The directory is declared as an output so that a cached compile brings the report with it.
val composeReports = layout.buildDirectory.dir("compose_compiler")

tasks.withType<KotlinCompile>().configureEach {
    if (name == "compileDebugKotlin") {
        outputs.dir(composeReports)
        compilerOptions.freeCompilerArgs.addAll(
            composeReports.map {
                listOf("-P", "plugin:androidx.compose.compiler.plugins.kotlin:reportsDestination=${it.asFile.path}")
            }
        )
    }
}

registerScreenStabilityCheck(composeReports)
