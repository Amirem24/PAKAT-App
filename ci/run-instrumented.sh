#!/usr/bin/env bash
# Instrumented suite driver for CI (called by the android-emulator-runner step).
#
# The two classes run separately: a crash in one must not hide the other's
# result. Test XML and the crash logcat are printed into the job log because
# artifact uploads are quota-blocked on this account.
set +e

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.PreRoleGateTest
PRE=$?

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.PostRoleDiagnosticsTest
POST=$?

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.EncryptedDbSpikeTest
SPIKE=$?

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.FtsIndexTest
FTS=$?

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.RulePackTest
PACK=$?

./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.AiCoreInstallerTest
CORE=$?

# Runs last: its key-loss case destroys the Keystore wrapping key.
./gradlew :app:connectedDebugAndroidTest --no-daemon \
  -Pandroid.testInstrumentationRunnerArguments.class=com.pakat.app.DbFailureMatrixTest
MATRIX=$?

echo "===== TEST XML RESULTS ====="
find app/build/outputs/androidTest-results -name '*.xml' -exec cat {} \; || true
echo "===== LOGCAT: FATAL EXCEPTION ====="
adb logcat -d | grep -A 30 'FATAL EXCEPTION' | tail -150 || true

# Performance baseline signal (spec 04 M1 item 10; docs/perf/BASELINE.md):
# cold-start TotalTime on the CI emulator. Informational only — shared-runner
# numbers are noisy; the §16.1 budgets are device budgets, and the binding
# baseline arrives with Macrobenchmark later in M1.
echo "===== PERF: COLD START (informational, CI emulator) ====="
adb shell am force-stop com.pakat.app || true
adb shell am start -W -n com.pakat.app/.MainActivity 2>&1 | head -15 || true

if [ "$PRE" -ne 0 ] || [ "$POST" -ne 0 ] || [ "$SPIKE" -ne 0 ] || [ "$FTS" -ne 0 ] || [ "$PACK" -ne 0 ] || [ "$CORE" -ne 0 ] || [ "$MATRIX" -ne 0 ]; then
  exit 1
fi
