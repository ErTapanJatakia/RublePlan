import unittest

from verify_android_security import validate_sources


ANDROID = "http://schemas.android.com/apk/res/android"
BASE_MANIFEST = f"""<manifest xmlns:android="{ANDROID}">
    <application android:allowBackup="false">
        <activity android:name=".MainActivity" android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>"""
BASE_GRADLE = "defaultConfig { targetSdk = 35 }"


class AndroidSecurityValidationTests(unittest.TestCase):
    def test_accepts_offline_launcher_baseline(self):
        self.assertEqual(validate_sources(BASE_MANIFEST, BASE_GRADLE), [])

    def test_rejects_declared_android_permission(self):
        manifest = BASE_MANIFEST.replace("<application", '<uses-permission android:name="android.permission.CAMERA" /><application')
        self.assertTrue(any("must not declare Android permissions" in e for e in validate_sources(manifest, BASE_GRADLE)))

    def test_rejects_backup_enabled(self):
        manifest = BASE_MANIFEST.replace('android:allowBackup="false"', 'android:allowBackup="true"')
        self.assertTrue(any("allowBackup" in e for e in validate_sources(manifest, BASE_GRADLE)))

    def test_rejects_cleartext_traffic(self):
        manifest = BASE_MANIFEST.replace('android:allowBackup="false"', 'android:allowBackup="false" android:usesCleartextTraffic="true"')
        self.assertTrue(any("Cleartext" in e for e in validate_sources(manifest, BASE_GRADLE)))

    def test_rejects_exported_non_launcher_component(self):
        manifest = BASE_MANIFEST.replace("</application>", '<service android:name=".SyncService" android:exported="true" /></application>')
        self.assertTrue(any("Non-launcher component" in e for e in validate_sources(manifest, BASE_GRADLE)))

    def test_rejects_intent_filter_without_explicit_exported(self):
        manifest = BASE_MANIFEST.replace('android:exported="true"', "")
        self.assertTrue(any("no explicit android:exported" in e for e in validate_sources(manifest, BASE_GRADLE)))

    def test_rejects_unsupported_target_sdk(self):
        self.assertTrue(any("targetSdk" in e for e in validate_sources(BASE_MANIFEST, "targetSdk = 34")))

    def test_rejects_invalid_manifest_xml(self):
        self.assertTrue(any("Manifest XML is invalid" in e for e in validate_sources("<manifest>", BASE_GRADLE)))


if __name__ == "__main__":
    unittest.main()
