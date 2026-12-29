import java.util.Properties
import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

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

@CacheableTask
abstract class GenerateFastlaneChangelogsTask : DefaultTask() {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val changelogsDir: DirectoryProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val outDir = outputDir.get().asFile
        if (outDir.exists()) outDir.deleteRecursively()
        val pkgDir = outDir.resolve("com/varsel/expensetracker/util/launch")
        pkgDir.mkdirs()

        val sourceDir = changelogsDir.orNull?.asFile
        val files = sourceDir
            ?.takeIf { it.exists() }
            ?.listFiles { file ->
                file.isFile &&
                    file.extension.equals("txt", ignoreCase = true) &&
                    file.nameWithoutExtension.toIntOrNull() != null
            }
            ?.sortedByDescending { it.nameWithoutExtension.toInt() }
            .orEmpty()

        val builder = StringBuilder()
        builder.appendLine("package com.varsel.expensetracker.util.launch")
        builder.appendLine()
        builder.appendLine("// Auto-generated from fastlane/metadata/android/en-US/changelogs/*.txt")
        builder.appendLine("// Do not edit manually; update the Fastlane changelog files instead.")
        builder.appendLine("internal object GeneratedFastlaneChangelogs {")
        builder.appendLine("    val entries: Map<Int, String> = linkedMapOf(")
        files.forEachIndexed { index, file ->
            val versionCode = file.nameWithoutExtension.toInt()
            val rawText = file.readText(Charsets.UTF_8)
            val escaped = rawText
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("$", "\\$")
                .replace("\r\n", "\\n")
                .replace("\r", "\\n")
                .replace("\n", "\\n")
            val suffix = if (index < files.lastIndex) "," else ""
            builder.appendLine("        $versionCode to \"$escaped\"$suffix")
        }
        builder.appendLine("    )")
        builder.appendLine("}")

        pkgDir.resolve("GeneratedFastlaneChangelogs.kt").writeText(builder.toString(), Charsets.UTF_8)
    }
}

val fastlaneChangelogsDir = rootProject.layout.projectDirectory.dir("fastlane/metadata/android/en-US/changelogs")

androidComponents {
    onVariants { variant ->
        val taskName = "generate${variant.name.replaceFirstChar { it.uppercaseChar() }}FastlaneChangelogs"
        val taskProvider = tasks.register<GenerateFastlaneChangelogsTask>(taskName) {
            if (fastlaneChangelogsDir.asFile.exists()) {
                changelogsDir.set(fastlaneChangelogsDir)
            }
            outputDir.set(layout.buildDirectory.dir("generated/source/changelogs/${variant.name}"))
        }
        variant.sources.kotlin?.addGeneratedSourceDirectory(
            taskProvider,
            GenerateFastlaneChangelogsTask::outputDir
        )
    }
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
