// Dependency injection with Hilt, processed by KSP (ADR 0006). Applied to any module that declares bindings. Pure JVM
// modules use hilt-core, which has the same annotations without Android; Android modules get hilt-android. The Hilt
// Gradle plugin, which assembles a component, is applied only where one is built: :app, and :core:data for its graph
// test.
plugins { id("com.google.devtools.ksp") }

pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
    dependencies { "implementation"(catalog.libraryOf("hilt-core")) }
}

pluginManager.withPlugin("com.android.library") {
    dependencies { "implementation"(catalog.libraryOf("hilt-android")) }
}

dependencies { "ksp"(catalog.libraryOf("hilt-compiler")) }
