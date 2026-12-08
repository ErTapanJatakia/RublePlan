#!/usr/bin/env python3
"""Verify the built APK's merged manifest and release identity with Android aapt."""

from __future__ import annotations

import os
import re
import subprocess
import sys
from pathlib import Path


EXPECTED_PACKAGE = "com.rubleplan.app"
EXPECTED_VERSION_CODE = "1"
EXPECTED_VERSION_NAME = "1.0.0"
MIN_TARGET_SDK = 35

# AndroidX Core declares this signature-protected permission for its
# non-exported dynamic receiver compatibility mechanism. It does not grant
# the application a runtime device capability. Keep this exact allowlist
# narrow so newly introduced permissions still fail verification.
ALLOWED_LIBRARY_PERMISSIONS = {
    "com.rubleplan.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
}


def find_aapt() -> Path:
    sdk_root = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if not sdk_root:
        raise RuntimeError("ANDROID_HOME or ANDROID_SDK_ROOT is not configured")
    candidates = sorted(
        Path(sdk_root).glob("build-tools/*/aapt"),
        key=lambda path: tuple(
            int(part) for part in re.findall(r"\d+", str(path))
        ),
    )
    if not candidates:
        raise RuntimeError("Android aapt executable was not found")
    return candidates[-1]


def run_aapt(aapt: Path, *arguments: str) -> str:
    result = subprocess.run(
        [str(aapt), *arguments],
        check=True,
        capture_output=True,
        text=True,
    )
    return result.stdout


def extract_declared_permissions(permission_dump: str) -> list[str]:
    return re.findall(
        r"""(?m)^\s*uses-permission(?:-[\w-]+)?:\s+name=['"]([^'"]+)['"]""",
        permission_dump,
    )


def main() -> int:
    if len(sys.argv) != 2:
        print("Usage: verify_apk_manifest.py <apk-path>", file=sys.stderr)
        return 2

    apk = Path(sys.argv[1])
    if not apk.is_file():
        print(f"APK not found: {apk}", file=sys.stderr)
        return 1

    try:
        aapt = find_aapt()
        permissions = run_aapt(aapt, "dump", "permissions", str(apk))
        badging = run_aapt(aapt, "dump", "badging", str(apk))
    except (OSError, RuntimeError, subprocess.CalledProcessError) as error:
        print(f"APK manifest verification failed: {error}", file=sys.stderr)
        return 1

    errors: list[str] = []
    declared_permissions = extract_declared_permissions(permissions)
    unexpected_permissions = sorted(set(declared_permissions) - ALLOWED_LIBRARY_PERMISSIONS)
    if unexpected_permissions:
        errors.append(
            "Built APK contains unexpected Android permissions: "
            + ", ".join(unexpected_permissions)
        )

    package_match = re.search(
        r"(?m)^package: name='([^']+)' versionCode='([^']+)' versionName='([^']*)'",
        badging,
    )
    if not package_match:
        errors.append("Could not read package identity from APK badging")
    else:
        package_name, version_code, version_name = package_match.groups()
        if package_name != EXPECTED_PACKAGE:
            errors.append(f"Unexpected application ID: {package_name}")
        if version_code != EXPECTED_VERSION_CODE or version_name != EXPECTED_VERSION_NAME:
            errors.append(f"Unexpected version: code={version_code}, name={version_name}")

    target_match = re.search(r"(?m)^targetSdkVersion:'(\d+)'", badging)
    if not target_match or int(target_match.group(1)) < MIN_TARGET_SDK:
        errors.append(f"Built APK target SDK must be at least {MIN_TARGET_SDK}")

    if errors:
        print("APK manifest verification failed:")
        for error in errors:
            print(f" - {error}")
        return 1

    print(
        f"APK manifest verified: {EXPECTED_PACKAGE} v{EXPECTED_VERSION_NAME} "
        f"(code {EXPECTED_VERSION_CODE}), target SDK >= {MIN_TARGET_SDK}; "
        "no runtime/device-capability permissions and only the approved "
        "AndroidX internal signature permission, if present."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
