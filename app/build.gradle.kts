plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.shopping.list"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.shopping.list"
        minSdk = 26
        targetSdk = 36
        // CI passes -PciBuild=<run number> so every published APK has a higher versionCode,
        // which is what the in-app updater compares.
        val ciBuild = (project.findProperty("ciBuild") as String?)?.toIntOrNull()
        versionCode = if (ciBuild != null) 100 + ciBuild else 3
        versionName = if (ciBuild != null) "1.3.$ciBuild" else "1.3-dev"
    }

    // A permanent key lets each new APK install over the previous one (needed by the updater).
    // CI writes it from the KEYSTORE_BASE64 / KEYSTORE_PASSWORD repository secrets.
    val releaseKey = rootProject.file("release.jks")
    val keyPassword = System.getenv("KEYSTORE_PASSWORD")
    signingConfigs {
        if (releaseKey.exists() && !keyPassword.isNullOrEmpty()) {
            create("release") {
                storeFile = releaseKey
                storePassword = keyPassword
                keyAlias = System.getenv("KEY_ALIAS") ?: "shopping"
                this.keyPassword = keyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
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

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.06.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
}
