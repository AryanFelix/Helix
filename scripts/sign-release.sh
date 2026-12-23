#!/usr/bin/env bash
# Only run on a trusted build. Never pass key material as arguments.
set -euo pipefail
set +x
: "${HELIX_KEYSTORE_B64:?Missing protected HELIX_KEYSTORE_B64}"
: "${HELIX_PASSWORD:?Missing protected HELIX_PASSWORD}"
: "${HELIX_CERT_SHA256:?Missing pinned HELIX_CERT_SHA256}"
tools="$ANDROID_HOME/build-tools/35.0.0"
umask 077
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
printf %s "$HELIX_KEYSTORE_B64" | base64 --decode > "$work/key.p12"
unset HELIX_KEYSTORE_B64
"$tools/apksigner" sign --ks "$work/key.p12" --ks-key-alias helix --ks-pass env:HELIX_PASSWORD \
  --key-pass env:HELIX_PASSWORD --v4-signing-enabled false --out "$work/helix.apk" "$1"
unset HELIX_PASSWORD
cert=$("$tools/apksigner" verify --print-certs "$work/helix.apk" | awk '/certificate SHA-256 digest:/ {print $NF}')
[[ "$cert" == "$HELIX_CERT_SHA256" ]] || { echo 'Unexpected signing certificate' >&2; exit 1; }
"$tools/aapt" dump badging "$work/helix.apk" > "$work/manifest"
grep -q "^package: name='dev.helix' " "$work/manifest"
if grep -q '^application-debuggable' "$work/manifest"; then echo 'Refusing debug build'; exit 1; fi
mkdir -p "$2"
mv "$work/helix.apk" "$2/helix.apk"
(cd "$2"; sha256sum helix.apk > helix.apk.sha256; sha256sum -c helix.apk.sha256)
echo "Verified signing certificate SHA-256 $cert"
