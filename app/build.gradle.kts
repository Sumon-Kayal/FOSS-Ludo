plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sumon.fofssludo"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sumon.fofssludo"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0-dev"
        // Filter native libraries when an ABI is requested. Kotlin bytecode is ABI-neutral.
        val targetAbi = providers.gradleProperty("targetAbi").orElse("universal").get()
        require(targetAbi in setOf("universal", "armeabi-v7a", "arm64-v8a", "x86", "x86_64")) {
            "Unsupported Android ABI: $targetAbi"
        }
        if (targetAbi != "universal") {
            ndk { abiFilters.add(targetAbi) }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.1")
    implementation("com.caverock:androidsvg-aar:1.4")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
