#!/usr/bin/env python3
"""Validate Android string resources for locale parity and format safety."""

from __future__ import annotations

import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LOCALES = {
    "en": ROOT / "app/src/main/res/values/strings.xml",
    "ru": ROOT / "app/src/main/res/values-ru/strings.xml",
}
PLACEHOLDER = re.compile(r"%(?:[1-9][0-9]*\\$)?[0-9]*[sdfoxXeg]")
ANDROID_FORMAT_ESCAPE = "%%"


def load_strings(path: Path) -> dict[str, str]:
    if not path.is_file():
        raise ValueError(f"Missing resource file: {path.relative_to(ROOT)}")
    root = ET.parse(path).getroot()
    result: dict[str, str] = {}
    errors: list[str] = []
    for element in root.findall("string"):
        name = element.get("name")
        if not name:
            errors.append("Found a <string> without a name attribute")
            continue
        if name in result:
            errors.append(f"Duplicate string resource: {name}")
            continue
        result[name] = "".join(element.itertext())
    if errors:
        raise ValueError(f"{path.relative_to(ROOT)}: " + "; ".join(errors))
    return result


def placeholders(value: str) -> Counter[str]:
    # Literal percent signs are escaped as %% and are not format arguments.
    return Counter(PLACEHOLDER.findall(value.replace(ANDROID_FORMAT_ESCAPE, "")))


def main() -> int:
    try:
        resources = {locale: load_strings(path) for locale, path in LOCALES.items()}
    except (ET.ParseError, OSError, ValueError) as error:
        print(f"Locale validation failed: {error}", file=sys.stderr)
        return 1

    base = resources["en"]
    translated = resources["ru"]
    missing = sorted(set(base) - set(translated))
    extra = sorted(set(translated) - set(base))
    failures: list[str] = []
    if missing:
        failures.append("Russian locale is missing: " + ", ".join(missing))
    if extra:
        failures.append("Russian locale has unknown keys: " + ", ".join(extra))

    for key in sorted(set(base) & set(translated)):
        expected = placeholders(base[key])
        actual = placeholders(translated[key])
        if expected != actual:
            failures.append(
                f"Placeholder mismatch for '{key}': en={dict(expected)}, ru={dict(actual)}"
            )

    if failures:
        print("Locale validation failed:")
        for failure in failures:
            print(f" - {failure}")
        return 1

    print(
        "Locale validation passed: "
        f"{len(base)} matching string keys; no duplicate keys or format-placeholder mismatches."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
