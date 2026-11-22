// Applied after a JVM or Android convention: turns on the kotlinx.serialization compiler plugin. The runtime
// dependency stays in the module that uses it, so modules without JSON never see it.
plugins { id("org.jetbrains.kotlin.plugin.serialization") }
