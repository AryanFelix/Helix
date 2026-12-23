# Stable Android distribution

**Owner setup, once.** Use a trusted computer with Bash, OpenSSL, JDK 17 and GitHub CLI authenticated as repository admin. Keep the private key off this public project.

1. In GitHub Settings → Environments create **helix-release**. Under Deployment branches and tags select **Selected branches and tags** and add only branch `phase-0/data-access`. Require the owner as reviewer and approve only reviewed commits. Protect that branch against untrusted pushes. Never approve a PR deployment. Never put the key in repository-level secrets.
2. On the reviewed branch run `bash scripts/setup-signing.sh`. This creates an encrypted PKCS12 key and password in `~/.helix-signing`, sets two environment secrets and pins the public certificate digest in a repository variable. Keep an encrypted offline backup of that directory. Restore it if needed. Never regenerate the key for updates.
3. Enable the first release with `git commit --allow-empty -m "Start protected Helix distribution" && git push origin phase-0/data-access` on the current clean branch. Approve the reviewed environment deployment. Each new branch push uses version code 100 plus the workflow run number. Keep this workflow identity and counter. Reruns reuse the same version. Distribute only newer runs.
4. Download the successful push's release ZIP. Verify the checksum and compare `apksigner verify --print-certs helix.apk` with HELIX_CERT_SHA256. Verify two successive releases on a test device with synthetic data before relying on updates.

The earlier GitHub builds used the Android debug signer on fresh runners. Those private keys were never retained in artifacts. A signature conflict on first migration requires uninstalling Helix once, which erases its local cache and reports. Save any needed technical reports privately first. Zepp pairing and upstream Health Connect data are unaffected. Later updates require the same key, application ID and increasing version. Never uninstall to work around unexpected later certificate changes.

PRs only build and test. Branch pushes exercise a disposable emulator upgrade with the runner's test key. Until HELIX_DISTRIBUTE is true there is no distribution. Enabled signing fails on missing secrets or a mismatched certificate. Only the verified release APK and checksum may leave the runner.

## Evidence

Confirmed by [runner comparison](https://github.com/AryanFelix/Helix/actions/runs/51229567185/job/158239252586) using apksigner on the two historical artifacts. These are certificate SHA-256 fingerprints, distinct from APK checksums.

| Previous artifact | Signing certificate |
|---|---|
| 17614661819 · e49a47b | `b0aef8a1b5b62f3b91775170d3134854623b2d48d2a6d56ab884274bab20087c` |
| 17615961654 · 05f629c | `e9753956231ff323fb2a26b910f0f3ede2eced2da14ad666a301f4e2b428acc0` |

Local debug versions 1 and 7 shared this workspace's debug identity. Separately, release versions 8 and 9 built with `./gradlew :app:assembleRelease -PhelixVersionCode=<code>` and signed with scripts/sign-release.sh verified against one ephemeral synthetic certificate. This validates the signing path only. No owner signing material was available.

Emulator tooling inspected on 2026-12-23 UTC — [Android Emulator Runner](https://github.com/ReactiveCircus/android-emulator-runner/tree/a421e43855164a8197daf9d8d40fe71c6996bb0d) (Apache-2.0). The unprivileged verification job runs it separately from the deployment environment.
