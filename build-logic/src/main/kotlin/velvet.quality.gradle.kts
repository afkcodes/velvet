// Quality gates every module runs in `check` (ADR 0010): ktfmt, detekt with the Compose rules,
// the module-graph check and the source-size check. Lint and Kotlin warnings are set by the
// Android and JVM conventions.
plugins {
    id("com.diffplug.spotless")
    id("dev.detekt")
}

spotless {
    kotlin {
        target("src/**/*.kt")
        ktfmt(catalog.versionOf("ktfmt")).kotlinlangStyle().configure { it.setMaxWidth(MAX_LINE_WIDTH) }
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktfmt(catalog.versionOf("ktfmt")).kotlinlangStyle().configure { it.setMaxWidth(MAX_LINE_WIDTH) }
    }
}

detekt {
    buildUponDefaultConfig = true
    parallel = true
    config.setFrom(isolated.rootProject.projectDirectory.file("config/detekt/detekt.yml"))
}

dependencies { "detektPlugins"(catalog.libraryOf("compose-rules-detekt")) }

registerModuleGraphCheck()

registerSourceLimitsCheck()
