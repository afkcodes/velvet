import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault

/**
 * The project dependencies each core module may declare, from the module table in docs/ARCHITECTURE.md. A core module
 * missing from this map fails the check: new modules need an ADR and an entry here.
 */
private val coreModuleDependencies: Map<String, Set<String>> =
    mapOf(
        ":core:model" to emptySet(),
        ":core:common" to emptySet(),
        ":core:network" to setOf(":core:common"),
        ":core:addons" to setOf(":core:network", ":core:model", ":core:common"),
        ":core:database" to setOf(":core:model", ":core:common"),
        ":core:datastore" to setOf(":core:model", ":core:common"),
        ":core:data" to
            setOf(
                ":core:addons",
                ":core:database",
                ":core:datastore",
                ":core:network",
                ":core:model",
                ":core:common",
            ),
        ":core:playback" to setOf(":core:model", ":core:common"),
        ":core:designsystem" to emptySet(),
        ":core:ui" to setOf(":core:designsystem", ":core:addons", ":core:model"),
        ":core:navigation" to setOf(":core:model", ":core:designsystem"),
    )

/** Modules that stay pure JVM so their tests run without Android. */
private val pureJvmModules = setOf(":core:model", ":core:common", ":core:network", ":core:addons")

private const val TESTING = ":core:testing"
private const val PLAYBACK = ":core:playback"

/** The group of the native modules third_party/ builds that are not Media3's own (libdovi). */
private const val NATIVE_PLAYER_GROUP = "codes.afk.velvet.thirdparty"

/** Everything [module] declares that breaks the module rules; empty when it follows them. */
internal fun moduleGraphViolations(
    module: String,
    isAndroid: Boolean,
    productionDependencies: Set<String>,
    testDependencies: Set<String>,
    externalGroups: Set<String>,
): List<String> = buildList {
    if (module in pureJvmModules && isAndroid) add("$module must stay pure JVM but applies an Android plugin")
    if (TESTING in productionDependencies) add("$module: only test source sets may depend on $TESTING")
    if (module != PLAYBACK) {
        externalGroups
            .filter { it.startsWith("androidx.media3") }
            .forEach { add("$module depends on $it; only $PLAYBACK may use Media3") }
        externalGroups
            .filter { it == NATIVE_PLAYER_GROUP }
            .forEach { add("$module depends on $it; only $PLAYBACK may use the native player modules") }
        (productionDependencies + testDependencies)
            .filter { it.startsWith(":third_party") }
            .forEach { add("$module depends on $it; only $PLAYBACK may use third_party modules") }
    }
    // A module's own test configurations may point back at the module itself (Roborazzi does); that is no dependency.
    val all = (productionDependencies + (testDependencies - TESTING)) - module
    when {
        module.startsWith(":feature:") ->
            all.filter { it.startsWith(":feature:") || it == ":app" }
                .forEach { add("$module depends on $it; features never depend on each other or on :app") }
        module == TESTING -> Unit
        module.startsWith(":core:") -> {
            val allowed = coreModuleDependencies[module]
            if (allowed == null) {
                add("$module is not in the module graph: add it to build-logic/ModuleGraph.kt and docs/ARCHITECTURE.md")
            } else {
                (all - allowed).forEach { add("$module depends on $it, which docs/ARCHITECTURE.md does not allow") }
            }
        }
    }
}

/** Fails `check` when a module breaks the dependency rules (ADR 0010). */
@DisableCachingByDefault(because = "Compares a few strings; faster than a cache lookup")
internal abstract class ModuleGraphCheck : DefaultTask() {
    @get:Input abstract val modulePath: Property<String>
    @get:Input abstract val androidModule: Property<Boolean>
    @get:Input abstract val productionDependencies: SetProperty<String>
    @get:Input abstract val testDependencies: SetProperty<String>
    @get:Input abstract val externalGroups: SetProperty<String>

    @TaskAction
    fun verify() {
        val violations =
            moduleGraphViolations(
                module = modulePath.get(),
                isAndroid = androidModule.get(),
                productionDependencies = productionDependencies.get(),
                testDependencies = testDependencies.get(),
                externalGroups = externalGroups.get(),
            )
        if (violations.isNotEmpty()) {
            throw GradleException(violations.joinToString(separator = "\n", prefix = "Module graph:\n"))
        }
    }
}

private fun Configuration.isTest(): Boolean = name.contains("test", ignoreCase = true)

private fun Project.projectDependencies(test: Boolean): Set<String> =
    configurations
        .filter { it.isTest() == test }
        .flatMap { it.dependencies.withType(ProjectDependency::class.java) }
        .map { it.path }
        .toSet()

internal fun Project.registerModuleGraphCheck() {
    // Inside the task's configuration block `this` is the task, so read everything from the project explicitly.
    val project = this
    val check =
        tasks.register<ModuleGraphCheck>("checkModuleGraph") {
            description = "Fails when this module breaks the dependency rules in docs/ARCHITECTURE.md."
            modulePath.set(project.path)
            androidModule.set(
                project.provider {
                    project.pluginManager.hasPlugin("com.android.application") ||
                        project.pluginManager.hasPlugin("com.android.library")
                }
            )
            productionDependencies.set(project.provider { project.projectDependencies(test = false) })
            testDependencies.set(project.provider { project.projectDependencies(test = true) })
            externalGroups.set(
                project.provider {
                    project.configurations
                        .flatMap { it.dependencies.withType(ExternalModuleDependency::class.java) }
                        .mapNotNull { it.group }
                        .toSet()
                }
            )
        }
    tasks.matching { it.name == "check" }.configureEach { dependsOn(check) }
}
