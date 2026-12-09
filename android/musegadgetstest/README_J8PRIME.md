# Muse Gadgets Test - Samsung Galaxy J8 Prime (SM-G610F) Adaptation

This document describes the adaptations made to run Muse Gadgets Test on the Samsung Galaxy J8 Prime (Android 8.1 Oreo / API 27, upgradable to Android 9 Pie / API 28).

## Device Specifications

| Specification | Value |
|---------------|-------|
| Model | SM-G610F (J8 Prime) |
| Android Version | 8.1 Oreo (API 27) → 9 Pie (API 28) |
| Processor | Exynos 7870 Octa-core 1.6 GHz (64-bit capable, runs 32-bit Android) |
| RAM | 3 GB / 4 GB |
| Storage | 32 GB / 64 GB |
| Display | 720 × 1480 px |
| Bluetooth | 4.2 (no BLE 5.0, no 2M PHY) |
| Wi-Fi | 802.11 b/g/n |
| Camera | 16 MP rear, 16 MP front |

## Key Adaptations

### 1. API Level Changes

| Setting | Original | Adapted |
|---------|----------|---------|
| `minSdk` | 33 (Android 13) | **27 (Android 8.1)** |
| `targetSdk` | 34 (Android 14) | **28 (Android 9)** |
| `compileSdk` | 36 | 34 (unchanged, builds against newer SDK) |
| Java Version | 17 | **1.8** |
| Kotlin JVM Target | 17 | **1.8** |
| d8 `--min-api` | 33 | **27** |
| aapt2 `--min-sdk-version` | 33 | **27** |

### 2. Architecture Support

- **Added `armeabi-v7a` (32-bit)** - J8 Prime runs 32-bit Android despite 64-bit CPU
- **Kept `arm64-v8a` (64-bit)** - For newer devices and future-proofing
- Native libraries (x264, libvpx, LC3) must be built for both architectures

### 3. Conditional Permissions

| Feature | API 27-28 (J8 Prime) | API 29+ | API 31+ | API 33+ |
|---------|---------------------|---------|---------|---------|
| Camera | ✅ `CAMERA` | ✅ | ✅ | ✅ |
| Audio | ✅ `RECORD_AUDIO` | ✅ | ✅ | ✅ |
| Wi-Fi | ✅ Standard perms | ✅ | ✅ | ✅ |
| **BLE Scan/Connect** | ✅ `BLUETOOTH`, `BLUETOOTH_ADMIN` | ✅ Legacy | ✅ `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT` | ✅ |
| **Foreground Service** | ✅ `FOREGROUND_SERVICE` | ✅ | ✅ | ✅ |
| **Media Projection FG** | ❌ Not available | ✅ `FOREGROUND_SERVICE_MEDIA_PROJECTION` | ✅ | ✅ |
| **Notifications** | ❌ Implicit | ❌ Implicit | ❌ Implicit | ✅ `POST_NOTIFICATIONS` |

### 4. Feature Availability on J8 Prime

| Feature | Status | Notes |
|---------|--------|-------|
| **Wi-Fi Video Streaming** | ✅ Full support | Camera2 API (API 21+), MediaCodec (API 16+) |
| **BLE Video Streaming** | ⚠️ Limited | Bluetooth 4.2 only (no 2M PHY), lower throughput |
| **BLE Audio (SBC/LC3)** | ⚠️ Limited | SBC only, LC3 may be too slow on 32-bit |
| **Screen Mirroring** | ⚠️ Partial | MediaProjection (API 21+) works, but no `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION` (API 29+) |
| **Touch Back (Accessibility)** | ✅ Full support | AccessibilityService (API 4+) |
| **HID (Bluetooth Touchscreen)** | ⚠️ Limited | Bluetooth 4.2 HID support |
| **x264 Software Encoding** | ⚠️ Slow | 32-bit ARM, no NEON optimizations in 32-bit build |
| **VP8 Software Encoding** | ⚠️ Slow | Same as x264 |
| **Hardware H.264 Encoding** | ✅ Best option | Use `--es sw hw` (default) |

### 5. Code Changes

#### New Files
- `ApiCompat.java` - Centralized API version checks and safe API calls

#### Modified Files
- `build.gradle.kts` - minSdk 27, targetSdk 28, Java 8, dual architecture
- `AndroidManifest.xml` - Conditional permissions with `tools:targetApi`
- `build.sh` - min-api 27, Java 8, dual architecture native libs
- `MainActivity.java` - Uses `ApiCompat` for window flags, dynamic permission lists
- `GadgetLink.java` - Dynamic BLE permissions based on API level
- `UiSession.java` - Conditional MediaProjectionConfig (API 34+), View frame rate (API 35+)
- `UiCaptureService.java` - Conditional foreground service type
- `lc3-kotlin/build.gradle.kts` - JVM target 1.8

## Building for J8 Prime

### Prerequisites
- Android SDK with platform `android-28` and build-tools
- NDK with `armeabi-v7a` and `arm64-v8a` support
- JDK 8 or later (for compilation targeting Java 8)

### Using Gradle (Android Studio)
```bash
cd android/musegadgetstest
./gradlew installDebug
```

### Using Build Script (No Gradle)
```bash
cd android/musegadgetstest
# Set LIB_DIR if you have prebuilt native libraries for both architectures
# LIB_DIR=/path/to/libs ./build.sh install
./build.sh install
```

### Building Native Libraries (x264, libvpx)
The JNI build scripts need to target both architectures:

```bash
# For x264 (arm64-v8a)
NDK=/path/to/ndk X264_SRC=/path/to/x264 OUT_LIB=/path/to/out ./jni/build.sh

# For x264 (armeabi-v7a) - modify build.sh to target armv7-a
NDK=/path/to/ndk X264_SRC=/path/to/x264 OUT_LIB=/path/to/out ./jni/build.sh armeabi-v7a

# Same for libvpx
NDK=/path/to/ndk VPX_SRC=/path/to/libvpx OUT_LIB=/path/to/out ./jni/build_vpx.sh
```

## Running on J8 Prime

### Installation
```bash
adb install -r MuseGadgetsTest.apk
```

### Permissions (granted automatically by build.sh install)
```bash
# Camera and Audio (always required)
adb shell pm grant com.musegadgets.test android.permission.CAMERA
adb shell pm grant com.musegadgets.test android.permission.RECORD_AUDIO

# BLE (API 31+ uses new perms, API 27-30 uses legacy)
adb shell pm grant com.musegadgets.test android.permission.BLUETOOTH
adb shell pm grant com.musegadgets.test android.permission.BLUETOOTH_ADMIN
```

### Launching
```bash
# Basic launch - finds first gadget on Wi-Fi
adb shell am start -n com.musegadgets.test/.MainActivity

# Connect to specific gadget by name
adb shell am start -n com.musegadgets.test/.MainActivity --es target "MuseGadget"

# Connect by IP (no mDNS)
adb shell am start -n com.musegadgets.test/.MainActivity --es host 192.168.1.20

# Use BLE instead of Wi-Fi
adb shell am start -n com.musegadgets.test/.MainActivity --es link ble

# Auto-start streaming
adb shell am start -n com.musegadgets.test/.MainActivity --ez auto true

# Use hardware encoder (recommended for J8 Prime)
adb shell am start -n com.musegadgets.test/.MainActivity --es sw hw
```

## Performance Considerations for J8 Prime

### Recommended Settings
1. **Use hardware encoder** (`--es sw hw`) - x264/VP8 software encoding is very slow on 32-bit ARM
2. **Lower bitrate** - Start with 300-450 kbps for camera, 450 kbps for clips
3. **240px picture size** - Default for round 466px panels, less CPU/bandwidth
4. **30 fps** - Default, reduce to 24 if needed (`--ei fps 24`)
5. **Single band** - `--ez nobands true` (default for small gadgets)
6. **Adaptive bitrate** - Enabled by default, helps with Wi-Fi fluctuations

### Expected Performance
| Scenario | Expected FPS | Latency (capture→shown) |
|----------|--------------|------------------------|
| Wi-Fi, 240px, HW H.264, 450 kbps | 30 | ~100-150 ms |
| Wi-Fi, 240px, HW H.264, 300 kbps | 30 | ~100-150 ms |
| BLE, 240px, HW H.264 | 10-15 | ~300-500 ms |
| Screen Mirror (Wi-Fi) | 15-30 | ~150-200 ms |

## Limitations on J8 Prime

1. **No 2M PHY** - Bluetooth 4.2 only supports 1M PHY, reducing BLE throughput by ~50%
2. **No `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`** - Screen mirroring uses legacy foreground service; may be killed under memory pressure
3. **No `POST_NOTIFICATIONS`** - Notifications show without permission on API < 33
4. **32-bit only** - Native libraries must be `armeabi-v7a`; 64-bit `arm64-v8a` won't load
5. **Slower CPU** - Exynos 7870 is ~3x slower than modern mid-range; software encoding impractical
6. **Limited RAM** - 3GB/4GB; avoid running other heavy apps during streaming

## Troubleshooting

### App Crashes on Start
- Check `minSdk` in APK: `aapt dump badging MuseGadgetsTest.apk | grep sdkVersion`
- Verify native libraries: `unzip -l MuseGadgetsTest.apk | grep lib/`

### BLE Not Working
- Ensure Bluetooth is enabled and location permission granted (Android 8.1 requires location for BLE scan)
- Check logcat: `adb logcat -s MuseCam`

### Screen Mirroring Fails
- MediaProjection requires user consent each time (system dialog)
- On API 27-28, foreground service may be killed; keep app in foreground

### Poor Video Quality
- Reduce bitrate (`--ei kbps 300`)
- Ensure good Wi-Fi signal (2.4 GHz recommended for range)
- Check gadget's decode stats in app (tap preview for detailed stats)

## Files Changed Summary

```
android/musegadgetstest/
├── build.gradle.kts           # minSdk 27, targetSdk 28, Java 8, dual arch
├── AndroidManifest.xml        # Conditional permissions
├── build.sh                   # min-api 27, Java 8, dual arch native libs
├── gradle.properties          # Unchanged
├── settings.gradle.kts        # Unchanged
├── README_J8PRIME.md          # This file
└── src/com/musegadgets/test/
    ├── ApiCompat.java         # NEW: API compatibility helpers
    ├── MainActivity.java      # Dynamic permissions, ApiCompat usage
    ├── GadgetLink.java        # Dynamic BLE permissions
    ├── UiSession.java         # Conditional MediaProjectionConfig, frame rate
    ├── UiCaptureService.java  # Conditional foreground service type
    └── [other files unchanged]
```

## License

Same as parent project: Apache License 2.0. See `LICENSE` in repository root.