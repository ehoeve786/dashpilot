#!/usr/bin/env bash
# Runs the instrumented tests on the CI emulator (android-build.yml, emulator-tests job) and keeps logcat for the
# failure artifact. Run from dashpilot-android/ with the emulator up.
set -u
mkdir -p app/build/emulator
adb logcat -c || true
adb logcat -v threadtime > app/build/emulator/logcat.txt 2>&1 &
logcat=$!
./gradlew connectedDebugAndroidTest
status=$?
kill "$logcat" 2>/dev/null || true
exit "$status"
