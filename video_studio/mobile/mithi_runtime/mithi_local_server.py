#!/usr/bin/env python3
"""Localhost-only HTTP bridge for the official Mithi v2 Flash Python runner.

Run from the downloaded Oomni/mithi-v2-flash model directory.
This server binds only to 127.0.0.1; it is not an internet-facing API.
"""
from http.server import BaseHTTPRequestHandler, HTTPServer
import json
import os
import tempfile

import torch
from run import Mithi

HOST = "127.0.0.1"
PORT = 8765
THREADS = max(1, min(4, int(os.environ.get("MITHI_THREADS", "4"))))

torch.set_num_threads(THREADS)
tts = Mithi(device="cpu")


class Handler(BaseHTTPRequestHandler):
    def _json(self, status, value):
        payload = json.dumps(value).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def do_GET(self):
        if self.path == "/health":
            return self._json(200, {"ok": True, "engine": "Mithi v2 Flash", "device": "cpu"})
        return self._json(404, {"error": "not found"})

    def do_POST(self):
        if self.path != "/synthesize":
            return self._json(404, {"error": "not found"})
        try:
            length = int(self.headers.get("Content-Length", "0"))
            if length <= 0 or length > 200_000:
                return self._json(400, {"error": "invalid request size"})
            payload = json.loads(self.rfile.read(length).decode("utf-8"))
            text = str(payload.get("text", "")).strip()
            lang = str(payload.get("lang", "hi"))
            voice = str(payload.get("voice", "satvik"))
            if not text:
                return self._json(400, {"error": "text is required"})
            if lang not in {"hi", "pa", "en"}:
                return self._json(400, {"error": "unsupported language"})
            if voice not in set(tts.voices):
                return self._json(400, {"error": "unknown voice"})
            audio = tts.synthesize(text, lang=lang, voice=voice)
            with tempfile.NamedTemporaryFile(suffix=".wav", delete=False) as tmp:
                temp_path = tmp.name
            try:
                tts.save(audio, temp_path)
                with open(temp_path, "rb") as audio_file:
                    data = audio_file.read()
                self.send_response(200)
                self.send_header("Content-Type", "audio/wav")
                self.send_header("Content-Length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)
            finally:
                if os.path.exists(temp_path):
                    os.unlink(temp_path)
        except Exception as exc:
            self._json(500, {"error": str(exc)})

    def log_message(self, fmt, *args):
        print("[Mithi localhost] " + fmt % args)


if __name__ == "__main__":
    print(f"Mithi v2 Flash local runtime listening at http://{HOST}:{PORT}")
    HTTPServer((HOST, PORT), Handler).serve_forever()
