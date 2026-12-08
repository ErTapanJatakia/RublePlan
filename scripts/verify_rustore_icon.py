#!/usr/bin/env python3
"""Validate the committed RuStore icon's format, dimensions and opaque canvas."""

from __future__ import annotations

import struct
import sys
import zlib
from pathlib import Path

DEFAULT_ICON = Path("branding/rubleplan-store-icon-512.png")
EXPECTED_SIZE = (512, 512)
MAX_BYTES = 3 * 1024 * 1024
PNG_SIGNATURE = b"\x89PNG\r\n\x1a\n"


def validate_png(data: bytes) -> list[str]:
    errors: list[str] = []
    if len(data) > MAX_BYTES:
        errors.append("Icon exceeds the 3 MB RuStore limit")
    if not data.startswith(PNG_SIGNATURE):
        return errors + ["Icon is not a valid PNG signature"]

    offset = len(PNG_SIGNATURE)
    seen_ihdr = False
    seen_idat = False
    seen_iend = False
    has_transparency = False
    dimensions: tuple[int, int] | None = None
    color_type: int | None = None

    while offset + 12 <= len(data):
        length = struct.unpack(">I", data[offset:offset + 4])[0]
        chunk_type = data[offset + 4:offset + 8]
        end = offset + 12 + length
        if end > len(data):
            errors.append("PNG contains a truncated chunk")
            break
        payload = data[offset + 8:offset + 8 + length]
        stored_crc = struct.unpack(">I", data[offset + 8 + length:end])[0]
        actual_crc = zlib.crc32(chunk_type + payload) & 0xFFFFFFFF
        if stored_crc != actual_crc:
            errors.append("PNG contains an invalid chunk checksum")
            break

        if chunk_type == b"IHDR":
            if seen_ihdr or length != 13:
                errors.append("PNG has an invalid IHDR chunk")
                break
            width, height, bit_depth, color_type, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", payload
            )
            dimensions = (width, height)
            seen_ihdr = True
            if bit_depth not in (1, 2, 4, 8, 16):
                errors.append("PNG has an unsupported bit depth")
            if color_type not in (0, 2, 3):
                errors.append("Icon must not contain an alpha channel")
            if compression != 0 or filtering != 0 or interlace not in (0, 1):
                errors.append("PNG uses unsupported encoding parameters")
        elif chunk_type == b"tRNS":
            has_transparency = True
        elif chunk_type == b"IDAT":
            seen_idat = True
        elif chunk_type == b"IEND":
            if length != 0:
                errors.append("PNG has an invalid IEND chunk")
            seen_iend = True
            offset = end
            break
        offset = end

    if not seen_ihdr:
        errors.append("PNG is missing IHDR")
    if not seen_idat:
        errors.append("PNG is missing image data")
    if not seen_iend:
        errors.append("PNG is missing IEND")
        if offset < len(data) and not any("truncated chunk" in error for error in errors):
            errors.append("PNG contains a truncated chunk")
    if dimensions is not None and dimensions != EXPECTED_SIZE:
        errors.append(f"Icon dimensions must be 512 × 512, got {dimensions[0]} × {dimensions[1]}")
    if has_transparency:
        errors.append("Icon must have an opaque, full-bleed background")
    if offset != len(data):
        errors.append("PNG has trailing or unparsed data")
    return errors


def main() -> int:
    path = Path(sys.argv[1]) if len(sys.argv) == 2 else DEFAULT_ICON
    if len(sys.argv) > 2:
        print("Usage: verify_rustore_icon.py [png-path]", file=sys.stderr)
        return 2
    if not path.is_file():
        print(f"RuStore icon not found: {path}", file=sys.stderr)
        return 1
    errors = validate_png(path.read_bytes())
    if errors:
        print("RuStore icon verification failed:")
        for error in errors:
            print(f" - {error}")
        return 1
    print(f"RuStore icon verified: {path} (512 × 512 PNG, opaque background, under 3 MB)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
