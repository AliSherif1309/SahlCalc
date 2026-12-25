plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Release signing comes from environment variables or GitHub Actions secrets (never stored in this repo).
val keystorePath: String? = System.getenv("KEYSTORE_FILE")
val keystorePass: String? = System.getenv("KEYSTORE_PASS")

android {
    namespace = "com.sahl.calc"
    buildFeatures { buildConfig = true }
    compileSdk = 35

    defaultConfig {
        applicationId = "com.sahl.calc"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.1.1"
    }

    signingConfigs {
        if (!keystorePath.isNullOrBlank() && !keystorePass.isNullOrBlank()) {
            create("sahl") {
                storeFile = file(keystorePath)
                storePassword = keystorePass
                keyAlias = "sahl"
                keyPassword = keystorePass
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            if (!keystorePath.isNullOrBlank() && !keystorePass.isNullOrBlank()) {
                signingConfig = signingConfigs.getByName("sahl")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.all {
            it.testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }

    lint {
        disable += setOf("GradleDependency", "OldTargetApi", "NewerVersionAvailable", "AndroidGradlePluginVersion")
        abortOnError = true
    }
}

// Zero third-party runtime dependencies: 100% pure platform Kotlin + Android Views/JDK.
dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

// Pinned SahlTV packaged Thmanyah fonts are staged at build time; installed app stays 100% offline.
val thmanyahAssets = layout.buildDirectory.dir("generated/thmanyah/assets")
val prepareThmanyah = tasks.register<Exec>("prepareThmanyah") {
    workingDir(rootProject.projectDir)
    commandLine(
        if (System.getProperty("os.name").lowercase().contains("windows")) "python" else "python3",
        "tools/prepare_thmanyah.py",
        "--output",
        thmanyahAssets.get().asFile.absolutePath,
    )
    inputs.file(rootProject.file("tools/prepare_thmanyah.py"))
    outputs.files(listOf("r", "m", "b").map { thmanyahAssets.get().file("thmanyah/$it.bin") })
}
android.sourceSets.getByName("main").assets.srcDir(thmanyahAssets)
tasks.matching { it.name == "preBuild" || it.name.matches(Regex("merge.*Assets")) }.configureEach {
    dependsOn(prepareThmanyah)
}
