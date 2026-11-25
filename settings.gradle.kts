pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        // Media3's FFmpeg audio decoder is not on Google's Maven: third_party/ffmpeg/build.sh builds it from pinned
        // sources and commits the AAR here, so a build needs no NDK (ADR 0011). Only that module comes from here.
        exclusiveContent {
            forRepository { maven(url = rootDir.resolve("third_party/ffmpeg/maven")) { name = "velvetFfmpeg" } }
            filter { includeModule("androidx.media3", "lib-decoder-ffmpeg") }
        }
        // Velvet's bridge to libdovi (Dolby Vision profile 7 to 8.1), built and kept the same way by
        // third_party/libdovi/build.sh. Only that module comes from here.
        exclusiveContent {
            forRepository { maven(url = rootDir.resolve("third_party/libdovi/maven")) { name = "velvetLibdovi" } }
            filter { includeModule("codes.afk.velvet.thirdparty", "libdovi") }
        }
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "velvet"

include(":app")

include(":core:common")

include(":core:model")

include(":core:network")

include(":core:addons")

include(":core:designsystem")

include(":core:database")

include(":core:datastore")

include(":core:data")

include(":core:testing")

include(":core:playback")

include(":core:navigation")

include(":core:ui")

include(":feature:setup")

include(":feature:home")

include(":feature:detail")

include(":feature:player")

include(":feature:search")

include(":feature:library")

include(":feature:settings")
