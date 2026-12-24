"""Stage a signed APK and android-update.json for beta.0xhydra.tech.

Run with aapt and apksigner on PATH:
    python3 deploy/prepare-android-update.py previous.apk new.apk staging/ --notes "What changed in this release"
Publish the staged APK under /downloads/ first, then publish android-update.json
at the site root and update the website download link. Keep older APKs available.
"""
import argparse
import hashlib
import json
from pathlib import Path
import re
import shutil
import subprocess


def inspect_apk(path):
    report = subprocess.check_output(
        ["apksigner", "verify", "--print-certs", str(path)], text=True
    )
    signatures = sorted(re.findall(r"Signer(?: #\d+|:) certificate SHA-256 digest: ([a-f0-9]{64})", report))
    info = subprocess.check_output(["aapt", "dump", "badging", str(path)], text=True)
    package = re.search(
        r"package: name='com\.pulse\.music' versionCode='(\d+)' versionName='(\d+\.\d+\.\d+)'", info
    )
    if not signatures or not package:
        raise SystemExit(f"Invalid Beta APK: {path}")
    return signatures, int(package[1]), package[2]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("previous", "new", "staging"):
        parser.add_argument(name, type=Path)
    parser.add_argument("--notes", default="", help="Release notes shown in Beta (up to 2000 characters)")
    args = parser.parse_args()
    if len(args.notes) > 2000:
        parser.error("Release notes must be 2000 characters or fewer")
    previous_signers, previous_code, previous_version = inspect_apk(args.previous)
    signers, code, version = inspect_apk(args.new)
    if signers != previous_signers:
        raise SystemExit("Signing certificate differs from the previous APK")
    if code <= previous_code or version == previous_version:
        raise SystemExit("Increase versionCode and change versionName before publishing")

    downloads = args.staging / "downloads"
    downloads.mkdir(parents=True, exist_ok=True)
    apk = downloads / f"Beta-Android-{version}.apk"
    shutil.copyfile(args.new, apk)
    metadata = dict(versionCode=code, versionName=version, sha256=hashlib.sha256(apk.read_bytes()).hexdigest())
    if args.notes.strip():
        metadata["notes"] = args.notes.strip()
    (args.staging / "android-update.json").write_text(json.dumps(metadata, indent=2, ensure_ascii=False) + "\n")
    print(f"https://beta.0xhydra.tech/downloads/{apk.name}")


if __name__ == "__main__":
    main()
