plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// رقم النسخة بيتحدد من GitHub Actions (من الـ tag زي v1.0.3) أو بيبقى 1 وإنت بتجرب من Android Studio
val vCode = (System.getenv("APP_VERSION_CODE") ?: "1").toInt()
val vName = System.getenv("APP_VERSION_NAME") ?: "1.0.0-dev"

android {
    namespace = "com.fabrictex.hr"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.fabrictex.hr"
        minSdk = 24
        targetSdk = 35
        versionCode = vCode
        versionName = vName
        // لينك السيستم وريبو التحديثات
        buildConfigField("String", "APP_URL", "\"https://fabrictex-hr.ftntexx-recruitment.workers.dev/?app=1\"")
        buildConfigField("String", "UPDATE_REPO", "\"${System.getenv("UPDATE_REPO") ?: "ftntexx-ops/fabrictex-hr-app"}\"")
    }

    signingConfigs {
        create("release") {
            val ks = System.getenv("KEYSTORE_FILE")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (System.getenv("KEYSTORE_FILE") != null) signingConfig = signingConfigs.getByName("release")
        }
    }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.swiperefreshlayout:swiperefreshlayout:1.1.0")
    implementation("androidx.webkit:webkit:1.12.1")
}
