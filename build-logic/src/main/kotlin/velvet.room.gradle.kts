import androidx.room.gradle.RoomExtension

// Room with KSP (ADR 0006). The schema of every version is exported to `schemas/` and committed, so a migration can
// be checked against the exact previous schema.
plugins {
    id("com.google.devtools.ksp")
    id("androidx.room")
}

extensions.configure<RoomExtension> { schemaDirectory("$projectDir/schemas") }

dependencies {
    "implementation"(catalog.libraryOf("androidx-room-runtime"))
    "ksp"(catalog.libraryOf("androidx-room-compiler"))
}
