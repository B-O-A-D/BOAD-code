plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    val nativeVpn = providers.gradleProperty("boadNativeVpn").orNull == "true"
    namespace = "com.ba.protector"
    compileSdk = 36
    buildFeatures.buildConfig = true

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.ba.protector"
        minSdk = if (nativeVpn) 33 else 23
        targetSdk = 36
        versionCode = providers.gradleProperty("boadVersionCode").map { it.toInt() }.getOrElse(2)
        versionName = providers.gradleProperty("boadVersionName").getOrElse("0.0.2")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "NATIVE_VPN_PILOT", nativeVpn.toString())
        manifestPlaceholders["localVpnEnabled"] = (!nativeVpn).toString()
        manifestPlaceholders["appLabel"] = if (nativeVpn) "@string/native_vpn_title" else "@string/app_name"
        if (nativeVpn) applicationIdSuffix = ".native"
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
