import java.time.Duration

// Quality gates every module runs in `check` (ADR 0010): ktfmt, detekt with the Compose rules,
// the module-graph check and the source-size check. Lint and Kotlin warnings are set by the
// Android and JVM conventions.
plugins {
    id("com.diffplug.spotless")
    id("dev.detekt")
}

// A test task still running after this has hung (issue #94), and fails instead of holding `check` forever. The slowest
// one takes 35 s with every module's tests running at once (`:core:designsystem`, measured with --profile); this leaves
// it some 25 times that, for a far busier machine. A Mac asleep mid-run doesn't count: Gradle times the task on a
// scheduled executor, whose clock stands still while the machine sleeps.
tasks.withType<Test>().configureEach { timeout.set(Duration.ofMinutes(15)) }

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

// One invocation, `./gradlew spotlessApply check`, must be safe: with parallel execution, lint, detekt and the compiler
// would otherwise read a source file while spotlessApply is rewriting it. Everything else here waits for it.
tasks.matching { !it.name.startsWith("spotless") }.configureEach { mustRunAfter(tasks.named("spotlessApply")) }

// Lint reads the generated sources of a module's tests (KSP, Hilt). Run while they were being regenerated, it crashed
// inside its Kotlin analysis, with or without spotless. Lint therefore waits for the generators of its own module.
tasks
    .matching { it.name.startsWith("lintAnalyze") }
    .configureEach { mustRunAfter(tasks.matching { it.name.startsWith("ksp") || it.name.startsWith("hilt") }) }
