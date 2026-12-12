import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_11
    }
}
dependencies {
    implementation(project(":shared"))

    implementation(libs.androidx.activity.compose)

    implementation(libs.compose.uiToolingPreview)
    debugImplementation(libs.compose.uiTooling)
}

android {
    namespace = "com.example.musicpi"
    compileSdk {
        version = release(libs.versions.android.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
        }
    }

    defaultConfig {
        // The ID people install the app under. It must never change after a release: a new ID is a different app.
        // The Kotlin code keeps its package (namespace above); only this ID is visible.
        applicationId = "io.github.itcorner.musicpi"
        minSdk = libs.versions.android.minSdk.get().toInt()
        targetSdk = libs.versions.android.targetSdk.get().toInt()
        // Both are set in gradle.properties, which the shared code and the release workflow read as well.
        versionCode = providers.gradleProperty("musicpi.versionCode").get().toInt()
        versionName = providers.gradleProperty("musicpi.versionName").get()
    }
    signingConfigs {
        // The release key stays outside the repository. Set these four as environment variables (as the GitHub
        // workflow does) or in ~/.gradle/gradle.properties. Without them the release build is left unsigned.
        val keystore = releaseSetting("MUSICPI_KEYSTORE")
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = releaseSetting("MUSICPI_KEYSTORE_PASSWORD")
                keyAlias = releaseSetting("MUSICPI_KEY_ALIAS")
                keyPassword = releaseSetting("MUSICPI_KEY_PASSWORD")
            }
        }
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildTypes {
        debug {
            // So a debug build from Android Studio and an installed release can be on the same phone.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

/** A release signing setting from a Gradle property or, failing that, an environment variable of the same name. */
fun releaseSetting(name: String): String? =
    providers.gradleProperty(name).orElse(providers.environmentVariable(name)).orNull
