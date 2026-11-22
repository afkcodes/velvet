import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.IgnoreEmptyDirectories
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register

/** Size limits from ENGINEERING_STANDARDS.md ("Clean") that detekt can't express. */
internal const val MAX_FILE_LINES = 400
internal const val MAX_COMPOSABLE_LINES = 80

private val functionStart =
    Regex("""^(\s*)(?:(?:public|internal|private|protected|override|inline)\s+)*fun\s+(?:<[^>]*>\s*)?(\w+)""")

/**
 * Length in lines of each `@Composable` function with a block body, from the `fun` line to its closing brace. Relies on
 * ktfmt's layout: the body is indented deeper than `fun`, and only `) {` of a wrapped signature and the closing `}` sit
 * at the indent of `fun`. Expression bodies are skipped.
 */
internal fun composableLengths(lines: List<String>): Map<String, Int> {
    val lengths = linkedMapOf<String, Int>()
    lines.forEachIndexed { index, line ->
        if (line.trim() != "@Composable") return@forEachIndexed
        val start = (index + 1 until lines.size).firstOrNull { !lines[it].trim().startsWith("@") }
        val match = start?.let { functionStart.find(lines[it]) } ?: return@forEachIndexed
        val end = closingBrace(lines, start, indent = match.groupValues[1].length) ?: return@forEachIndexed
        lengths[match.groupValues[2]] = end - start + 1
    }
    return lengths
}

/** Index of the brace that closes the function starting at [start], or null if it has an expression body. */
private fun closingBrace(lines: List<String>, start: Int, indent: Int): Int? {
    for (i in start + 1 until lines.size) {
        val line = lines[i]
        val column = line.indexOfFirst { !it.isWhitespace() }
        when {
            column == -1 || column > indent -> continue
            column < indent -> return null
            line.trim() == "}" -> return i
            !line.trim().startsWith(")") -> return null
        }
    }
    return null
}

/** Every file or composable in [files] that is over its limit, as readable messages. */
internal fun sourceLimitViolations(files: Map<String, List<String>>): List<String> = buildList {
    files.forEach { (path, lines) ->
        if (lines.size > MAX_FILE_LINES) add("$path has ${lines.size} lines (limit $MAX_FILE_LINES)")
        composableLengths(lines)
            .filterValues { it > MAX_COMPOSABLE_LINES }
            .forEach { (name, length) ->
                add("$path: composable $name has $length lines (limit $MAX_COMPOSABLE_LINES)")
            }
    }
}

/** Fails `check` when a Kotlin file or composable is over its size limit (ADR 0010). */
@CacheableTask
internal abstract class SourceLimitsCheck : DefaultTask() {
    @get:InputFiles
    @get:IgnoreEmptyDirectories
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val sources: ConfigurableFileCollection

    @get:Input abstract val projectDirectory: Property<String>

    @get:OutputFile abstract val report: RegularFileProperty

    @TaskAction
    fun verify() {
        val root = projectDirectory.get()
        val files = sources.files.associate { it.path.removePrefix("$root/") to it.readLines() }
        val violations = sourceLimitViolations(files)
        report.get().asFile.writeText(violations.joinToString("\n").ifEmpty { "ok" })
        if (violations.isNotEmpty()) {
            throw GradleException(violations.joinToString(separator = "\n", prefix = "Source limits:\n"))
        }
    }
}

internal fun Project.registerSourceLimitsCheck() {
    val check =
        tasks.register<SourceLimitsCheck>("checkSourceLimits") {
            description = "Fails when a Kotlin file or composable is longer than ENGINEERING_STANDARDS.md allows."
            sources.from(fileTree("src") { include("**/*.kt") })
            projectDirectory.set(layout.projectDirectory.asFile.path)
            report.set(layout.buildDirectory.file("reports/source-limits.txt"))
        }
    tasks.matching { it.name == "check" }.configureEach { dependsOn(check) }
}
