#!/usr/bin/env bash
# Runs the instrumented tests on the CI emulator (android-build.yml, emulator-tests job) and keeps logcat for the
# failure artifact. Run from dashpilot-android/ with the emulator up. An optional argument names the attempt
# (the CI retry passes "retry") so the first attempt's logcat is kept beside the retry's.
set -u
mkdir -p app/build/emulator
adb logcat -c || true
adb logcat -v threadtime > "app/build/emulator/logcat${1:+-$1}.txt" 2>&1 &
logcat=$!
# A test that hangs fails after 3 min instead of stalling the job; the runner logs each test start/end in logcat.
./gradlew connectedEmulatorAndroidTest -Pandroid.testInstrumentationRunnerArguments.timeout_msec=180000
status=$?
kill "$logcat" 2>/dev/null || true
exit "$status"
