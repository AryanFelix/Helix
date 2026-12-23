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
mkdir "$2"
mv "$work/helix.apk" "$2/helix.apk"
(cd "$2"; sha256sum helix.apk > helix.apk.sha256)
scripts/verify-release.sh "$2"
