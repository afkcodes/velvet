import com.android.build.api.dsl.CommonExtension

// Applied after an Android convention: turns on Compose and aligns Compose versions with the BOM.
plugins { id("org.jetbrains.kotlin.plugin.compose") }

extensions.configure<CommonExtension> { buildFeatures.compose = true }

dependencies { "implementation"(platform(catalog.libraryOf("androidx-compose-bom"))) }
