"""Stage two validation bundles, or verify the exact contents after download."""
import hashlib
import os
from pathlib import Path
import re
import subprocess
import sys
import zipfile

tools = Path(os.environ["ANDROID_HOME"]) / "build-tools/35.0.0"
sha = os.environ["GITHUB_SHA"]
expected = {"dev.helix.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"}
expected.update("android.permission." + name for name in """
BLUETOOTH_SCAN BLUETOOTH_CONNECT FOREGROUND_SERVICE FOREGROUND_SERVICE_CONNECTED_DEVICE
POST_NOTIFICATIONS health.READ_HEART_RATE health.READ_RESTING_HEART_RATE
health.READ_HEART_RATE_VARIABILITY health.READ_SLEEP health.READ_STEPS
health.READ_OXYGEN_SATURATION health.READ_RESPIRATORY_RATE health.READ_SKIN_TEMPERATURE
health.READ_EXERCISE health.WRITE_EXERCISE health.READ_ACTIVE_CALORIES_BURNED health.READ_DISTANCE
""".split())


def require(condition, reason):
    if not condition:
        raise SystemExit(reason)


def inspect(apk, debug):
    with zipfile.ZipFile(apk) as archive:
        require(archive.testzip() is None, "Damaged APK")
        if not debug:
            require(not any(n.upper().endswith((".RSA", ".DSA", ".EC", ".SF"))
                            for n in archive.namelist() if n.upper().startswith("META-INF/")),
                    "Unexpected JAR signature")
    badging = subprocess.check_output([tools / "aapt2", "dump", "badging", apk], text=True)
    require(badging.startswith("package: name='dev.helix' versionCode='14' versionName='2.7' "),
            "Unexpected app or version")
    require(("application-debuggable" in badging) == debug, "Unexpected build variant")
    permissions = subprocess.check_output([tools / "aapt2", "dump", "permissions", apk], text=True)
    require(set(re.findall(r"uses-permission[^:]*: name='([^']+)'", permissions)) == expected,
            "Unexpected permission set")
    result = subprocess.run([tools / "apksigner", "verify", "--print-certs", apk],
                            text=True, capture_output=True)
    if debug:
        match = re.search(r"Signer #1 certificate SHA-256 digest: ([0-9a-f]{64})", result.stdout)
        require(result.returncode == 0 and "CN=Android Debug" in result.stdout and match
                and "Signer #2" not in result.stdout, "Expected one valid debug signature")
        return match.group(1)
    require(result.returncode == 1 and "Missing META-INF/MANIFEST.MF" in result.stderr
            and b"APK Sig Block 42" not in apk.read_bytes(), "Expected unsigned release")
    return "unsigned"


def bundle(channel, variant, source, note):
    folder = Path(sys.argv[2]) / channel
    name = f"helix-2.7-{variant}.apk"
    apk = folder / name
    if sys.argv[1] == "stage":
        folder.mkdir(parents=True)
        apk.write_bytes(Path("app/build/outputs/apk", source).read_bytes())
    cert = inspect(apk, variant == "debug")
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    files = {
        name + ".sha256": f"{digest}  {name}\n",
        "NOTICE.txt": note + "\n",
        "BUILD.txt": f"commit={sha}\nvariant={variant}\napplicationId=dev.helix\nversionName=2.7\nversionCode=14\ncertificateSHA256={cert}\n",
    }
    for filename, value in files.items():
        if sys.argv[1] == "stage":
            (folder / filename).write_text(value)
        require((folder / filename).read_text() == value, "Metadata or checksum mismatch")
    require(set(folder.iterdir()) == {apk, *(folder / f for f in files)}, "Unexpected bundle contents")
    print(channel, digest, cert)
    if sys.argv[1] == "verify" and os.getenv("GITHUB_ACTIONS") == "true":
        print(f"::notice::{channel} APK SHA-256={digest} certificateSHA256={cert}")


require(re.fullmatch("[0-9a-f]{40}", sha), "Invalid source commit")
bundle("PHONE-TEST", "debug", "debug/app-debug.apk",
       "Extract, verify SHA-256 and open helix-2.7-debug.apk. Allow this file app to install temporarily, then revoke. "
       "Runner certificates can change. Uninstalling to resolve a signature conflict erases Helix data.")
bundle("UNSIGNED-INSPECTION", "release-unsigned", "release/app-release-unsigned.apk",
       "Inspection only. Android cannot install this unsigned APK. Use PHONE-TEST for validation.")
