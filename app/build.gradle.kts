plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.sumon.fossludo"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.sumon.fossludo"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "1.3-alpha"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
    // Use the backend's Java AndroidGL20 binding with our own EGL host; no native loader.
    implementation("com.badlogicgames.gdx:gdx:1.14.2")
    implementation("com.badlogicgames.gdx:gdx-backend-android:1.14.2") {
        // AndroidGL20 calls platform GLES20 directly; the unused AndroidApplication
        // and keyboard/insets integration depend on Core 1.17 (compileSdk 36).
        exclude(group = "androidx.core", module = "core")
    }
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test:core:1.6.1")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}
