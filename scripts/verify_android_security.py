#!/usr/bin/env python3
"""Enforce RublePlan's offline-first Android manifest security baseline."""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"
GRADLE = ROOT / "app/build.gradle.kts"
ANDROID = "{http://schemas.android.com/apk/res/android}"


def fail(message: str) -> None:
    raise ValueError(message)


def main() -> int:
    try:
        manifest_root = ET.parse(MANIFEST).getroot()
        gradle_text = GRADLE.read_text(encoding="utf-8")
    except (OSError, ET.ParseError) as error:
        print(f"Android security validation failed: {error}", file=sys.stderr)
        return 1

    errors: list[str] = []
    application = manifest_root.find("application")
    if application is None:
        errors.append("Manifest has no application element")
    else:
        if application.get(ANDROID + "allowBackup") != "false":
            errors.append("Application must explicitly set android:allowBackup=\"false\"")
        if application.get(ANDROID + "debuggable") == "true":
            errors.append("Application must not be explicitly debuggable")
        if application.get(ANDROID + "usesCleartextTraffic") == "true":
            errors.append("Cleartext network traffic must not be enabled")

    permissions = [
        element.tag for element in manifest_root
        if element.tag in {"uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"}
    ]
    if permissions:
        errors.append("Offline-only app must not declare Android permissions: " + ", ".join(permissions))

    if application is not None:
        exported_components: list[str] = []
        launcher_components: list[str] = []
        for component in application:
            if component.tag not in {"activity", "activity-alias", "service", "receiver", "provider"}:
                continue
            name = component.get(ANDROID + "name", "<unnamed>")
            exported = component.get(ANDROID + "exported")
            has_intent_filter = component.find("intent-filter") is not None
            if has_intent_filter and exported is None:
                errors.append(f"{component.tag} {name} has an intent-filter but no explicit android:exported value")
            if exported == "true":
                exported_components.append(name)
                is_launcher = any(
                    action.get(ANDROID + "name") == "android.intent.action.MAIN"
                    for intent_filter in component.findall("intent-filter")
                    for action in intent_filter.findall("action")
                ) and any(
                    category.get(ANDROID + "name") == "android.intent.category.LAUNCHER"
                    for intent_filter in component.findall("intent-filter")
                    for category in intent_filter.findall("category")
                )
                if is_launcher:
                    launcher_components.append(name)
                else:
                    errors.append(f"Non-launcher component {name} must not be exported")
        if len(exported_components) != 1 or len(launcher_components) != 1:
            errors.append("Exactly one exported launcher component is required")

    target_sdk = re.search(r"targetSdk\\s*=\\s*(\\d+)", gradle_text)
    if not target_sdk or int(target_sdk.group(1)) < 35:
        errors.append("targetSdk must be explicitly configured to 35 or higher")

    if errors:
        print("Android security validation failed:")
        for error in errors:
            print(f" - {error}")
        return 1

    print("Android security validation passed: offline permission baseline, backup policy, exported components, cleartext policy and target SDK.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
