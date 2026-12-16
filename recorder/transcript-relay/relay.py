"""Single-owner Daydrift transcript relay. Put behind an HTTPS reverse proxy."""
from collections import deque
import hashlib
import hmac
import io
import json
import math
import os
from pathlib import Path
import re
import secrets
import shutil
import subprocess
import tempfile
import threading
import time
import urllib.request
import wave
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

MAX_UPLOAD = 256 * 1024 * 1024
MAX_SECONDS = 3600
RATE = 16_000
MAX_ROWS = 450
RETENTION_SECONDS = 24 * 3600
DAILY_LIMIT = 12
ROUTE = re.compile(r"/v1/transcripts/([0-9a-f]{64})")
LOCK = threading.Lock()
JOBS = {}
REQUESTS = deque()
SLOT = threading.BoundedSemaphore(1)


def media_duration(source):
    value = subprocess.check_output(
        ["ffprobe", "-v", "error", "-protocol_whitelist", "file", "-f", "mov", "-select_streams", "a:0",
         "-show_entries", "stream=duration:format=duration", "-of", "json", str(source)],
        stderr=subprocess.DEVNULL, timeout=30,
    )
    data = json.loads(value)
    if not data.get("streams"):
        raise ValueError("no audio")
    duration = float(data.get("format", {}).get("duration", "nan"))
    if not math.isfinite(duration) or duration <= 0 or duration > MAX_SECONDS:
        raise ValueError("duration")
    return duration


def quiet_boundary(frames):
    """Prefer a quiet 100ms near the boundary, between 10 and 18 seconds."""
    import array
    samples = array.array("h")
    samples.frombytes(frames)
    if __import__("sys").byteorder != "little":
        samples.byteswap()
    earliest, step = RATE * 10, RATE // 10
    threshold = 180
    for i in range(earliest, len(samples) - step, step):
        average = sum(abs(samples[j]) for j in range(i, i + step, 16)) / (step / 16)
        if average < threshold:
            return i + step // 2
    return len(samples)


def audio_windows(pcm_path):
    """Emit offsets in frames of the *original decoded timeline*, without overlap."""
    with wave.open(str(pcm_path), "rb") as wav:
        if wav.getframerate() != RATE or wav.getnchannels() != 1 or wav.getsampwidth() != 2:
            raise ValueError("unexpected format")
        total = wav.getnframes()
        start = 0
        while start < total:
            wav.setpos(start)
            raw = wav.readframes(min(RATE * 18, total - start))
            if not raw:
                break
            length = quiet_boundary(raw) if len(raw) // 2 == RATE * 18 else len(raw) // 2
            raw = raw[:length * 2]
            yield start, start + length, raw
            start += length


def wav_bytes(raw):
    file = io.BytesIO()
    with wave.open(file, "wb") as wave_file:
        wave_file.setparams((1, 2, RATE, 0, "NONE", ""))
        wave_file.writeframes(raw)
    return file.getvalue()


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def transcribe(raw):
    audio = wav_bytes(raw)
    boundary = secrets.token_hex(24)
    form = (
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"model\"\r\n\r\ngpt-transcribe\r\n"
        f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"clip.wav\"\r\n"
        "Content-Type: audio/wav\r\n\r\n"
    ).encode() + audio + f"\r\n--{boundary}--\r\n".encode()
    req = urllib.request.Request("https://api.openai.com/v1/audio/transcriptions", data=form, headers={
        "Authorization": "Bearer " + os.environ["OPENAI_API_KEY"],
        "Content-Type": f"multipart/form-data; boundary={boundary}",
    })
    # Standard api.openai.com URL; no provider URLs or API credentials from the phone.
    with urllib.request.build_opener(NoRedirect()).open(req, timeout=100) as res:
        result = json.loads(res.read(256 * 1024))
    return str(result.get("text", "")).strip()[:2000]


def silent(raw):
    import array
    samples = array.array("h")
    samples.frombytes(raw)
    if __import__("sys").byteorder != "little":
        samples.byteswap()
    return not samples or max(abs(sample) for sample in samples[::16]) < 120


def convert(source, provider=transcribe):
    media_duration(source)
    pcm = source.parent / "decoded.wav"
    subprocess.run([
        "ffmpeg", "-nostdin", "-hide_banner", "-loglevel", "error",
        "-protocol_whitelist", "file", "-f", "mov", "-i", str(source), "-map", "0:a:0", "-vn", "-ac", "1", "-ar", str(RATE), "-t",
        str(MAX_SECONDS), "-c:a", "pcm_s16le", str(pcm),
    ], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=120, check=True)
    lines = []
    for i, (begin, end, raw) in enumerate(audio_windows(pcm)):
        if i >= MAX_ROWS:
            raise ValueError("too many windows")
        if silent(raw):
            continue
        text = provider(raw)
        if text:
            lines.append({"start_ms": begin * 1000 // RATE, "end_ms": end * 1000 // RATE, "text": text})
    if len(json.dumps(lines, ensure_ascii=False).encode("utf-8")) > 1_400_000:
        raise ValueError("too much text")
    return lines


def cleanup_completed():
    cut = time.time() - RETENTION_SECONDS
    for key, (state, _, saved) in list(JOBS.items()):
        if state != "running" and saved < cut:
            del JOBS[key]
    # Bound in-memory transcript retention for a single-owner server.
    finished = sorted((at, key) for key, (state, _, at) in JOBS.items() if state != "running")
    for _, key in finished[:-40]:
        del JOBS[key]


def process(key, directory, provider=transcribe):
    state, rows = "failed", None
    try:
        rows = convert(Path(directory) / "source.m4a", provider)
        state = "ready"
    except Exception:
        pass  # Never log recordings, provider bodies, transcript text, or tokens.
    finally:
        shutil.rmtree(directory, ignore_errors=True)
        with LOCK:
            JOBS[key] = (state, rows, time.time())
            cleanup_completed()
        SLOT.release()


class Handler(BaseHTTPRequestHandler):
    def setup(self):
        super().setup()
        self.connection.settimeout(35)

    def log_message(self, *_):
        pass

    def reply(self, status, data):
        payload = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.send_header("Cache-Control", "no-store")
        self.end_headers()
        try:
            self.wfile.write(payload)
        except (BrokenPipeError, ConnectionResetError):
            pass

    def auth_key(self):
        match = ROUTE.fullmatch(self.path)
        if match is None:
            self.reply(404, {"state": "not_found"})
            return None
        raw = self.headers.get("Authorization", "").encode("utf-8")
        expected = ("Bearer " + self.server.pair_token).encode("utf-8")
        if not hmac.compare_digest(raw, expected):
            self.reply(401, {"state": "unauthorized"})
            return None
        return match[1]

    def reply_job(self, job):
        if job is None:
            self.reply(404, {"state": "not_found"})
            return
        state, lines, _ = job
        self.reply(202 if state == "running" else 200, {"state": state, "lines": lines or []})

    def do_GET(self):
        key = self.auth_key()
        if key is not None:
            with LOCK:
                cleanup_completed()
                job = JOBS.get(key)
            self.reply_job(job)

    def do_POST(self):
        key = self.auth_key()
        if key is None:
            return
        try:
            size = int(self.headers.get("Content-Length", ""))
        except ValueError:
            size = 0
        if not (0 < size <= MAX_UPLOAD) or self.headers.get_content_type() != "audio/mp4":
            self.reply(413, {"state": "size_or_type"})
            return
        with LOCK:
            cleanup_completed()
            existing = JOBS.get(key)
            now = time.time()
            while REQUESTS and REQUESTS[0] < now - RETENTION_SECONDS:
                REQUESTS.popleft()
            limited = len(REQUESTS) >= DAILY_LIMIT
            acquired = not limited and (existing is None or existing[0] == "failed") and SLOT.acquire(blocking=False)
            if acquired:
                JOBS[key] = ("running", None, now)
        if not acquired:
            if existing is not None and existing[0] != "failed":
                self.reply_job(existing)
            else:
                self.reply(429, {"state": "daily_limit" if limited else "busy"})
            return
        directory = None
        try:
            directory = tempfile.mkdtemp(prefix="daydrift-audio-")
            deadline = time.monotonic() + 600
            digest = hashlib.sha256()
            with open(Path(directory) / "source.m4a", "wb") as dest:
                remain = size
                while remain > 0:
                    if time.monotonic() > deadline:
                        raise ValueError("upload deadline")
                    data = self.rfile.read(min(remain, 64 * 1024))
                    if not data:
                        raise ValueError("incomplete body")
                    digest.update(data)
                    dest.write(data)
                    remain -= len(data)
            if not hmac.compare_digest(digest.hexdigest(), key):
                raise ValueError("invalid content key")
            with LOCK:
                REQUESTS.append(time.time())
            threading.Thread(target=process, args=(key, directory, self.server.provider), daemon=True).start()
        except (OSError, ValueError, RuntimeError):
            if directory is not None:
                shutil.rmtree(directory, ignore_errors=True)
            SLOT.release()
            with LOCK:
                JOBS.pop(key, None)
            self.reply(400, {"state": "invalid_audio"})
            return
        self.reply(202, {"state": "running"})


def make_server(address, token, provider=transcribe):
    if not re.fullmatch(r"[A-Za-z0-9_-]{32,128}", token):
        raise ValueError("Set DAYDRIFT_PAIR_TOKEN to a private random base64url value")
    server = ThreadingHTTPServer(address, Handler)
    server.pair_token = token
    server.provider = provider
    return server


if __name__ == "__main__":
    if not os.environ.get("OPENAI_API_KEY"):
        raise SystemExit("Set OPENAI_API_KEY on the server, not in the phone.")
    host = os.environ.get("DAYDRIFT_BIND", "127.0.0.1")
    port = int(os.environ.get("PORT", "8787"))
    with make_server((host, port), os.environ.get("DAYDRIFT_PAIR_TOKEN", "")) as app:
        app.serve_forever()
