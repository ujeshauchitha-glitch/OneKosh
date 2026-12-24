plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "in.onekosh.app"
    compileSdk = 37
    defaultConfig {
        applicationId = "in.onekosh.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "2.0"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }     // every phone; the text reader has native code
    }
    buildTypes {
        debug { ndk { abiFilters += "x86_64" } }                      // and emulators
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

kotlin { jvmToolchain(25) ; compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.09.00")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.navigation:navigation-compose:2.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.9")
    // reads the text on photographed bills, on the phone (Tesseract, Apache 2.0)
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")

    // the same Tesseract engine for the laptop, so the tests read real pictures of bills
    testImplementation("junit:junit:4.13.2")
    val os = System.getProperty("os.name").lowercase(); val arm = System.getProperty("os.arch") in setOf("aarch64", "arm64")
    val pc = when { "win" in os -> "windows-x86_64"; "mac" in os -> if (arm) "macosx-arm64" else "macosx-x86_64"; else -> if (arm) "linux-arm64" else "linux-x86_64" }
    for (lib in listOf("javacpp:1.5.14", "leptonica:1.87.0-1.5.14", "tesseract:5.5.3-1.5.14")) {
        testImplementation("org.bytedeco:$lib")
        testRuntimeOnly("org.bytedeco:$lib:$pc")
    }
}
