import struct
import unittest
import zlib

from verify_rustore_icon import PNG_SIGNATURE, validate_png


def chunk(kind: bytes, payload: bytes) -> bytes:
    return (
        struct.pack(">I", len(payload))
        + kind
        + payload
        + struct.pack(">I", zlib.crc32(kind + payload) & 0xFFFFFFFF)
    )


def sample_png(width=512, height=512, color_type=2, transparency=False):
    ihdr = struct.pack(">IIBBBBB", width, height, 8, color_type, 0, 0, 0)
    data = PNG_SIGNATURE + chunk(b"IHDR", ihdr) + chunk(b"IDAT", b"sample")
    if transparency:
        data += chunk(b"tRNS", b"\x00")
    return data + chunk(b"IEND", b"")


class RustoreIconValidationTests(unittest.TestCase):
    def test_accepts_512px_opaque_png(self):
        self.assertEqual(validate_png(sample_png()), [])

    def test_rejects_wrong_dimensions(self):
        self.assertTrue(any("dimensions" in e for e in validate_png(sample_png(256, 256))))

    def test_rejects_alpha_color_type(self):
        self.assertTrue(any("alpha channel" in e for e in validate_png(sample_png(color_type=6))))

    def test_rejects_palette_transparency(self):
        self.assertTrue(any("full-bleed" in e for e in validate_png(sample_png(color_type=3, transparency=True))))

    def test_rejects_bad_signature(self):
        self.assertTrue(any("signature" in e for e in validate_png(b"not a png")))

    def test_rejects_truncated_chunk(self):
        self.assertTrue(any("truncated" in e for e in validate_png(PNG_SIGNATURE + b"\x00\x00")))


if __name__ == "__main__":
    unittest.main()
