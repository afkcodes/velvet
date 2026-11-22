// Root project: formats the build scripts and build-logic, and makes `check` cover build-logic's tests.
plugins {
    base
    id("com.diffplug.spotless")
}

spotless {
    kotlin {
        target("build-logic/src/**/*.kt")
        ktfmt(catalog.versionOf("ktfmt")).kotlinlangStyle().configure { it.setMaxWidth(MAX_LINE_WIDTH) }
    }
    kotlinGradle {
        target("*.gradle.kts", "build-logic/*.gradle.kts", "build-logic/src/**/*.gradle.kts")
        ktfmt(catalog.versionOf("ktfmt")).kotlinlangStyle().configure { it.setMaxWidth(MAX_LINE_WIDTH) }
    }
}

tasks.named("check") { dependsOn(gradle.includedBuild("build-logic").task(":check")) }
