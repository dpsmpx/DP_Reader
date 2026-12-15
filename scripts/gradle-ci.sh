#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
# Adapted from DP Launcher scripts/gradle-ci.sh: retry only dependency rate
# limits during configuration, never failed build/test tasks.
set -euo pipefail
log="$(mktemp)"
trap 'rm -f -- "$log"' EXIT
repo_args=()
if [[ "${DP_CENTRAL_MIRROR:-false}" == true ]]; then
  repo_args+=(-Pdp.centralMirror=true)
fi
for attempt in 1 2 3; do
  if ./gradlew --console=plain "${repo_args[@]}" "$@" 2>&1 | tee "$log"; then
    exit 0
  else
    codes=("${PIPESTATUS[@]}")
  fi
  if (( codes[1] != 0 )); then exit "${codes[1]}"; fi
  rc="${codes[0]}"
  if (( attempt == 3 )) || grep -Eq '^> Task ' "$log" ||
      ! grep -Eq 'A problem occurred configuring (root project|project)' "$log" ||
      ! grep -Fq 'Could not resolve all artifacts for configuration' "$log" ||
      ! grep -Eq "https://(repo\.maven\.apache\.org|maven-central\.storage-download\.googleapis\.com)/maven2/[^']+'.*Received status code 429" "$log"; then
    exit "$rc"
  fi
  delay=30
  if (( attempt == 2 )); then delay=90; fi
  echo "::warning::Dependency repository HTTP 429 before task execution; retry $((attempt+1))/3 after ${delay}s"
  sleep "$delay"
done
