import array
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import threading
import time
import unittest
import urllib.request
import wave

import relay


class RelayTests(unittest.TestCase):
    @unittest.skipUnless(shutil.which("ffmpeg") and shutil.which("ffprobe"), "FFmpeg unavailable")
    def test_round_trip_synthetic_file_and_dedup(self):
        calls = []
        def provider(raw):
            calls.append(len(raw))
            return "테스트 자막"
        token = "test_token_1234567890_abcdefghijklmnop"
        server = relay.make_server(("127.0.0.1", 0), token, provider)
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            with tempfile.TemporaryDirectory() as d:
                path = Path(d) / "audio.m4a"
                subprocess.run(["ffmpeg", "-v", "error", "-f", "lavfi", "-i",
                                "sine=frequency=600:duration=22", "-c:a", "aac", str(path)], check=True)
                audio = path.read_bytes()
            key = hashlib.sha256(audio).hexdigest()
            url = f"http://127.0.0.1:{server.server_port}/v1/transcripts/{key}"
            with self.assertRaises(urllib.error.HTTPError) as err:
                urllib.request.urlopen(url)
            self.assertEqual(401, err.exception.code)
            headers = {"Authorization": "Bearer " + token, "Content-Type": "audio/mp4"}
            def request(data=None, endpoint=url):
                with urllib.request.urlopen(urllib.request.Request(endpoint, data=data, headers=headers), timeout=5) as res:
                    return json.load(res)
            other = url.rsplit("/", 1)[0] + "/" + "7" * 64
            with self.assertRaises(urllib.error.HTTPError) as wrong:
                request(audio, other)
            self.assertEqual(400, wrong.exception.code)
            self.assertEqual("running", request(audio)["state"])
            for _ in range(100):
                result = request()
                if result["state"] != "running":
                    break
                time.sleep(.05)
            self.assertEqual("ready", result["state"])
            self.assertEqual(2, len(calls))
            self.assertEqual("테스트 자막", result["lines"][0]["text"])
            self.assertEqual(0, result["lines"][0]["start_ms"])
            self.assertEqual(18000, result["lines"][1]["start_ms"])
            self.assertEqual(result, request(audio))
            self.assertEqual(2, len(calls))
        finally:
            server.shutdown()
            server.server_close()

    def test_quiet_cut_preserves_timeline(self):
        rate = relay.RATE
        samples = array.array("h", [3000] * (11 * rate) + [0] * rate + [3000] * (7 * rate))
        with tempfile.TemporaryDirectory() as d:
            p = Path(d) / "test.wav"
            p.write_bytes(relay.wav_bytes(samples.tobytes()))
            windows = list(relay.audio_windows(p))
        self.assertEqual(windows[0][0], 0)
        self.assertGreaterEqual(windows[0][1], 11 * rate)
        self.assertLess(windows[0][1], 12 * rate)
        self.assertEqual(windows[0][1], windows[1][0])
        self.assertEqual(windows[-1][1], len(samples))
        self.assertEqual(b"".join(x[2] for x in windows), samples.tobytes())


if __name__ == "__main__":
    unittest.main()
