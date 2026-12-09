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

    // Permanent key, kept in the repository (by choice) so every new APK installs over the
    // previous one – the in-app updater depends on that.
    signingConfigs {
        create("release") {
            storeFile = rootProject.file("keystore/release.jks")
            storePassword = "shoppinglist"
            keyAlias = "shopping"
            keyPassword = "shoppinglist"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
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
