#!/usr/bin/env bash
# Dedicated, disposable Actions emulator only. No connected personal devices.
set -euo pipefail
trap 'echo "::error::Upgrade harness failed at line $LINENO (exit $?)"' ERR
export PATH="$ANDROID_HOME/platform-tools:$PATH"
[[ "${GITHUB_ACTIONS:-}" == true && -c /dev/kvm ]]
export ANDROID_SERIAL=emulator-5554
image='system-images;android-35;google_apis;x86_64'
"$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" --install emulator "$image" >/dev/null
echo no | "$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager" create avd --name clean --package "$image"
"$ANDROID_HOME/emulator/emulator" -avd clean -port 5554 -no-window -no-audio -no-snapshot -gpu swiftshader -no-boot-anim > "$RUNNER_TEMP/emulator.log" 2>&1 &
trap 'adb emu kill || true' EXIT
apk=app/build/outputs/apk/debug/app-debug.apk
cp "$apk" "$RUNNER_TEMP/current.apk"
JAVA_HOME="$JAVA_HOME_17_X64" ./gradlew :app:assembleDebug -PhelixVersionCode=7
signer() {
  "$ANDROID_HOME/build-tools/35.0.0/apksigner" verify --print-certs "$1" | awk '/certificate SHA-256 digest:/ {print $NF}'
}
before=$(signer "$apk")
after=$(signer "$RUNNER_TEMP/current.apk")
[[ -n "$before" && "$before" == "$after" ]]
timeout 120 adb wait-for-device
until [[ "$(adb shell getprop sys.boot_completed | tr -d '\r')" == 1 ]]; do sleep 2; done
adb install "$apk"
adb shell am start -W -n dev.helix/.MainActivity
sleep 6
adb shell am force-stop dev.helix
adb exec-out run-as dev.helix cat databases/dashboard.db > "$RUNNER_TEMP/before.db"
python3 - <<'PY'
import sqlite3, os
with sqlite3.connect(os.environ['RUNNER_TEMP']+'/before.db') as db:
    db.execute("INSERT OR REPLACE INTO results VALUES('SKIN','COMPLETE')")
PY
adb shell -T 'run-as dev.helix sh -c "cat > databases/dashboard.db"' < "$RUNNER_TEMP/before.db"
adb install -r "$RUNNER_TEMP/current.apk"
adb shell am start -W -n dev.helix/.MainActivity
sleep 6
adb shell pidof dev.helix >/dev/null
adb exec-out run-as dev.helix cat databases/dashboard.db > "$RUNNER_TEMP/after.db"
python3 - <<'PY'
import sqlite3, os
with sqlite3.connect(os.environ['RUNNER_TEMP']+'/after.db') as db:
    assert db.execute("SELECT state FROM results WHERE metric='SKIN'").fetchone()==('COMPLETE',)
PY
echo 'Synthetic SQLite state survived signed in-place upgrade.'
