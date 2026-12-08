plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.dailydiary.admin"
    compileSdk = 35

    signingConfigs {
        create("ciSigning") {
            val ksFile = rootProject.file("app/dailydiary-signing.p12")
            if (ksFile.exists()) {
                storeFile = ksFile
                storeType = "PKCS12"
                storePassword = System.getenv("ANDROID_KEYSTORE_PASS") ?: ""
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "dailydiary"
                keyPassword = System.getenv("ANDROID_KEY_PASS") ?: ""
            }
        }
    }

    defaultConfig {
        applicationId = "com.dailydiary.admin"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "1.2.4"
        buildConfigField("String", "API_BASE_URL", "\"https://api.vikalabs.in\"")
    }

    buildTypes {
        debug {
            val ksFile = rootProject.file("app/dailydiary-signing.p12")
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("ciSigning")
            }
        }
        release {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation(platform("androidx.compose:compose-bom:2025.04.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.animation:animation")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
