plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

val appVersion = "1.2.0"

android {
    namespace = "com.anarbastanov.adskipper"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.anarbastanov.adskipper"
        minSdk = 27
        targetSdk = 35

        // Follows the name, so that no release can forget to raise it: 1.2.3 becomes 10203.
        versionName = appVersion
        val (major, minor, patch) = appVersion.split('.').map(String::toInt)
        versionCode = major * 10000 + minor * 100 + patch

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    kotlinOptions {
        jvmTarget = "11"
    }

    lint {
        warningsAsErrors = true

        // Newer versions of the build tools need a newer Android Studio, so upgrades are done by hand.
        disable += setOf("AndroidGradlePluginVersion", "GradleDependency", "OldTargetApi")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.activity)
    implementation(libs.material)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
