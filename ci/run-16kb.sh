#!/usr/bin/env bash
# 16 KB page-size runtime proof (spec 04 M1 exit criterion, owed from
# ADR-0004 / M0 criterion 3): on a 16 KB-page emulator image, the app must
# install and the encrypted DB must open healthy and close cleanly.
# The EncryptedDbSpikeTest is exactly that open/verify/close path.
set -e

PAGE_SIZE=$(adb shell getconf PAGE_SIZE | tr -d '\r')
echo "Emulator PAGE_SIZE=$PAGE_SIZE"
if [ "$PAGE_SIZE" != "16384" ]; then
  echo "ERROR: expected a 16 KB-page image (PAGE_SIZE 16384), got $PAGE_SIZE"
  exit 1
fi

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.EncryptedDbSpikeTest

echo "===== TEST XML RESULTS ====="
find app/build/outputs/androidTest-results -name '*.xml' -exec cat {} \; || true
echo "16 KB runtime proof: OK"
