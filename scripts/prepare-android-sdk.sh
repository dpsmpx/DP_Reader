#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?Android SDK missing}}"
test -d "$sdk"
if [[ -f "$sdk/platforms/android-36/android.jar" && -x "$sdk/build-tools/36.0.0/apksigner" ]]; then
  echo "Using preinstalled Android SDK 36"
else
  manager="$sdk/cmdline-tools/latest/bin/sdkmanager"
  if [[ ! -x "$manager" ]]; then
    manager="$(find "$sdk/cmdline-tools" -type f -path '*/bin/sdkmanager' | sort -V | tail -n 1)"
  fi
  test -x "$manager"
  # sdkmanager exits after reading answers; do not treat yes SIGPIPE as failure.
  set +o pipefail
  yes | "$manager" --sdk_root="$sdk" --licenses > /dev/null
  set -o pipefail
  "$manager" --sdk_root="$sdk" "platforms;android-36" "build-tools;36.0.0"
fi
test -f "$sdk/platforms/android-36/android.jar"
test -x "$sdk/build-tools/36.0.0/apksigner"
if [[ -n "${GITHUB_ENV:-}" ]]; then
  printf 'ANDROID_HOME=%s\nANDROID_SDK_ROOT=%s\n' "$sdk" "$sdk" >> "$GITHUB_ENV"
fi
