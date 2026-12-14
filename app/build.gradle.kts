
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Valores privados fornecidos pelo ambiente de compilação; nunca gravados no repositório.
fun String.asBuildConfigString(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""
val autoLoginEnabled = System.getenv("NEON_AUTO_LOGIN")?.equals("true", ignoreCase = true) ?: false
val autoServer = System.getenv("NEON_AUTO_SERVER").orEmpty()
val autoUsername = System.getenv("NEON_AUTO_USERNAME").orEmpty()
val autoPassword = System.getenv("NEON_AUTO_PASSWORD").orEmpty()
android {
    namespace = "br.com.streamingtv"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.com.streamingtv"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("boolean", "AUTO_LOGIN_ENABLED", autoLoginEnabled.toString())
        buildConfigField("String", "AUTO_SERVER", autoServer.asBuildConfigString())
        buildConfigField("String", "AUTO_USERNAME", autoUsername.asBuildConfigString())
        buildConfigField("String", "AUTO_PASSWORD", autoPassword.asBuildConfigString())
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

dependencies {
    // Player nativo para HLS, MPEG-TS e vídeos VOD.
    implementation("androidx.media3:media3-exoplayer:1.6.1")
    implementation("androidx.media3:media3-ui:1.6.1")
}
