#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
collect() {
    adb logcat -d -b crash > device-crash.txt || true
    adb logcat -d -s DPReaderQA:I '*:S' > device-metrics.txt || true
}
trap collect EXIT
adb install -t qa/app/build/outputs/apk/debug/app-debug.apk
adb install -t qa/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
runner=com.dpsmpx.dpreader.test/androidx.test.runner.AndroidJUnitRunner
recovery=com.dpsmpx.dpreader.ProcessRecoveryTest
adb shell am instrument -w -r -e notClass "$recovery" "$runner" | tee device-result.txt
adb exec-out run-as com.dpsmpx.dpreader cat files/reader-qa.png > reader-qa.png
grep -Eq '^OK \([1-9][0-9]* tests?\)' device-result.txt
test -s reader-qa.png
adb exec-out run-as com.dpsmpx.dpreader cat files/library-qa.png > library-qa.png
test -s library-qa.png
adb shell am instrument -w -r -e class "${recovery}#seed" -e recoveryPhase seed "$runner" | tee recovery-seed.txt
grep -Eq '^OK \(1 test\)' recovery-seed.txt
adb shell am force-stop com.dpsmpx.dpreader
adb shell am instrument -w -r -e class "${recovery}#verify" -e recoveryPhase verify "$runner" | tee recovery-verify.txt
grep -Eq '^OK \(1 test\)' recovery-verify.txt
adb logcat -d -s DPReaderQA:I '*:S' > device-metrics.txt
grep -q 'recovery-seed-ok pid=' device-metrics.txt
grep -q 'recovery-verify-ok pid=' device-metrics.txt
