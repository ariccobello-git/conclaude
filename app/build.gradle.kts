plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

// CI passes the release tag (or the short commit) with -PappVersion and the run number with -PappCode,
// so each build installs over the previous one and shows its release on the opening screen.
val appCode: Int = (project.findProperty("appCode") as String?)?.toIntOrNull() ?: 1
val appVersion: String = (project.findProperty("appVersion") as String?)?.takeIf { it.isNotBlank() } ?: "dev"

android {
    namespace = "dev.red74.conclaude"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.red74.conclaude"
        minSdk = 26
        targetSdk = 35
        versionCode = appCode
        versionName = "0.3.0"
        buildConfigField("String", "BUILD_LABEL", "\"$appVersion\"")
    }

    // Test builds only: this key is public (it is in the repository) and signs nothing but test APKs.
    // Before the final release the app moves to its own private key, as Prism Player did.
    signingConfigs {
        getByName("debug") {
            storeFile = file("conclaude-test.p12")
            storeType = "pkcs12"
            storePassword = "conclaudetest"
            keyAlias = "conclaude"
            keyPassword = "conclaudetest"
        }
    }

    buildTypes {
        // The published test APK is the debug build, made non-debuggable so nobody with a cable can read
        // the app's private files (sessions, PIN hashes).
        debug {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.webkit)
    implementation(libs.androidx.lifecycle.compose)
    // Compiles Compose ahead of time on the stick from the libraries' baseline profiles: smooth from the first use.
    implementation(libs.androidx.profileinstaller)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.tv.material)
    implementation(libs.zxing.core)
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
}
