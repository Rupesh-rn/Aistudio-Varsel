import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.ksp)
}

val versionPropsFile = rootProject.file("version.properties")
val versionProps = Properties().apply {
    require(versionPropsFile.exists()) {
        "Missing central version.properties at ${versionPropsFile.absolutePath}"
    }
    versionPropsFile.inputStream().use { load(it) }
}

val versionMajor = versionProps.getProperty("VERSION_MAJOR")?.trim()?.toIntOrNull()
    ?: error("VERSION_MAJOR must be a valid integer in version.properties")
val versionMinor = versionProps.getProperty("VERSION_MINOR")?.trim()?.toIntOrNull()
    ?: error("VERSION_MINOR must be a valid integer in version.properties")
val versionPatch = versionProps.getProperty("VERSION_PATCH")?.trim()?.toIntOrNull()
    ?: error("VERSION_PATCH must be a valid integer in version.properties")

require(versionMajor >= 1) { "VERSION_MAJOR must be >= 1 (was $versionMajor)" }
require(versionMinor in 0..99) { "VERSION_MINOR must be in 0..99 (was $versionMinor)" }
require(versionPatch in 0..99) { "VERSION_PATCH must be in 0..99 (was $versionPatch)" }

val computedVersionCode = versionMajor * 10000 + versionMinor * 100 + versionPatch
val computedVersionName = "$versionMajor.$versionMinor.$versionPatch"

require(computedVersionCode > 6) {
    "computedVersionCode ($computedVersionCode) must remain strictly > legacy versionCode 6 for in-place updates"
}

android {
    namespace = "com.varsel.expensetracker"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.varsel.expensetracker"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    /*
     * -------------------------------------------------------------------------
     * RELEASE SIGNING
     *
     * The release keystore is supplied by GitHub Actions through environment
     * variables. The actual keystore file is created temporarily on the
     * GitHub Actions runner and is NEVER committed to the repository.
     *
     * Environment variables expected:
     *
     * VARSEL_KEYSTORE_FILE
     * VARSEL_KEYSTORE_PASSWORD
     * VARSEL_KEY_ALIAS
     * VARSEL_KEY_PASSWORD
     *
     * This allows Gradle to sign BOTH:
     *   - APK
     *   - AAB
     *
     * directly during assembleRelease / bundleRelease.
     * -------------------------------------------------------------------------
     */

    val keystoreFile = System.getenv("VARSEL_KEYSTORE_FILE")
    val keystorePassword = System.getenv("VARSEL_KEYSTORE_PASSWORD")
    val keyAlias = System.getenv("VARSEL_KEY_ALIAS")
    val keyPassword = System.getenv("VARSEL_KEY_PASSWORD")
    val hasReleaseSigning = !keystoreFile.isNullOrBlank() &&
            !keystorePassword.isNullOrBlank() &&
            !keyAlias.isNullOrBlank() &&
            !keyPassword.isNullOrBlank() &&
            file(keystoreFile).exists()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreFile!!)
                storePassword = keystorePassword
                this.keyAlias = keyAlias
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false

            /*
             * Release builds produced by CI will be signed by release signing config
             * when environment variables and keystore are present.
             */
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                signingConfig = signingConfigs.getByName("debug")
            }

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        debug {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    sourceSets {
        getByName("test").assets.directories.add("$projectDir/schemas")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi"
        )
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    // AndroidX Core & Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.biometric)

    // Jetpack Compose (BOM Managed)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.bundles.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // Offline Encrypted Local Database (Room)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Offline PDF Extraction
    implementation(libs.pdfbox.android)

    // Dependency Injection
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    // Testing
    testImplementation(libs.junit)
    testImplementation("org.json:json:20231013")
    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.robolectric)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // SQLCipher for encrypted Room DB
    implementation(libs.androidx.sqlite)
    implementation(libs.sqlcipher.android)

    // Navigation & Hilt Integration for Compose
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)

    // Compose Material Icons Extended
    implementation("androidx.compose.material:material-icons-extended")
}
