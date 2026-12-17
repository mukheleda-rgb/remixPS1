plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.kapt")
}
val optimizedSplits = providers.gradleProperty("phoneSplits").map(String::toBoolean).orElse(false)
val includeEmulatorAbi = providers.gradleProperty("smokeAbi").map(String::toBoolean).orElse(false)
val keyPath = providers.environmentVariable("KEYSTORE_PATH").orNull?.takeIf(String::isNotBlank)
val signingPassword = providers.environmentVariable("KEYSTORE_PASSWORD").orNull?.takeIf(String::isNotBlank)
val signingAlias = providers.environmentVariable("KEY_ALIAS").orNull?.takeIf(String::isNotBlank)
val aliasPassword = providers.environmentVariable("KEY_PASSWORD").orNull?.takeIf(String::isNotBlank)
val signing = listOf(keyPath, signingPassword, signingAlias, aliasPassword)
val canSign = signing.all { it != null }
require(canSign || signing.all { it == null }) { "Supply all four signing values, or omit them for QA." }

android {
    namespace = "com.mokhalad.ps1engineer"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.mokhalad.ps1engineer"
        minSdk = 26
        targetSdk = 35
        versionCode = 48
        versionName = "0.31.1"
    }
    buildFeatures { compose = true }
    splits {
        abi {
            isEnable = optimizedSplits.get()
            reset()
            include("arm64-v8a", "armeabi-v7a")
            if (includeEmulatorAbi.get()) include("x86_64")
            isUniversalApk = false
        }
    }
    signingConfigs {
        if (canSign) create("release") {
            storeFile = file(requireNotNull(keyPath)).also { require(it.isFile) { "Missing release key file." } }
            storePassword = requireNotNull(signingPassword)
            keyAlias = requireNotNull(signingAlias)
            keyPassword = requireNotNull(aliasPassword)
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (canSign) signingConfig = signingConfigs.getByName("release")
        }
        create("qa") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
androidComponents {
    beforeVariants(selector().withBuildType("release")) { variant -> variant.enable = canSign }
}

dependencies {
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    kapt("androidx.room:room-compiler:2.6.1")
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
