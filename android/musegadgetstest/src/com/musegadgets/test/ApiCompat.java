/*
 * Copyright (c) Meta Platforms, Inc. and affiliates.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.musegadgets.test;

import android.os.Build;

/**
 * Compatibility helpers for running on Android 8.1 (API 27) through modern versions.
 * Centralizes API version checks to avoid scattered Build.VERSION.SDK_INT comparisons.
 */
public final class ApiCompat {
    private ApiCompat() {}

    /** Android 8.1 Oreo (API 27) - J8 Prime baseline */
    public static final int OREO_MR1 = 27;

    /** Android 9 Pie (API 28) */
    public static final int PIE = 28;

    /** Android 10 (API 29) - FOREGROUND_SERVICE_MEDIA_PROJECTION, BiometricPrompt */
    public static final int Q = 29;

    /** Android 11 (API 30) - One-time permissions, scoped storage */
    public static final int R = 30;

    /** Android 12 (API 31) - BLUETOOTH_SCAN, BLUETOOTH_CONNECT, nearby devices */
    public static final int S = 31;

    /** Android 12L (API 32) */
    public static final int S_V2 = 32;

    /** Android 13 (API 33) - POST_NOTIFICATIONS, Photo picker */
    public static final int TIRAMISU = 33;

    /** Android 14 (API 34) - Credential Manager, Screen capture config */
    public static final int UPSIDE_DOWN_CAKE = 34;

    /** Android 15 (API 35) - View frame rate categories */
    public static final int VANILLA_ICE_CREAM = 35;

    /** Current device API level */
    public static final int SDK_INT = Build.VERSION.SDK_INT;

    /** True if running on Android 8.1 (API 27) or higher */
    public static boolean isAtLeastOreoMr1() {
        return SDK_INT >= OREO_MR1;
    }

    /** True if running on Android 9 (API 28) or higher */
    public static boolean isAtLeastPie() {
        return SDK_INT >= PIE;
    }

    /** True if running on Android 10 (API 29) or higher */
    public static boolean isAtLeastQ() {
        return SDK_INT >= Q;
    }

    /** True if running on Android 11 (API 30) or higher */
    public static boolean isAtLeastR() {
        return SDK_INT >= R;
    }

    /** True if running on Android 12 (API 31) or higher */
    public static boolean isAtLeastS() {
        return SDK_INT >= S;
    }

    /** True if running on Android 13 (API 33) or higher */
    public static boolean isAtLeastTiramisu() {
        return SDK_INT >= TIRAMISU;
    }

    /** True if running on Android 14 (API 34) or higher */
    public static boolean isAtLeastUpsideDownCake() {
        return SDK_INT >= UPSIDE_DOWN_CAKE;
    }

    /** True if running on Android 15 (API 35) or higher */
    public static boolean isAtLeastVanillaIceCream() {
        return SDK_INT >= VANILLA_ICE_CREAM;
    }

    /** Check if BLE permissions (BLUETOOTH_SCAN, BLUETOOTH_CONNECT) are needed */
    public static boolean needsBlePermissions() {
        return SDK_INT >= S;
    }

    /** Check if legacy Bluetooth permissions (BLUETOOTH, BLUETOOTH_ADMIN) are needed */
    public static boolean needsLegacyBluetoothPermissions() {
        return SDK_INT < S;
    }

    /** Check if FOREGROUND_SERVICE_MEDIA_PROJECTION is available */
    public static boolean hasMediaProjectionForegroundService() {
        return SDK_INT >= Q;
    }

    /** Check if POST_NOTIFICATIONS permission is needed */
    public static boolean needsPostNotificationsPermission() {
        return SDK_INT >= TIRAMISU;
    }

    /** Check if MediaProjectionConfig for default display is available (API 34+) */
    public static boolean hasMediaProjectionConfig() {
        return SDK_INT >= UPSIDE_DOWN_CAKE;
    }

    /** Check if View frame rate categories are available (API 35+) */
    public static boolean hasViewFrameRateCategories() {
        return SDK_INT >= VANILLA_ICE_CREAM;
    }

    /** Check if setDecorFitsSystemWindows is available (API 30+) */
    public static boolean hasDecorFitsSystemWindows() {
        return SDK_INT >= R;
    }

    /** Check if Activity.setTaskDescription is available (API 28+) */
    public static boolean hasTaskDescription() {
        return SDK_INT >= PIE;
    }

    /** Safe way to call setDecorFitsSystemWindows */
    public static void setDecorFitsSystemWindows(android.view.Window window, boolean fits) {
        if (hasDecorFitsSystemWindows()) {
            window.setDecorFitsSystemWindows(fits);
        }
    }

    /** Safe way to set status bar color (API 21+) */
    public static void setStatusBarColor(android.view.Window window, int color) {
        if (SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.setStatusBarColor(color);
        }
    }

    /** Safe way to set navigation bar color (API 21+) */
    public static void setNavigationBarColor(android.view.Window window, int color) {
        if (SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.setNavigationBarColor(color);
        }
    }
}