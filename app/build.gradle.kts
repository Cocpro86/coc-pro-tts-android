plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.cocpro.tts"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.cocpro.tts"
        minSdk = 26
        targetSdk = 35
        versionCode = 5
        versionName = "0.3.0-online-preview"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// Obtain this exact AAR from the official release, verified by CI before build.
dependencies {
    implementation(files("libs/sherpa-onnx-2.0.4.aar"))
}
