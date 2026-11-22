import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.Directory
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

/** A composable as the Compose compiler's `*-composables.txt` report describes it. */
internal data class ReportedComposable(
    val name: String,
    val skippable: Boolean,
    val parameters: List<ReportedParameter>,
)

/** One parameter line of the report: `stable state: HomeUiState` or `unstable items: List<Foo>`. */
internal data class ReportedParameter(val name: String, val type: String, val stable: Boolean)

private val composableStart = Regex("""^(?:\S+ )*?fun ([\w.]+)\(""")
private val parameterLine = Regex("""^\s+(?:(stable|unstable|runtime|unused)\s+)?(\w+): ([^=]+?)(?:\s*=.*)?$""")

/**
 * Reads the report the Compose compiler writes: one block per composable, a `fun` line (starting with `restartable`,
 * `skippable` and so on) followed by one indented line per parameter.
 */
internal fun parseComposables(report: String): List<ReportedComposable> {
    val composables = mutableListOf<ReportedComposable>()
    var header: Pair<String, Boolean>? = null
    var parameters = mutableListOf<ReportedParameter>()
    fun finish() {
        header?.let { (name, skippable) -> composables += ReportedComposable(name, skippable, parameters) }
        header = null
        parameters = mutableListOf()
    }
    report.lineSequence().forEach { line ->
        val start = composableStart.find(line)
        if (start != null) {
            finish()
            header = start.groupValues[1] to line.substringBefore("fun ").split(' ').contains("skippable")
            if (line.trimEnd().endsWith(")")) finish()
            return@forEach
        }
        parameterLine.find(line)?.let { match ->
            val (kind, name, type) = match.destructured
            // A parameter the compiler prints with no stability word is one it could not prove stable.
            if (kind != "unused")
                parameters += ReportedParameter(name, type.trim(), stable = kind.isNotEmpty() && kind != "unstable")
        }
    }
    finish()
    return composables
}

/** A parameter whose type is named `...UiState` marks a screen-level composable. */
private fun ReportedComposable.isScreen() = parameters.any { it.type.substringBefore('<').endsWith("UiState") }

/**
 * What is wrong with the screen-level composables of [report]: each one must be skippable and take only stable
 * parameters, or a screen recomposes whenever its parent does (ADR 0010).
 */
internal fun screenStabilityViolations(report: String): List<String> = buildList {
    parseComposables(report)
        .filter { it.isScreen() }
        .forEach { screen ->
            if (!screen.skippable) add("${screen.name} is not skippable")
            screen.parameters
                .filterNot { it.stable }
                .forEach { add("${screen.name}: parameter ${it.name} (${it.type}) is unstable") }
        }
}

/** Fails `check` when a screen-level composable of a feature module is not skippable or has unstable parameters. */
@CacheableTask
internal abstract class ScreenStabilityCheck : DefaultTask() {
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val reports: ConfigurableFileCollection

    @get:OutputFile abstract val result: RegularFileProperty

    @TaskAction
    fun verify() {
        val files = reports.files.filter { it.name.endsWith("-composables.txt") }
        if (files.isEmpty()) throw GradleException("Screen stability: the Compose compiler wrote no report")
        val violations = files.flatMap { screenStabilityViolations(it.readText()) }
        result.get().asFile.writeText(violations.joinToString("\n").ifEmpty { "ok" })
        if (violations.isNotEmpty()) {
            throw GradleException(violations.joinToString(separator = "\n", prefix = "Screen stability:\n"))
        }
    }
}

internal fun Project.registerScreenStabilityCheck(reportsDirectory: Provider<Directory>) {
    val check =
        tasks.register<ScreenStabilityCheck>("checkScreenStability") {
            description = "Fails when a screen-level composable is not skippable or has unstable parameters."
            reports.from(reportsDirectory.map { it.asFileTree.matching { include("*-composables.txt") } })
            result.set(layout.buildDirectory.file("reports/screen-stability.txt"))
            dependsOn(tasks.matching { it.name == "compileDebugKotlin" })
        }
    tasks.matching { it.name == "check" }.configureEach { dependsOn(check) }
}
