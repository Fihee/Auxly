import plistlib
import tempfile
import unittest
import zipfile
from pathlib import Path

from generate_altstore_source import BUNDLE_ID, source


class GenerateAltStoreSourceTest(unittest.TestCase):
    def test_points_at_the_tagged_release_ipa(self):
        with tempfile.TemporaryDirectory() as directory:
            ipa = Path(directory) / "Auxly.ipa"
            info = {
                "CFBundleIdentifier": BUNDLE_ID,
                "CFBundleShortVersionString": "14.0.0",
                "CFBundleVersion": "14.0.0",
                "MinimumOSVersion": "17.0",
                "NSCameraUsageDescription": "Scan a code",
            }
            with zipfile.ZipFile(ipa, "w") as archive:
                archive.writestr("Payload/iosApp.app/Info.plist", plistlib.dumps(info))
                archive.writestr("Payload/iosApp.app/PlugIns/Widget.appex/Info.plist", b"")
            app = source("Fihee/Auxly", "14.0.0", ipa, "2026-11-14")["apps"][0]
            self.assertEqual(BUNDLE_ID, app["bundleIdentifier"])
            self.assertEqual(
                {
                    "version": "14.0.0",
                    "buildVersion": "14.0.0",
                    "date": "2026-11-14",
                    "downloadURL": "https://github.com/Fihee/Auxly/releases/download/v14.0.0/Auxly.ipa",
                    "size": ipa.stat().st_size,
                    "minOSVersion": "17.0",
                },
                app["versions"][0],
            )
            self.assertEqual({"NSCameraUsageDescription": "Scan a code"}, app["appPermissions"]["privacy"])
            with self.assertRaises(ValueError):
                source("Fihee/Auxly", "14.0.1", ipa, "2026-11-14")


if __name__ == "__main__":
    unittest.main()
