# Stable Android distribution

**Owner setup, once.** Use a trusted computer with Bash, OpenSSL, JDK 17 and GitHub CLI authenticated as repository admin. Keep the private key off this public project.

1. In GitHub Settings → Environments create **helix-release**. Under Deployment branches and tags select **Selected branches and tags** and add only branch `phase-0/data-access`. Require the owner as reviewer and approve only reviewed commits. Protect that branch against untrusted pushes. Never approve a PR deployment. Never put the key in repository-level secrets.
2. On the reviewed branch run `bash scripts/setup-signing.sh`. This creates an encrypted PKCS12 key and password in `~/.helix-signing`, sets two environment secrets and pins the public certificate digest in a repository variable. Keep an encrypted offline backup of that directory. Restore it if needed. Never regenerate the key for updates.
3. Enable the first release with `git commit --allow-empty -m "Start protected Helix distribution" && git push origin phase-0/data-access` on the current clean branch. Approve the reviewed environment deployment. Each new branch push uses version code 100 plus the workflow run number. Keep this workflow identity and counter. Reruns reuse the same version. Distribute only newer runs.
4. Download the successful push's release ZIP. Verify the checksum and compare `apksigner verify --print-certs helix.apk` with HELIX_CERT_SHA256. Verify two successive releases on a test device with synthetic data before relying on updates.

The earlier GitHub builds used the Android debug signer on fresh runners. Those private keys were never retained in artifacts. A signature conflict on first migration requires uninstalling Helix once, which erases its local cache and reports. Save any needed technical reports privately first. Zepp pairing and upstream Health Connect data are unaffected. Later updates require the same key, application ID and increasing version. Never uninstall to work around unexpected later certificate changes.

PRs only build and test. Branch pushes exercise a disposable emulator upgrade with the runner's test key. Until HELIX_DISTRIBUTE is true there is no distribution. Enabled signing fails on missing secrets or a mismatched certificate. Only the verified release APK and checksum may leave the runner.
