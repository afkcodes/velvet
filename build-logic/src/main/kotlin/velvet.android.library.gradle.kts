plugins {
    id("com.android.library")
    id("velvet.quality")
}

android {
    configureAndroid(project)
    // Robolectric tests (Room, Android stores, later Compose) need the merged resources and manifest.
    testOptions.unitTests.isIncludeAndroidResources = true
    // One shared Robolectric configuration (the Android version tests run on) for every module.
    sourceSets.getByName("test").resources.directories +=
        isolated.rootProject.projectDirectory.dir("config/robolectric").asFile.path
}

configureKotlin()
