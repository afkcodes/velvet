// A build of its own, run only by third_party/libdovi/build.sh: it packages libvelvet_dovi.so (built by the script) with
// its Java binding as an AAR. Versions come from the app's catalog, so the AAR matches the app.
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    // A plugin's version can't come from a catalog accessor here, so the app's AGP is read from the catalog file.
    val agp =
        file("../../../gradle/libs.versions.toml").useLines { lines ->
            lines.first { it.startsWith("agp = ") }.substringAfter('"').substringBefore('"')
        }
    plugins { id("com.android.library") version agp }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs { create("libs") { from(files("../../../gradle/libs.versions.toml")) } }
}

rootProject.name = "libdovi"
