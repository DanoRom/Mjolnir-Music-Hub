// Root build file for the Mjolnir Music Player (Kotlin Multiplatform).
// Targets Android (mobile) and the JVM desktop (Windows / macOS / Linux) from a
// single shared codebase built on Compose Multiplatform.
plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.composeCompiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
