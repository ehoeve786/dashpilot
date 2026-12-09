import org.gradle.internal.os.OperatingSystem

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

android {
    namespace = "com.softwiredtech.dashpilot"
    compileSdk {
        version = release(36)
    }

    defaultConfig {
        applicationId = "com.softwiredtech.dashpilot"
        minSdk = 29
        targetSdk = 36
        versionCode = 21
        versionName = "0.11.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

    }

    signingConfigs {
        getByName("debug") {
            // CI points this at the key from the DEBUG_KEYSTORE_BASE64 secret, the same as the local
            // ~/.android/debug.keystore, so any debug build installs as an update of another.
            System.getenv("DEBUG_KEYSTORE")?.let { storeFile = file(it) }
        }
    }

    testBuildType = "emulator"
    // The emulator build is the debug app unminified: same Firebase config (src/emulator, a copy of src/debug's) and resources.
    sourceSets.maybeCreate("emulator").res.srcDir("src/debug/res")

    buildTypes {
        debug {
            // Installs beside the Play Store app instead of replacing it
            applicationIdSuffix = ".debug"
            // Daily-driver build: optimized like release, so the dashboards don't run interpreted.
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Emulator tests only (CI emulator-tests job): the debug build is minified, and a test APK can't link
        // against R8-renamed Kotlin and AndroidX classes. Same package and key as debug, not shrunk.
        create("emulator") {
            initWith(getByName("debug"))
            isDebuggable = true
            isMinifyEnabled = false
            isShrinkResources = false
            matchingFallbacks += listOf("debug")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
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
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

val syncDashApps by tasks.registering(Exec::class) {
    description = "Sync dash-apps into Android assets"

    val scriptPath = rootProject.projectDir.resolve("../scripts/sync-to-android.sh").absolutePath

    if (OperatingSystem.current().isWindows) {
        val repoRoot = rootProject.projectDir.resolve("..").absolutePath.replace('\\', '/')
        val repoRootWsl = if (repoRoot.length >= 2 && repoRoot[1] == ':') {
            "/mnt/${repoRoot[0].lowercaseChar()}${repoRoot.substring(2)}"
        } else {
            repoRoot
        }
        commandLine(
            "wsl",
            "--cd",
            repoRootWsl,
            "bash",
            "./scripts/sync-to-android.sh"
        )
    } else {
        commandLine("bash", scriptPath)
    }
}

tasks.named("preBuild") {
    dependsOn(syncDashApps)
}

dependencies {
    implementation(project(":bridge"))
    implementation("app.rive:rive-android:11.17.0")
    implementation("androidx.startup:startup-runtime:1.1.1")
    implementation("androidx.webkit:webkit:1.12.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.google.android.gms:play-services-location:21.3.0")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(platform("com.google.firebase:firebase-bom:34.16.0"))
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-crashlytics")
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    "emulatorImplementation"(libs.androidx.compose.ui.test.manifest)
}
