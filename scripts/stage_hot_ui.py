"""Validate and stage a data-only UI pack; no executable resources."""
import base64
import hashlib
import json
import struct
import sys
from pathlib import Path

def validate(raw):
    if len(raw) > 256 * 1024:
        raise ValueError("UI pack too large")
    data = json.loads(raw)
    def integer(value, lo, hi):
        if type(value) is not int or not lo <= value <= hi:
            raise ValueError("Invalid UI token")
    integer(data["schema"], 1, 1)
    corners = data["cozyCorners"]
    if len(corners) != 5 or corners != sorted(corners):
        raise ValueError("Invalid corners")
    for value in corners:
        integer(value, 0, 40)
    integer(data["headerRadius"], 0, 40)
    integer(data["stickerWidth"], 32, 64)
    integer(data["stickerHeight"], 16, 40)
    for key, value in data.get("stickers", {}).items():
        if key not in {"peach", "lavender", "sage", "ocean", "maple"}:
            raise ValueError("Unknown skin")
        image = base64.b64decode(value, validate=True)
        if not 33 <= len(image) <= 96 * 1024 or image[:16] != b"\x89PNG\r\n\x1a\n\x00\x00\x00\rIHDR":
            raise ValueError("Not a bounded PNG")
        w, h = struct.unpack(">II", image[16:24])
        integer(w, 1, 512)
        integer(h, 1, 512)

if __name__ == "__main__":
    raw = Path("hot-ui/hot-ui.json").read_bytes()
    validate(raw)
    revision = int(sys.argv[1])
    assert revision > 0
    Path("hot-ui.json").write_bytes(raw)
    Path("hot-ui-version.json").write_text(json.dumps(dict(schema=1, revision=revision,
        sha256=hashlib.sha256(raw).hexdigest())) + "\n")
