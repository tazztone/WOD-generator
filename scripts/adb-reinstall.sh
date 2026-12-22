#!/bin/bash
set -e

PACKAGE_NAME="com.wodgen.ultimate"
MAIN_ACTIVITY=".MainActivity"
ADB=$(command -v adb || echo "/home/tazztone/Android/Sdk/platform-tools/adb")

echo "Uninstalling existing app (if present)..."
$ADB uninstall "$PACKAGE_NAME" || true

echo "Building and installing debug APK..."
./gradlew installDebug

echo "Launching $PACKAGE_NAME..."
$ADB shell am start -n "$PACKAGE_NAME/$MAIN_ACTIVITY"
