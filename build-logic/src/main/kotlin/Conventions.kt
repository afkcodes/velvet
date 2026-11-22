import com.android.build.api.dsl.CommonExtension
import com.android.build.api.dsl.Lint
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinProjectExtension
import org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile

/** Line width for ktfmt, detekt and .editorconfig. */
internal const val MAX_LINE_WIDTH = 120

internal val Project.catalog: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.versionOf(name: String): String = findVersion(name).get().requiredVersion

internal fun VersionCatalog.libraryOf(name: String): Provider<MinimalExternalModuleDependency> = findLibrary(name).get()

/** SDK levels and Java version shared by every Android module. */
internal fun CommonExtension.configureAndroid(project: Project) {
    compileSdk {
        version =
            release(project.catalog.versionOf("android-compileSdk").toInt()) {
                minorApiLevel = project.catalog.versionOf("android-compileSdkMinor").toInt()
            }
    }
    defaultConfig.minSdk = project.catalog.versionOf("android-minSdk").toInt()
    compileOptions.sourceCompatibility = JavaVersion.VERSION_17
    compileOptions.targetCompatibility = JavaVersion.VERSION_17
    lint.configureLint()
}

/** Lint findings fail the build (ADR 0010). */
internal fun Lint.configureLint() {
    warningsAsErrors = true
    abortOnError = true
    // Versions move in the deliberate monthly update pass (ENGINEERING_STANDARDS.md); these checks would
    // otherwise break the build whenever an upstream release appears.
    disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
}

/** Kotlin warnings are errors; core modules declare their public API explicitly (ADR 0010). */
internal fun Project.configureKotlin() {
    tasks.withType<KotlinJvmCompile>().configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
            allWarningsAsErrors.set(true)
        }
    }
    if (path.startsWith(":core:")) {
        extensions.configure<KotlinProjectExtension> { explicitApi() }
    }
}
