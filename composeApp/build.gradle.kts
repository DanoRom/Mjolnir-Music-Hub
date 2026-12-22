import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

kotlin {
    // ---- Targets: Android mobile + JVM desktop (Windows/macOS/Linux) ----
    androidTarget {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    jvm("desktop") {
        @OptIn(ExperimentalKotlinGradlePluginApi::class)
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    sourceSets {
        val desktopMain by getting

        // -------- shared code: UI, DB schema, presets, domain --------
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(libs.androidx.lifecycle.viewmodel)
            implementation(libs.androidx.lifecycle.runtimeCompose)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)

            implementation(libs.ktor.client.core)
            implementation(libs.ktor.serialization.json)
        }

        // -------- Android-only backends --------
        androidMain.dependencies {
            implementation(libs.androidx.activityCompose)
            implementation(libs.androidx.media3.exoplayer)
            implementation(libs.androidx.media3.session)
            implementation(libs.ktor.client.okhttp)
        }

        // -------- Desktop (Windows) backends --------
        desktopMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation(libs.kotlinx.coroutines.swing)
            implementation(libs.ktor.client.cio)
            implementation(libs.jaudiotagger)   // tag reading on the JVM
            implementation(libs.mp3spi)
            implementation(libs.vorbisspi)
            implementation(libs.jflac)
        }

        val desktopTest by getting
        desktopTest.dependencies { implementation(kotlin("test-junit")) }
    }
}

android {
    namespace = "com.mjolnir.musicplayer"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.mjolnir.musicplayer"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // A fixed key, so a new test build installs over the previous one. This is
    // a throwaway debug key with a public password, not a release key.
    signingConfigs.getByName("debug") {
        storeFile = file("debug.p12")
        storeType = "pkcs12"
        storePassword = "android"
        keyAlias = "androiddebugkey"
        keyPassword = "android"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

// Room schema export + KSP for both platforms' generated DAOs.
room { schemaDirectory("$projectDir/schemas") }

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspDesktop", libs.room.compiler)

    add("androidTestImplementation", libs.androidx.uiTest)
    add("androidTestImplementation", libs.androidx.testRunner)
    add("androidTestImplementation", libs.androidx.testExt)
}

compose.desktop {
    application {
        mainClass = "com.mjolnir.musicplayer.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Dmg, TargetFormat.Deb)
            modules("java.desktop", "java.logging", "java.naming", "jdk.unsupported")
            packageName = "Mjolnir"
            packageVersion = "1.1.0"
            description = "Mjolnir - Audiophile Music Player"
            windows {
                shortcut = true
                menuGroup = "Mjolnir"
                // A stable UUID keeps Windows upgrades in place across versions.
                upgradeUuid = "7B1E2B00-FF28-00FF-0F1A-2E0A0A0B0000"
            }
        }
    }
}
