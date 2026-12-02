plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

val ciVersion = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "dev.yehia.nothing.health"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.yehiaseyam.concept.health"
        minSdk = 31
        targetSdk = 35
        versionCode = ciVersion
        versionName = "0.1.$ciVersion"
    }

    // A public demo key (password "android", like Android's debug key) so every CI build
    // installs over the previous one. Not a secret, not for store publishing.
    signingConfigs {
        create("concept") {
            storeFile = rootProject.file("keystore/concept-demo.jks")
            storePassword = "android"
            keyAlias = "concept"
            keyPassword = "android"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("concept")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

dependencies {
    implementation(project(":core:design"))
    implementation(libs.health.connect)
}
