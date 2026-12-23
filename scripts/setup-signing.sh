#!/usr/bin/env bash
# Owner only. Run on a trusted workstation after restricting the environment.
set -euo pipefail
set +x
umask 077
repo=AryanFelix/Helix
dir="$HOME/.helix-signing"
mkdir -p "$dir"
cd "$dir"
if [[ ! -f key.p12 ]]; then
  if gh variable get HELIX_CERT_SHA256 -R "$repo" >/dev/null 2>&1; then
    echo 'Existing identity configured. Restore your backup.' >&2
    exit 1
  fi
  openssl rand -hex 32 > password
  keytool -genkeypair -keystore key.p12 -storetype PKCS12 -alias helix -keyalg RSA \
    -keysize 3072 -validity 15000 -dname CN=Helix -storepass:file password
fi
fingerprint=$(keytool -exportcert -keystore key.p12 -alias helix -storepass:file password | openssl dgst -sha256 | awk '{print $NF}')
[[ "$fingerprint" =~ ^[0-9a-f]{64}$ ]]
existing=$(gh variable list -R "$repo" --json name,value --jq '.[]|select(.name=="HELIX_CERT_SHA256").value')
[[ -z "$existing" || "$existing" == "$fingerprint" ]] || { echo 'Certificate mismatch. Restore backup.'; exit 1; }
base64 < key.p12 | tr -d '\n' | gh secret set HELIX_KEYSTORE_B64 -R "$repo" --env helix-release
tr -d '\n' < password | gh secret set HELIX_PASSWORD -R "$repo" --env helix-release
gh variable set HELIX_CERT_SHA256 -R "$repo" --body "$fingerprint"
gh variable set HELIX_DISTRIBUTE -R "$repo" --body true
echo "Back up $dir securely. Certificate SHA-256 $fingerprint"
