// libvelvet_dovi.so for Velvet's two ABIs (built by build.sh with cargo-ndk) and LibDovi.java, its binding, as one AAR
// with no dependencies. build.sh passes the paths and pins as -P properties.
plugins {
    id("com.android.library")
    `maven-publish`
}

fun pin(name: String): String = providers.gradleProperty("libdovi.$name").get()

layout.buildDirectory = file(pin("work")).resolve("aar-build")

android {
    namespace = "codes.afk.velvet.dovi"
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) }
    // The libraries come stripped; the NDK is named only so that AGP's strip step finds its tools.
    ndkVersion = pin("ndk")
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        consumerProguardFiles("proguard-rules.txt")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") { jniLibs.directories.add(pin("jniLibs")) }
    publishing { singleVariant("release") }
}

publishing {
    publications {
        register<MavenPublication>("release") {
            groupId = "codes.afk.velvet.thirdparty"
            artifactId = "libdovi"
            // The dolby_vision crate's version: the catalog's libdovi.
            version = pin("version")
            afterEvaluate { from(components["release"]) }
        }
    }
    repositories { maven(url = pin("repo")) { name = "thirdParty" } }
}
