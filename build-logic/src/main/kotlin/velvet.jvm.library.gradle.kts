// Pure JVM library: no Android types, so its tests run on the JVM (docs/ARCHITECTURE.md).
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("com.android.lint")
    id("velvet.quality")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

lint { configureLint() }

configureKotlin()
