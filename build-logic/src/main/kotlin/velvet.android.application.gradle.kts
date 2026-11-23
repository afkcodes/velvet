plugins {
    id("com.android.application")
    id("velvet.quality")
}

android {
    configureAndroid(project)
    defaultConfig.targetSdk = catalog.versionOf("android-targetSdk").toInt()
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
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

configureKotlin()
