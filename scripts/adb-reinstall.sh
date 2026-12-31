#!/usr/bin/env bash
set -euo pipefail

PACKAGE_NAME="com.wodgen.ultimate"
MAIN_ACTIVITY=".MainActivity"

if command -v adb >/dev/null 2>&1; then
    ADB="$(command -v adb)"
elif [ -n "${ANDROID_HOME:-}" ] && [ -x "${ANDROID_HOME}/platform-tools/adb" ]; then
    ADB="${ANDROID_HOME}/platform-tools/adb"
elif [ -n "${ANDROID_SDK_ROOT:-}" ] && [ -x "${ANDROID_SDK_ROOT}/platform-tools/adb" ]; then
    ADB="${ANDROID_SDK_ROOT}/platform-tools/adb"
else
    echo "Error: adb not found on PATH, ANDROID_HOME, or ANDROID_SDK_ROOT." >&2
    exit 1
fi

echo "Uninstalling existing app (if present)..."
"$ADB" uninstall "$PACKAGE_NAME" || true

echo "Building and installing debug APK..."
./gradlew installDebug

echo "Launching $PACKAGE_NAME..."
"$ADB" shell am start -n "$PACKAGE_NAME/$MAIN_ACTIVITY"
