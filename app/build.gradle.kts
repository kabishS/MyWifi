import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProps = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun escapeBuildConfigString(value: String): String {
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

val sharedWifiPassword = escapeBuildConfigString(
    localProps.getProperty("WIFI_SHARED_PASSWORD", "")
)
val ourNetPassword = escapeBuildConfigString(
    localProps.getProperty("WIFI_PASSWORD_OUR_NET", sharedWifiPassword)
)
val vprStorePassword = escapeBuildConfigString(
    localProps.getProperty("WIFI_PASSWORD_VPR_STORE", sharedWifiPassword)
)

android {
    namespace = "com.easycontrol.grandma"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.easycontrol.grandma"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "SSID_ROOM_1", "\"OUR NET\"")
        buildConfigField("String", "SSID_ROOM_2", "\"VPR STORE\"")
        buildConfigField("String", "WIFI_PASSWORD_ROOM_1", "\"$ourNetPassword\"")
        buildConfigField("String", "WIFI_PASSWORD_ROOM_2", "\"$vprStorePassword\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
}
