// Copyright (c) Meta Platforms, Inc. and affiliates.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

// Muse Gadgets Test - adapted for Samsung Galaxy J8 Prime (Android 8.1/API 27)
// Plain Java on framework APIs, with no dependencies.
// Android Studio: open this directory (android/musegadgetstest) and run it.
// From command line: ./gradlew installDebug or ./build.sh install

import java.util.Properties

plugins {
    id("com.android.application") version "8.13.2"
}

val localProps = Properties().apply {
    val f = file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val libDir: String = System.getenv("LIB_DIR")
    ?: localProps.getProperty("musegadgetstest.libDir")
    ?: (findProperty("musegadgetstest.libDir") as String?)
    ?: "lib"

// An x264 library from before the UI streams lacks their JNI functions:
val x264So = file("$libDir/arm64-v8a/libmgx264.so")
if (x264So.exists()) {
    val text = String(x264So.readBytes(), Charsets.ISO_8859_1)
    for (f in listOf("openUi", "encodeQp", "reconI420", "rgbaConvert")) {
        if (!text.contains("Java_com_musegadgets_test_X264_$f")) {
            throw GradleException("$x264So is an older build without X264.$f: rebuild it with jni/build.sh")
        }
    }
}

// Also check 32-bit library if present
val x264So32 = file("$libDir/armeabi-v7a/libmgx264.so")
if (x264So32.exists()) {
    val text = String(x264So32.readBytes(), Charsets.ISO_8859_1)
    for (f in listOf("openUi", "encodeQp", "reconI420", "rgbaConvert")) {
        if (!text.contains("Java_com_musegadgets_test_X264_$f")) {
            throw GradleException("$x264So32 is an older build without X264.$f: rebuild it with jni/build.sh")
        }
    }
}

android {
    namespace = "com.musegadgets.test"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.musegadgets.test"
        minSdk = 27  // Android 8.1 Oreo - Samsung Galaxy J8 Prime
        targetSdk = 28  // Android 9 Pie
        versionCode = 1
        versionName = "0.1-j8prime"
        // Support both 32-bit (armeabi-v7a) and 64-bit (arm64-v8a)
        // J8 Prime Exynos 7870 is 64-bit capable but runs 32-bit Android
        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }
    }

    sourceSets["main"].apply {
        manifest.srcFile("AndroidManifest.xml")
        java.setSrcDirs(listOf("src"))
        res.setSrcDirs(listOf("res"))
        assets.setSrcDirs(listOf("assets"))
        jniLibs.setSrcDirs(listOf(libDir))
    }

    // Pre-encoded video in assets is read in place.
    androidResources { noCompress += listOf("mp4", "264", "ivf") }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    // Kotlin not used in main app, but if added:
    kotlinOptions {
        jvmTarget = "1.8"
    }

    buildTypes {
        release {
            // Sample app: signed with debug key so release build installs.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    lint {
        checkReleaseBuilds = false
        // Disable lint checks that fail on older API usage
        disable("NewApi", "UnusedResources", "ExtraTranslation")
    }

    // Packaging options for native libraries
    packagingOptions {
        jniLibs {
            useLegacyPackaging = true
        }
    }
}

// Dependencies - none for the main app (plain Java on framework APIs)
dependencies {
    // LC3 codec for BLE audio (optional, from local module)
    // implementation(project(":lc3-kotlin"))
}