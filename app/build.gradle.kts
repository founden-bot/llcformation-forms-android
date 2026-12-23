plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val storeFilePath: String? = System.getenv("UPLOAD_KEYSTORE")

android {
    namespace = "cc.llcformation.forms"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "cc.llcformation.forms"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
        versionName = "1.0"
    }
    signingConfigs {
        if (storeFilePath != null) create("upload") {
            storeFile = file(storeFilePath)
            storePassword = System.getenv("UPLOAD_PASSWORD")
            keyAlias = System.getenv("UPLOAD_ALIAS") ?: "upload"
            keyPassword = System.getenv("UPLOAD_PASSWORD")
            storeType = "PKCS12"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("upload") ?: signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.core:core-ktx:1.20.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    implementation("androidx.browser:browser:1.10.0")
    implementation("com.google.android.play:review-ktx:2.0.2")
}
