import com.android.build.api.dsl.CommonExtension
import org.jetbrains.kotlin.compose.compiler.gradle.ComposeCompilerGradlePluginExtension

// Applied after an Android convention: turns on Compose and aligns Compose versions with the BOM.
plugins { id("org.jetbrains.kotlin.plugin.compose") }

extensions.configure<CommonExtension> { buildFeatures.compose = true }

// Velvet's model types are immutable but live in modules the Compose compiler never sees
// (config/compose/stability.conf).
extensions.configure<ComposeCompilerGradlePluginExtension> {
    stabilityConfigurationFiles.add(isolated.rootProject.projectDirectory.file("config/compose/stability.conf"))
}

dependencies { "implementation"(platform(catalog.libraryOf("androidx-compose-bom"))) }
