plugins {
    id("com.android.application")
    id("velvet.quality")
}

// The release key (ADR 0017) lives outside the repository: these four Gradle properties, set in
// ~/.gradle/gradle.properties, or environment variables of the same names. None is needed by `check` or CI; without
// them a release builds unsigned and says how to sign it. Their values are never printed.
val releaseSigning: Map<String, String?> =
    listOf(
            "VELVET_RELEASE_STORE_FILE",
            "VELVET_RELEASE_STORE_PASSWORD",
            "VELVET_RELEASE_KEY_ALIAS",
            "VELVET_RELEASE_KEY_PASSWORD",
        )
        .associateWith { name -> providers.gradleProperty(name).orElse(providers.environmentVariable(name)).orNull }

val missingSigning = releaseSigning.filterValues { it.isNullOrBlank() }.keys

if (missingSigning.isNotEmpty() && missingSigning.size < releaseSigning.size) {
    throw GradleException("Release signing is half set up: $missingSigning missing (see docs/release.md)")
}

android {
    configureAndroid(project)
    defaultConfig.targetSdk = catalog.versionOf("android-targetSdk").toInt()
    if (missingSigning.isEmpty()) {
        signingConfigs.create("release") {
            storeFile = file(releaseSigning.getValue("VELVET_RELEASE_STORE_FILE").orEmpty().expandHome())
            storePassword = releaseSigning.getValue("VELVET_RELEASE_STORE_PASSWORD")
            keyAlias = releaseSigning.getValue("VELVET_RELEASE_KEY_ALIAS")
            keyPassword = releaseSigning.getValue("VELVET_RELEASE_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("release")
        }
        // The real app's speed with a different identity: R8 and shrinking as in release, installed beside the
        // owner's debug build (a release or debug install over it would wipe its encrypted add-on setup).
        // Signed with the debug key because it is for measuring on our own devices and is never shipped.
        create("profile") {
            initWith(getByName("release"))
            isDebuggable = false
            applicationIdSuffix = ".profile"
            versionNameSuffix = "-profile"
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
}

if (missingSigning.isNotEmpty()) {
    tasks
        .matching { it.name == "assembleRelease" || it.name == "bundleRelease" }
        .configureEach {
            doLast {
                logger.lifecycle(
                    "Velvet: this release is unsigned. To sign it, set the VELVET_RELEASE_* properties in " +
                        "~/.gradle/gradle.properties (docs/release.md)."
                )
            }
        }
}

configureKotlin()

/** A path written as `~/...` (as docs/release.md does), under the home directory: Gradle does not expand `~`. */
fun String.expandHome(): String = if (startsWith("~/")) System.getProperty("user.home") + substring(1) else this
