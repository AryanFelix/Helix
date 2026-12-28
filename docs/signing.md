# Protected distribution from main

Permanent signing is intentionally deferred for activity history development. Release gates stay unchanged.

## Temporary validation

Only a verified push to AryanFelix/Helix feature/everyday-history runs the validation job. Its separate runner uses Android’s standard debug configuration for PHONE-TEST and leaves UNSIGNED-INSPECTION unsigned. Android cannot install the latter. Each 14-day ZIP contains exactly one APK, its SHA-256 file, BUILD.txt and NOTICE.txt. Check the commit, dev.helix version 2.7 (14) and debug certificate in BUILD.txt. Run `sha256sum -c *.apk.sha256` in the extracted directory. Stop on mismatch. A checksum alone cannot authenticate a publisher. Runner certificates may change on each build, requiring a destructive reinstall. These artifacts offer no permanent update guarantee. No release environment or owner secrets are used.

## One-time owner setup

1. On a trusted workstation use Bash, Git, OpenSSL, JDK 17 with keytool, base64 and a recent GitHub CLI authenticated as a repository administrator with Actions variable, workflow and environment secret access. In Settings → Environments create or edit **helix-release**. Require a trusted reviewer. Under **Selected branches and tags**, remove the former phase rule and allow only the **branch** `main`, with no tags. Protect main against unreviewed changes.
2. In a clean checkout of reviewed main, restore any existing `~/.helix-signing` backup first. Run `bash scripts/setup-signing.sh`. Keep an encrypted offline backup of the entire `~/.helix-signing` directory including the password, separate from the repository. Retain the public fingerprint for verification. Never replace an existing identity.
3. Run `gh workflow run android.yml -R AryanFelix/Helix --ref main` and approve the reviewed main deployment in Actions. Subsequent main pushes can trigger the same reviewed distribution.

The script checks environment restrictions and access before creating a key. It sets environment secrets HELIX_KEYSTORE_B64 and HELIX_PASSWORD and repository variables HELIX_CERT_SHA256 and HELIX_DISTRIBUTE. Missing metadata access, a pre-existing pin without the local key or a mismatched identity must be resolved by the owner. Never use repository secrets as a substitute.

## Verification and updates

PRs and feature pushes cannot use protected signing. The existing android.yml workflow (ID 464248287) keeps its counter. Android code is 100 plus the workflow run number. The transition floor is run 28. The signing job checks the main tip and latest main run, serializes deployments and rejects a changed workflow identity. Use a new main dispatch for a new build. Reruns reuse a code. Only distribute a higher verified version.

A successful distribute job verifies the two-file artifact before upload and after download. It checks the pinned signer SHA-256, package dev.helix, expected version, non-debuggable flag and exact checksum. On a trusted workstation use Android Build Tools 35.0.0 and compare `apksigner verify --print-certs helix.apk` with the owner fingerprint and `aapt dump badging helix.apk` with the expected package and version. Run `sha256sum -c helix.apk.sha256` before installation. See [phone updates](device.md).

Migrating an installed historical runner-signed APK to the owner identity requires a one-time reinstall. Save any needed technical reports privately beforehand. Uninstalling Helix removes its cache, local activities, setup and reports. It leaves Zepp and Health Connect untouched. Subsequent signature conflicts require investigation. Do not uninstall to force later updates.

## Evidence

Confirmed by [runner comparison](https://github.com/AryanFelix/Helix/actions/runs/51229567185/job/158239252586) using apksigner on the two historical artifacts. These are certificate SHA-256 fingerprints, distinct from APK checksums.

| Previous artifact | Signing certificate |
|---|---|
| 17614661819 · e49a47b | `b0aef8a1b5b62f3b91775170d3134854623b2d48d2a6d56ab884274bab20087c` |
| 17615961654 · 05f629c | `e9753956231ff323fb2a26b910f0f3ede2eced2da14ad666a301f4e2b428acc0` |

Local debug versions 1 and 7 shared this workspace's debug identity. Separately, release versions 8 and 9 built with `./gradlew :app:assembleRelease -PhelixVersionCode=<code>` and signed with scripts/sign-release.sh verified against one ephemeral synthetic certificate. This validates the signing path only. No owner signing material was available.

Emulator tooling inspected on 2026-12-23 UTC — [Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner/tree/a421e43855164a8197daf9d8d40fe71c6996bb0d) (Apache-2.0). The unprivileged verification job runs it separately from the deployment environment.

The download check uses [actions/download-artifact v6](https://github.com/actions/download-artifact/tree/018cc2cf5baa6db3ef3c5f8a56943fffe632ef53), MIT, inspected 2026-12-23 UTC. A successful build without the protected deployment and download check is verification only.

Validation downloads refer to the exact uploaded artifact ID. An immediate download failure receives one bounded retry after eight seconds because GitHub can briefly report a newly uploaded artifact as unavailable. The final download and full comparison remain mandatory. Failed verification cannot become a successful validation job.
