#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail
for name in KEYSTORE_BASE64 KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "::error::Missing required signing secret: $name"
    exit 1
  fi
done
umask 077
export DP_RELEASE_KEYSTORE="$(mktemp "${RUNNER_TEMP:-/tmp}/dpreader.XXXXXXXX")"
trap 'rm -f -- "$DP_RELEASE_KEYSTORE"' EXIT
printf '%s' "$KEYSTORE_BASE64" | base64 --decode > "$DP_RELEASE_KEYSTORE"
unset KEYSTORE_BASE64
test -s "$DP_RELEASE_KEYSTORE"
# Derive expected fingerprint from the actual configured certificate, not APK metadata.
expected="$(keytool -exportcert -keystore "$DP_RELEASE_KEYSTORE" -alias "$KEY_ALIAS" -storepass:env KEYSTORE_PASSWORD | sha256sum | cut -d' ' -f1)"
bash scripts/gradle-ci.sh --no-daemon :app:auditReleaseRuntime :app:assembleRelease
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:?SDK missing}}"
apk=app/build/outputs/apk/release/app-release.apk
test -s "$apk"
mkdir -p dist
"$sdk/build-tools/36.0.0/apksigner" verify --verbose --print-certs "$apk" > dist/signature.txt
actual="$(sed -n 's/^Signer #1 certificate SHA-256 digest: //p' dist/signature.txt | tr '[:upper:]' '[:lower:]')"
[[ "$actual" == "$expected" ]] || { echo "::error::APK certificate differs from owner keystore"; exit 1; }
cp "$apk" dist/dp-reader.apk
cp app/build/reports/dependencies/release-runtime.txt dist/release-runtime.txt
unzip -p "$apk" assets/licenses/NOTICE.txt > dist/NOTICE.txt
cmp app/src/main/assets/licenses/NOTICE.txt dist/NOTICE.txt
"$sdk/build-tools/36.0.0/aapt" dump badging "$apk" > dist/apk-badging.txt
(cd dist && sha256sum dp-reader.apk > dp-reader.apk.sha256)
printf '%s\n' "${GITHUB_SHA:-local}" > dist/source-sha.txt
