plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.mcrustlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mcrustlauncher"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1-alpha"

        ndk {
            abiFilters += "arm64-v8a"
        }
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
