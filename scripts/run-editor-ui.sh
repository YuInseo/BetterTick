#!/usr/bin/env bash
set +e
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell mkdir -p /data/local/tmp/editor-ui
adb shell settings put secure show_ime_with_hard_keyboard 1
# The keyboard app on a fresh emulator can still be starting when the tests
# begin; then no keyboard ever appears. Wait for a default IME and select it.
ime=""
for _ in $(seq 1 45); do
  ime=$(adb shell settings get secure default_input_method | tr -d '\r')
  if [ -n "$ime" ] && [ "$ime" != "null" ] && adb shell ime list -s | tr -d '\r' | grep -qx "$ime"; then break; fi
  sleep 2
done
echo "default IME: ${ime:-none}"
adb shell ime list -s
if [ -n "$ime" ] && [ "$ime" != "null" ]; then
  adb shell ime enable "$ime"
  adb shell ime set "$ime"
fi
undo_args=()
if [ "${BT_UNDO_FIRESTORE:-}" = 1 ]; then
  undo_args+=("-Pandroid.testInstrumentationRunnerArguments.undoFirestore=true")
fi
./gradlew connectedDebugAndroidTest "${undo_args[@]}" -Pandroid.testInstrumentationRunnerArguments.class=com.bettertick.ui.screens.tasks.components.EditorImeRegressionTest,com.bettertick.HomeLayoutTest,com.bettertick.update.HotUpdateRegressionTest --build-cache --console=plain
ui_result=$?
mkdir -p app/build/reports/ui-regression
# Diagnostic only: emulator frame timing varies with host load.
adb logcat -d -s BTScroll:I '*:S' | tee app/build/reports/ui-regression/scroll-frames.txt
if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  { echo '### Vertical scroll sample (debug emulator)'; echo '```';
    grep 'frames=' app/build/reports/ui-regression/scroll-frames.txt || true; echo '```';
  } >> "$GITHUB_STEP_SUMMARY"
fi
adb pull /data/local/tmp/editor-ui/. app/build/reports/ui-regression/ || true
python3 scripts/emit-ui-snapshots.py
exit "$ui_result"
