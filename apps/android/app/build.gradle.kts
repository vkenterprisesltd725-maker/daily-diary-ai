plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.dailydiary.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dailydiary.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "1.2.6"

        buildConfigField("String", "API_BASE_URL", "\"https://api.vikalabs.in\"")
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", "\"669760015721-fillg5frtbamqt98te99r9j3hm6r768u.apps.googleusercontent.com\"")

        ndk {
            abiFilters += listOf("arm64-v8a")
        }
    }

    signingConfigs {
        create("ciSigning") {
            val ksFile = file("dailydiary-signing.p12")
            if (ksFile.exists()) {
                storeFile = ksFile
                storeType = "PKCS12"
                storePassword = System.getenv("ANDROID_KEYSTORE_PASS") ?: "VikaDiarySign2026!"
                keyAlias = System.getenv("ANDROID_KEY_ALIAS") ?: "dailydiary"
                keyPassword = System.getenv("ANDROID_KEY_PASS") ?: "VikaDiarySign2026!"
            }
        }
    }

    buildTypes {
        debug {
            val ksFile = file("dailydiary-signing.p12")
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("ciSigning")
            }
        }
        release {
            val ksFile = file("dailydiary-signing.p12")
            if (ksFile.exists()) {
                signingConfig = signingConfigs.getByName("ciSigning")
            }
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    assetPacks += listOf(":gemma_model_pack")

    androidResources {
        noCompress += listOf("litertlm", "task", "bin")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:ai"))
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.sqlcipher.android)
    implementation(libs.androidx.sqlite.ktx)

    implementation(libs.androidx.biometric)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.identity.googleid)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.work.runtime)
    implementation(libs.okhttp)
}
