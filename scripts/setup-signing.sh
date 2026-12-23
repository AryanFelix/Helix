#!/usr/bin/env bash
# Run once on the owner's trusted workstation. Fail closed on unreadable metadata.
set -euo pipefail
set +x
umask 077
repo=AryanFelix/Helix
environment="repos/$repo/environments/helix-release"
dir="$HOME/.helix-signing"
stop() { echo "$1" >&2; exit 1; }

for tool in gh openssl keytool base64; do command -v "$tool" >/dev/null || stop "Missing $tool"; done
reviewed=$(gh api "$environment" --jq '.deployment_branch_policy.custom_branch_policies and any(.protection_rules[]; .type == "required_reviewers" and (.reviewers | length) > 0)')
policy=$(gh api "$environment/deployment-branch-policies" --jq '.total_count == 1 and .branch_policies[0].name == "main" and .branch_policies[0].type == "branch"')
[[ "$reviewed" == true && "$policy" == true ]] || stop 'Require reviewers and restrict helix-release to branch main only.'
existing=$(gh api --paginate "repos/$repo/actions/variables" --jq '.variables[]|select(.name=="HELIX_CERT_SHA256").value')
stored=$(gh secret list -R "$repo" --env helix-release --json name --jq '.[]|select(.name=="HELIX_KEYSTORE_B64" or .name=="HELIX_PASSWORD").name')
if [[ -z "$existing" && -n "$stored" ]]; then
  stop 'Existing environment secrets without a certificate pin. Restore the known public pin before continuing.'
fi
if [[ ! -f "$dir/key.p12" ]]; then
  [[ -z "$existing" && ! -e "$dir" ]] || stop 'Restore the existing encrypted backup. No key was created.'
  mkdir "$dir"
  openssl rand -hex 32 > "$dir/password"
  keytool -genkeypair -keystore "$dir/key.p12" -storetype PKCS12 -alias helix -keyalg RSA \
    -keysize 3072 -validity 15000 -dname CN=Helix -storepass:file "$dir/password"
fi
cd "$dir"
fingerprint=$(keytool -exportcert -keystore key.p12 -alias helix -storepass:file password | openssl dgst -sha256 | awk '{print $NF}')
[[ "$fingerprint" =~ ^[0-9a-f]{64}$ ]]
[[ -z "$existing" || "$existing" == "$fingerprint" ]] || stop 'Certificate mismatch. Restore backup.'
gh variable set HELIX_CERT_SHA256 -R "$repo" --body "$fingerprint"
base64 < key.p12 | tr -d '\n' | gh secret set HELIX_KEYSTORE_B64 -R "$repo" --env helix-release
tr -d '\n' < password | gh secret set HELIX_PASSWORD -R "$repo" --env helix-release
gh variable set HELIX_DISTRIBUTE -R "$repo" --body true
echo "Back up $dir securely. Certificate SHA-256 $fingerprint"
