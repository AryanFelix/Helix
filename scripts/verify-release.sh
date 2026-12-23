#!/usr/bin/env bash
# The same verification runs before upload and after downloading the published ZIP.
set -euo pipefail
: "${HELIX_CERT_SHA256:?Missing certificate pin}"
: "${HELIX_VERSION_CODE:?Missing expected version}"
[[ "$HELIX_VERSION_CODE" =~ ^[1-9][0-9]*$ && "$HELIX_CERT_SHA256" =~ ^[0-9a-f]{64}$ ]]
tools="$ANDROID_HOME/build-tools/35.0.0"
cd "$1"
shopt -s dotglob nullglob
files=(*)
[[ "${#files[@]}" == 2 && -f helix.apk && -f helix.apk.sha256 && ! -L helix.apk && ! -L helix.apk.sha256 ]]
sha256sum helix.apk | cmp - helix.apk.sha256
cert=$("$tools/apksigner" verify --print-certs helix.apk | awk '/certificate SHA-256 digest:/ {print $NF}')
[[ "$cert" == "$HELIX_CERT_SHA256" ]] || { echo 'Unexpected signing certificate' >&2; exit 1; }
manifest=$("$tools/aapt" dump badging helix.apk)
[[ "$manifest" == "package: name='dev.helix' versionCode='$HELIX_VERSION_CODE' "* ]]
[[ "$manifest" != *application-debuggable* ]]
echo "Verified dev.helix version $HELIX_VERSION_CODE certificate SHA-256 $cert"
sha256sum helix.apk
