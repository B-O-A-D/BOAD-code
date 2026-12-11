plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ba.protector"
    compileSdk = 36

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.ba.protector"
        minSdk = 23
        targetSdk = 36
        versionCode = providers.gradleProperty("boadVersionCode").map { it.toInt() }.getOrElse(2)
        versionName = providers.gradleProperty("boadVersionName").getOrElse("0.0.2")
        buildConfigField("boolean", "DEVICE_ADMIN_PILOT", "false")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        create("pilot") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
        }
        create("adminPilot") {
            initWith(getByName("pilot"))
            applicationIdSuffix = ".adminpilot"
            buildConfigField("boolean", "DEVICE_ADMIN_PILOT", "true")
        }
    }

dependencies {
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
}

kotlin {
    jvmToolchain(17)
}
