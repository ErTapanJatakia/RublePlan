import unittest

from verify_apk_manifest import (
    ALLOWED_LIBRARY_PERMISSIONS,
    extract_declared_permissions,
)


class ApkPermissionParsingTests(unittest.TestCase):
    def test_ignores_aapt_summary_header(self):
        self.assertEqual(
            extract_declared_permissions("package: com.rubleplan.app\nuses-permission:\n"),
            [],
        )

    def test_extracts_real_permission_declarations(self):
        dump = (
            "package: com.rubleplan.app\n"
            "uses-permission: name='android.permission.CAMERA'\n"
            "uses-permission-sdk-23: name='android.permission.POST_NOTIFICATIONS'\n"
        )
        self.assertEqual(
            extract_declared_permissions(dump),
            [
                "android.permission.CAMERA",
                "android.permission.POST_NOTIFICATIONS",
            ],
        )

    def test_androidx_internal_permission_is_narrowly_allowlisted(self):
        self.assertEqual(
            ALLOWED_LIBRARY_PERMISSIONS,
            {"com.rubleplan.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},
        )


if __name__ == "__main__":
    unittest.main()
