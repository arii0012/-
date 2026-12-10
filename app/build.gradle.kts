plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.codewall"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.codewall"
        minSdk = 26
        targetSdk = 34
        versionCode = 74
        versionName = "6.9.3-themes-fix"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    applicationVariants.all {
        outputs.all {
            try {
                javaClass.getMethod("setOutputFileName", String::class.java).invoke(this, "poipaper.apk")
            } catch (_: Exception) { }
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    // Selfie segmentation on-device (не нужен API-ключ)
    implementation("com.google.mlkit:segmentation-selfie:16.0.0-beta6")
}
