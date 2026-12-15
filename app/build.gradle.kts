
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "br.com.streamingtv"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.streamingtv"
        minSdk = 23
        targetSdk = 35
        versionCode = 26
        versionName = "2.4"
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

