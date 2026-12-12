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
        versionCode = 2
        versionName = "1.1"
    }
}
