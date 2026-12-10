plugins { id("com.android.application") version "8.13.2" }

android {
    namespace = "com.musegadgets.j8"
    compileSdk = 36
    ndkVersion = "26.2.11394342"
    defaultConfig {
        applicationId = "com.musegadgets.j8"
        minSdk = 27
        targetSdk = 28
        versionCode = 2
        versionName = "0.2-pairing-name"
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }
    externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
}
