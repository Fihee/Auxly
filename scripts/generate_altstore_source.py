#!/usr/bin/env python3
"""Write the AltStore/SideStore source for a stable release IPA.

The release publishes it as `auxly-source.json`, so the source URL is
https://github.com/Fihee/Auxly/releases/latest/download/auxly-source.json.
"""

import argparse
import datetime
import json
import plistlib
import re
import zipfile
from pathlib import Path

BUNDLE_ID = "io.github.fihee.auxly"
# The entitlements in iosApp/Configuration and MetrolistWidget. Stores refuse an app that declares others.
ENTITLEMENTS = ["com.apple.developer.associated-domains", "com.apple.security.application-groups"]


def app_info(ipa: Path) -> dict:
    with zipfile.ZipFile(ipa) as archive:
        names = [name for name in archive.namelist() if re.fullmatch(r"Payload/[^/]+\.app/Info\.plist", name)]
        if len(names) != 1:
            raise ValueError(f"Expected one app in {ipa}, found {len(names)}")
        return plistlib.loads(archive.read(names[0]))


def source(repository: str, version: str, ipa: Path, date: str) -> dict:
    info = app_info(ipa)
    # Stores compare these with the installed app and reject a download that doesn't match.
    if info["CFBundleIdentifier"] != BUNDLE_ID:
        raise ValueError(f"Unexpected bundle ID {info['CFBundleIdentifier']}")
    if info["CFBundleShortVersionString"] != version:
        raise ValueError(f"The IPA is version {info['CFBundleShortVersionString']}, not {version}")
    return {
        "name": "Auxly",
        "identifier": f"{BUNDLE_ID}.source",
        "website": f"https://github.com/{repository}",
        "apps": [
            {
                "name": "Auxly",
                "bundleIdentifier": BUNDLE_ID,
                "developerName": repository.split("/")[0],
                "localizedDescription": "A music player with karaoke and jams, based on Metrolist.",
                "iconURL": f"https://raw.githubusercontent.com/{repository}/v{version}/fastlane/metadata/android/en-US/images/icon.png",
                "versions": [
                    {
                        "version": version,
                        "buildVersion": info["CFBundleVersion"],
                        "date": date,
                        "downloadURL": f"https://github.com/{repository}/releases/download/v{version}/{ipa.name}",
                        "size": ipa.stat().st_size,
                        "minOSVersion": info["MinimumOSVersion"],
                    }
                ],
                "appPermissions": {
                    "entitlements": ENTITLEMENTS,
                    "privacy": {key: text for key, text in sorted(info.items()) if key.endswith("UsageDescription")},
                },
            }
        ],
    }


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("repository")
    parser.add_argument("version")
    parser.add_argument("ipa", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    date = datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%d")
    args.output.write_text(json.dumps(source(args.repository, args.version, args.ipa, date), indent=2) + "\n")
