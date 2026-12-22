plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.example.radioswitcher"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.example.radioswitcher"
        minSdk = 26
        targetSdk = 34
        versionCode = 7
        versionName = "1.5.1"
    }
    androidResources { localeFilters += listOf("en") }
    signingConfigs {
        val ks = rootProject.file("release.keystore")
        val storePwd = System.getenv("KEYSTORE_PASSWORD")
        val aliasEnv = System.getenv("KEY_ALIAS")
        val keyPwd = System.getenv("KEY_PASSWORD")
        if (ks.exists() && !storePwd.isNullOrBlank() &&
            !aliasEnv.isNullOrBlank() && !keyPwd.isNullOrBlank()) {
            create("release") {
                storeFile = ks
                storePassword = storePwd
                keyAlias = aliasEnv
                keyPassword = keyPwd
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
        debug { isMinifyEnabled = false }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
