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
    }
}

configureKotlin()
