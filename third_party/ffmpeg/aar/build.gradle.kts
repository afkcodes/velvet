// Media3's decoder_ffmpeg module, built as upstream builds it (its sources, manifest, ProGuard rules and CMakeLists.txt,
// unchanged), for Velvet's two ABIs with the pinned NDK. build.sh passes the paths and pins as -P properties.
plugins {
    id("com.android.library")
    `maven-publish`
}

fun pin(name: String): String = providers.gradleProperty("ffmpeg.$name").get()

val module = file(pin("module"))
val media3 = libs.versions.androidx.media3.get()

layout.buildDirectory = file(pin("work")).resolve("aar-build")

android {
    namespace = "androidx.media3.decoder.ffmpeg"
    compileSdk { version = release(libs.versions.android.compileSdk.get().toInt()) }
    ndkVersion = pin("ndk")
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        ndk { abiFilters += pin("abis").split(",") }
        consumerProguardFiles(module.resolve("proguard-rules.txt"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets.getByName("main") {
        manifest.srcFile(module.resolve("src/main/AndroidManifest.xml"))
        java.directories.add(module.resolve("src/main/java").path)
    }
    externalNativeBuild.cmake {
        path = module.resolve("src/main/jni/CMakeLists.txt")
        version = "3.22.1"
        buildStagingDirectory = file(pin("work")).resolve("cxx")
    }
    publishing { singleVariant("release") }
}

// As upstream's module: the decoder API, the player it plugs into, and the annotations its sources use.
dependencies {
    api("androidx.media3:media3-decoder:$media3")
    implementation(libs.androidx.media3.exoplayer)
    implementation("androidx.annotation:annotation:1.6.0")
    compileOnly("org.checkerframework:checker-qual:3.42.0")
}

publishing {
    publications {
        register<MavenPublication>("release") {
            // The name Media3 gives the module in its own version constraints; Google does not publish it.
            groupId = "androidx.media3"
            artifactId = "lib-decoder-ffmpeg"
            version = media3
            afterEvaluate { from(components["release"]) }
        }
    }
    repositories { maven(url = pin("repo")) { name = "thirdParty" } }
}
