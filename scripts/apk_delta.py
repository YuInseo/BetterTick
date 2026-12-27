"""Build a byte-exact delta between signed APKs (never re-sign on device)."""
import hashlib
import json
import struct
import sys
import zipfile
from pathlib import Path

BLOCK = 64 * 1024
MAGIC = b"DDP1"

def sha(data):
    return hashlib.sha256(data).hexdigest()

def chunks(path, data):
    # Reset chunk boundaries at ZIP entries so shifted but identical compressed
    # assets can be copied verbatim. Include headers, signing block and ZIP tail.
    with zipfile.ZipFile(path) as z:
        offsets = sorted({0, len(data), *(i.header_offset for i in z.infolist())})
    for start, end in zip(offsets, offsets[1:]):
        for pos in range(start, end, BLOCK):
            yield pos, data[pos:min(pos + BLOCK, end)]

def build(base, target, patch):
    old, new = base.read_bytes(), target.read_bytes()
    index = {sha(block): pos for pos, block in chunks(base, old)}
    with patch.open("wb") as out:
        out.write(MAGIC + struct.pack(">Q", len(new)))
        for _, block in chunks(target, new):
            pos = index.get(sha(block))
            if pos is not None and old[pos:pos + len(block)] == block:
                out.write(struct.pack(">BQI", 1, pos, len(block)))
            else:
                out.write(struct.pack(">BI", 2, len(block)) + block)
        out.write(b"\x00")
    # A delta must save enough to justify hashing and reconstruction.
    if patch.stat().st_size >= len(new) * 0.85:
        patch.unlink()
        return None
    return dict(baseSha256=sha(old), sha256=sha(patch.read_bytes()),
                size=patch.stat().st_size, name=patch.name)

def stage(version, target, previous_dir):
    metadata = json.loads(version.read_text())
    data = target.read_bytes()
    metadata.update(apkSha256=sha(data), apkSize=len(data))
    metadata.pop("delta", None)
    base = previous_dir / "Daydrift.apk"
    old_metadata = previous_dir / "version.json"
    if base.is_file() and old_metadata.is_file():
        old = json.loads(old_metadata.read_text())
        code = old["versionCode"]
        if type(code) is int and 0 < code < metadata["versionCode"]:
            patch = target.parent / f"Daydrift-{code}-{metadata['versionCode']}.ddp"
            delta = build(base, target, patch)
            if delta:
                metadata["delta"] = dict(delta, baseVersionCode=code)
    version.write_text(json.dumps(metadata, indent=2) + "\n")

if __name__ == "__main__":
    stage(*(Path(p) for p in sys.argv[1:]))
