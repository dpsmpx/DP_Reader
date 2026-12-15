#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK missing}}"
manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
if [[ ! -x "$manager" ]]; then
  manager="$(find "$sdk/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -n 1)"
fi
test -x "$manager"
if [[ ! -f "$sdk/platforms/android-36/android.jar" || ! -x "$sdk/build-tools/36.0.0/apksigner" ]]; then
  "$manager" --sdk_root="$sdk" "platforms;android-36" "build-tools;36.0.0"
fi
test -f "$sdk/platforms/android-36/android.jar"
test -x "$sdk/build-tools/36.0.0/apksigner"
