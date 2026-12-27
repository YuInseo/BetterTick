import hashlib
import json
import random
import struct
import tempfile
import unittest
import zipfile
from pathlib import Path
from apk_delta import build, stage
from stage_hot_ui import validate

class AssetsTest(unittest.TestCase):
    def test_delta_reconstructs_exact_signed_like_zip(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            old, new, patch = [folder / n for n in ("old.apk", "new.apk", "test.ddp")]
            stable = random.Random(42).randbytes(500_000)
            for path, text in [(old, b"old"), (new, b"new much longer")]:
                with zipfile.ZipFile(path, "w") as z:
                    z.writestr("classes.dex", text)
                    z.writestr("assets/stable", stable)
                    z.writestr("META-INF/SIGNATURE", text + b"\x00")
            delta = build(old, new, patch)
            self.assertIsNotNone(delta)
            self.assertLess(patch.stat().st_size, new.stat().st_size // 10)
            self.assertEqual(delta["baseSha256"], hashlib.sha256(old.read_bytes()).hexdigest())
            self.assertEqual(delta["sha256"], hashlib.sha256(patch.read_bytes()).hexdigest())
            raw = patch.read_bytes()
            self.assertEqual(raw[:4], b"DDP1")
            self.assertEqual(struct.unpack_from(">Q", raw, 4)[0], new.stat().st_size)
            pos, result = 12, bytearray()
            while raw[pos] != 0:
                op = raw[pos]
                pos += 1
                if op == 1:
                    offset, n = struct.unpack_from(">QI", raw, pos)
                    pos += 12
                    result += old.read_bytes()[offset:offset+n]
                elif op == 2:
                    n, = struct.unpack_from(">I", raw, pos)
                    pos += 4
                    result += raw[pos:pos+n]
                    pos += n
                else:
                    self.fail("bad opcode")
            self.assertEqual(pos + 1, len(raw))
            self.assertEqual(bytes(result), new.read_bytes())

    def test_no_base_still_emits_full_hash(self):
        with tempfile.TemporaryDirectory() as temp:
            folder = Path(temp)
            target = folder / "Daydrift.apk"
            target.write_bytes(b"apk")
            version = folder / "version.json"
            version.write_text('{"versionCode": 20}')
            stage(version, target, folder / "empty")
            metadata = json.loads(version.read_text())
            self.assertEqual(metadata["apkSize"], 3)
            self.assertEqual(metadata["apkSha256"], hashlib.sha256(b"apk").hexdigest())
            self.assertNotIn("delta", metadata)

    def test_hot_ui_bounds_and_valid_defaults(self):
        raw = Path("hot-ui/hot-ui.json").read_bytes()
        validate(raw)
        for field, value in [("schema", 2), ("headerRadius", -1), ("cozyCorners", [40, 1, 2, 3, 4]),
                             ("stickerWidth", 900), ("stickers", {"unknown": "AAAA"}),
                             ("stickers", {"peach": "AAAA"})]:
            data = json.loads(raw)
            data[field] = value
            with self.assertRaises(ValueError):
                validate(json.dumps(data).encode())

if __name__ == "__main__":
    unittest.main()
