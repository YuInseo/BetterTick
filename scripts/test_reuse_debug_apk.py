"""Keep the release shortcut conservative for stale, untrusted or corrupted artifacts."""
import hashlib
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import reuse_debug_apk as reuse


class CandidateTest(unittest.TestCase):
    def setUp(self):
        self.pr = dict(user=dict(login="owner"), head=dict(repo=dict(full_name="owner/repo"), sha="head"),
                       base=dict(ref="main", sha="base"), merged_at="now", merge_commit_sha="main")
        self.artifact = dict(name="debug-tree-42", expired=False, workflow_run=dict(
            id=1, repository_id=3, head_repository_id=3, head_sha="head"))
        self.run = dict(path=".github/workflows/ci.yml", event="pull_request", conclusion="success",
                        actor=dict(login="owner"), head_repository=dict(full_name="owner/repo"),
                        head_sha="head", head_commit=dict(tree_id="tree"))

    def lookup(self):
        with patch.object(reuse, "api", side_effect=[
                [self.pr], dict(artifacts=[self.artifact]), self.run]):
            return reuse.candidate("owner/repo", "main", "base", "tree", "42")

    def test_exact_match(self):
        self.assertIs(self.lookup(), self.artifact)

    def test_rebuild_on_mismatch(self):
        for data, key, value in (
            (self.pr["head"]["repo"], "full_name", "fork/repo"),
            (self.pr["user"], "login", "other"),
            (self.pr["base"], "sha", "stale"),
            (self.pr, "merge_commit_sha", "other"),
            (self.artifact, "expired", True),
            (self.artifact, "name", "debug-tree-41"),
            (self.run, "conclusion", "failure"),
            (self.run, "path", ".github/workflows/other.yml"),
            (self.run, "head_sha", "old"),
            (self.run["head_commit"], "tree_id", "wrong"),
        ):
            with self.subTest(key=key), patch.dict(data, {key: value}):
                self.assertIsNone(self.lookup())

    def test_apksigner_formats(self):
        digest = "a1" * 32
        for label in ("Signer #1", "V2 Signer", "V3 Signer", "V3.1 Signer"):
            line = f"{label}: certificate SHA-256 digest: {digest}"
            self.assertEqual({digest}, reuse.signer_digests(line))
        self.assertNotEqual({digest}, reuse.signer_digests(line + "\nSigner #2: certificate SHA-256 digest: " + "ab" * 32))
        self.assertFalse(reuse.signer_digests("no certificates"))

    def test_reject_corrupt_archive_and_unexpected_files(self):
        with tempfile.TemporaryDirectory() as d:
            archive, apk = Path(d) / "candidate.zip", Path(d) / "out.apk"
            with zipfile.ZipFile(archive, "w") as z:
                z.writestr("app-debug.apk", b"demo")
                z.writestr("other", b"unexpected")
            for digest in ("wrong", hashlib.sha256(archive.read_bytes()).hexdigest()):
                with self.assertRaises(ValueError):
                    reuse.validate(archive, {"digest": "sha256:" + digest}, apk, "42", "0.0.42")
                self.assertFalse(apk.exists())


if __name__ == "__main__":
    unittest.main()
