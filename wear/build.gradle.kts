plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.pulsedeck.wear"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        // Must match the phone app so the Data Layer pairs them.
        applicationId = "com.pulsedeck.app"
        minSdk = 30
        targetSdk = 36
        // Play needs a different versionCode for the watch build than for the phone build of the same release.
        versionCode = 1_000_000 + ((project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1)
        versionName = "0.1.0"
    }

    // Release signing comes from CI secrets (see docs/release.md); without them the release build is unsigned.
    val keystorePath = System.getenv("PULSEDECK_KEYSTORE")
    signingConfigs {
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = System.getenv("PULSEDECK_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("PULSEDECK_KEY_ALIAS")
                keyPassword = System.getenv("PULSEDECK_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            if (keystorePath != null) signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:wire"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.wear.compose.material)
    implementation(libs.wear.compose.foundation)
    implementation(libs.androidx.compose.material.icons)
    implementation(libs.play.services.wearable)
    implementation(libs.kotlinx.coroutines.play.services)
}
