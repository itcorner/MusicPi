import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinSerialization)
    alias(libs.plugins.androidMultiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.aboutLibraries)
}

// The app's version (gradle.properties) as Kotlin constants, so Android and iOS show the same text. iOS keeps its own
// numeric MARKETING_VERSION for the App Store; people see this one.
val appVersionName = providers.gradleProperty("musicpi.versionName")
val appVersionCode = providers.gradleProperty("musicpi.versionCode")
val generateAppVersion by tasks.registering {
    val name = appVersionName
    val code = appVersionCode
    val output = layout.buildDirectory.dir("generated/appVersion")
    inputs.property("name", name)
    inputs.property("code", code)
    outputs.dir(output)
    doLast {
        val file = output.get().file("com/example/musicpi/AppVersion.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.example.musicpi
            |
            |/** Generated from gradle.properties by the shared module's build. */
            |internal object AppVersion {
            |    const val NAME = "${name.get()}"
            |    const val CODE = ${code.get().toInt()}
            |}
            |""".trimMargin(),
        )
    }
}

kotlin {
    listOf(
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }
    android {
        namespace = "com.example.musicpi.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions {
            jvmTarget = JvmTarget.JVM_11
        }
        androidResources {
            enable = true
        }
        withHostTest {
            isIncludeAndroidResources = true
        }
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
    }
    sourceSets {
        commonMain {
            kotlin.srcDir(generateAppVersion)
        }
        androidMain.dependencies {
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.compose.uiTooling)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.androidx.biometric)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.ui)
            implementation(libs.compose.components.resources)
            implementation(libs.compose.uiToolingPreview)
            implementation(libs.androidx.lifecycle.viewmodelCompose)
            implementation(libs.androidx.lifecycle.runtimeCompose)
            implementation(libs.androidx.datastore.preferences)
            implementation(libs.androidx.navigationevent.compose)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.okio)
            implementation(libs.reorderable)
            implementation(libs.aboutlibraries.core)
            implementation(libs.aboutlibraries.compose.m3)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
        getByName("androidDeviceTest").dependencies {
            implementation(libs.androidx.testRunner)
        }
    }
}

dependencies {
    androidRuntimeClasspath(libs.compose.uiTooling)
}

// The licenses of everything the app ships, shown under Settings → About. Refresh the list after changing
// dependencies with `./gradlew :shared:exportLibraryDefinitions` and commit it; what Gradle cannot see (the libraries
// Skia brings into the iOS app, icons copied into the resources) is described in config/aboutlibraries.
aboutLibraries {
    collect {
        configPath = file("../config/aboutlibraries")
        // Tells which target links each library, so iOS-only libraries are listed on iOS only.
        includeTargets = true
    }
    export {
        outputFile = file("src/commonMain/composeResources/files/aboutlibraries.json")
        excludeFields.addAll("funding")
        prettyPrint = true
    }
    library {
        mergePlatformArtifacts = true
    }
}
