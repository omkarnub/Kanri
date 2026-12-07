import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val signingProperties = Properties().apply {
    val keystoreFile = rootProject.file("keystore.properties")
    val localPropertiesFile = rootProject.file("local.properties")
    when {
        keystoreFile.exists() -> keystoreFile.inputStream().use { load(it) }
        localPropertiesFile.exists() -> localPropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.omkarnub.kanri"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.omkarnub.kanri"
        minSdk = 26
        targetSdk = 37
        versionCode = 88
        versionName = "1.7.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        androidResources {
            localeFilters += listOf("en")
        }
        ndk {
            // Keep 64/32-bit ARM devices and x86_64 emulators; omit legacy 32-bit x86 (-5.4 MB APK size)
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }
    }

    splits {
        abi {
            isEnable = providers.gradleProperty("enableAbiSplits")
                .map { it.equals("true", ignoreCase = true) }
                .getOrElse(false)
            reset()
            include("arm64-v8a", "armeabi-v7a", "x86_64")
            isUniversalApk = true
        }
    }

    signingConfigs {
        create("release") {
            val storeFilePath = signingProperties.getProperty("RELEASE_STORE_FILE")
                ?: signingProperties.getProperty("storeFile")
            if (storeFilePath != null) {
                val resolvedStore = rootProject.file(storeFilePath)
                if (resolvedStore.exists()) {
                    storeFile = resolvedStore
                    storePassword = signingProperties.getProperty("RELEASE_STORE_PASSWORD")
                        ?: signingProperties.getProperty("storePassword")
                    keyAlias = signingProperties.getProperty("RELEASE_KEY_ALIAS")
                        ?: signingProperties.getProperty("keyAlias")
                    keyPassword = signingProperties.getProperty("RELEASE_KEY_PASSWORD")
                        ?: signingProperties.getProperty("keyPassword")
                }
            }
        }
    }

    buildTypes {
        debug {
            isDebuggable = true
            isMinifyEnabled = false
            val releaseConfig = signingConfigs.getByName("release")
            if (releaseConfig.storeFile != null && releaseConfig.storeFile!!.exists()) {
                signingConfig = releaseConfig
            }
        }
        release {
            isDebuggable = false
            isProfileable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.findByName("release")
            if (releaseSigning?.storeFile?.exists() == true) {
                signingConfig = releaseSigning
            }
        }
        create("benchmark") {
            initWith(buildTypes.getByName("release"))
            val releaseSigning = signingConfigs.findByName("release")
            signingConfig = if (releaseSigning?.storeFile?.exists() == true) {
                releaseSigning
            } else {
                signingConfigs.getByName("debug")
            }
            matchingFallbacks += listOf("release")
            isDebuggable = false
            isProfileable = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += listOf(
                "DebugProbesKt.bin",
                "META-INF/*.version",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*"
            )
        }
    }
}

if (providers.gradleProperty("enableComposeReports").map { it.equals("true", ignoreCase = true) }.getOrElse(false)) {
    composeCompiler {
        reportsDestination = layout.buildDirectory.dir("compose_compiler")
        metricsDestination = layout.buildDirectory.dir("compose_compiler")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.fragment.ktx)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.sqlcipher)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.haze)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.json)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}