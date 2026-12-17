"""Private single-owner Nano voice server. Run behind HTTPS; never expose Uvicorn directly."""
import io
import os
import secrets
import subprocess
import threading
import uuid
import wave
from pathlib import Path
from typing import Literal

from fastapi import FastAPI, Request, HTTPException, Depends
from fastapi.responses import Response
from pydantic import BaseModel, Field

TOKEN = os.environ.get("COC_VOICE_TOKEN", "")
if len(TOKEN) < 32:
    raise RuntimeError("Set COC_VOICE_TOKEN to a random secret of at least 32 characters")
ROOT = Path(os.environ.get("COC_VOICE_DATA", "./private-voices")).resolve()
ROOT.mkdir(mode=0o700, parents=True, exist_ok=True)
os.chmod(ROOT, 0o700)
MAX_REF = 400_000
MAX_PCM = 24_000 * 2 * 120
app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)
lock = threading.Lock()
engine = None

def auth(request: Request):
    if not secrets.compare_digest(request.headers.get("authorization", ""), "Bearer " + TOKEN):
        raise HTTPException(401, "Unauthorized")

def model():
    global engine
    if engine is None:
        from vieneu import Vieneu
        engine = Vieneu(mode="v3nano")
    return engine

def path_for(voice_id: str):
    try:
        if str(uuid.UUID(voice_id)) != voice_id:
            raise ValueError()
    except ValueError:
        raise HTTPException(404, "Unknown voice")
    return ROOT / (voice_id + ".wav")

def verify_wav(data):
    try:
        with wave.open(io.BytesIO(data), "rb") as w:
            if (w.getnchannels(), w.getsampwidth(), w.getframerate()) != (1, 2, 24000):
                raise ValueError()
            if not 72000 <= w.getnframes() <= 192000:
                raise ValueError()
            if len(w.readframes(w.getnframes())) != 2 * w.getnframes():
                raise ValueError()
    except (ValueError, EOFError, wave.Error):
        raise HTTPException(422, "Expected 3–8 seconds of mono PCM16 WAV at 24 kHz")

def generate(reference, text, rate=1.0):
    import numpy as np
    tts = model()
    samples = np.asarray(tts.infer(text=text, ref_audio=str(reference), speed=rate), dtype=np.float32).squeeze()
    if samples.ndim != 1 or not samples.size or not np.all(np.isfinite(samples)):
        raise RuntimeError("Invalid model output")
    if samples.size > MAX_PCM // 2:
        raise RuntimeError("Audio exceeds limit")
    pcm = (np.clip(samples, -1, 1) * 32767).astype("<i2").tobytes()
    if not any(pcm):
        raise RuntimeError("Silent output")
    return pcm

@app.get("/health", dependencies=[Depends(auth)])
def health():
    return {"model": "v3nano", "api": 1, "loaded": engine is not None}

@app.get("/voices", dependencies=[Depends(auth)])
def list_voices():
    # Single-owner API: expose IDs only, never reference audio or filesystem paths.
    with lock:
        ids = []
        for path in ROOT.glob("*.wav"):
            try:
                voice_id = str(uuid.UUID(path.stem))
            except ValueError:
                continue
            if voice_id == path.stem and path.is_file() and not path.is_symlink():
                ids.append(voice_id)
    return {"voices": sorted(ids)}

@app.put("/voices/{voice_id}", dependencies=[Depends(auth)])
async def create_voice(voice_id: str, request: Request):
    # Stream and bound input before loading the model. Explicit consent required.
    if request.headers.get("x-voice-consent") != "yes":
        raise HTTPException(400, "Consent required")
    target = path_for(voice_id)
    data = bytearray()
    async for chunk in request.stream():
        data.extend(chunk)
        if len(data) > MAX_REF:
            raise HTTPException(413, "Reference too large")
    verify_wav(data)
    from starlette.concurrency import run_in_threadpool
    def create():
        with lock:
            if not target.exists() and len([p for p in ROOT.glob("*.wav") if not p.name.endswith(".tmp.wav")]) >= 32:
                raise HTTPException(409, "Voice limit reached; delete an unused voice")
            temp = ROOT / (voice_id + ".tmp.wav")
            try:
                temp.write_bytes(data)
                os.chmod(temp, 0o600)
                # A voice is registered only after real reference-conditioned inference succeeds.
                pcm = generate(temp, "Xin chào, đây là giọng đọc được tạo từ mẫu của bạn.")
                os.replace(temp, target)
                return Response(pcm, media_type="application/octet-stream")
            finally:
                temp.unlink(missing_ok=True)
    return await run_in_threadpool(create)

class Speech(BaseModel):
    format: Literal["pcm", "mp3"] = "pcm"
    text: str = Field(min_length=1, max_length=300)
    speed: float = Field(default=1.0, ge=0.5, le=2.0, allow_inf_nan=False)

@app.post("/voices/{voice_id}/synthesize", dependencies=[Depends(auth)])
def synthesize(voice_id: str, request: Speech):
    target = path_for(voice_id)
    with lock:
        if not target.is_file():
            raise HTTPException(404, "Voice not registered")
        pcm = generate(target, request.text, request.speed)
    if request.format == "mp3":
        try:
            encoded = subprocess.run(
                ["ffmpeg", "-nostdin", "-v", "error", "-f", "s16le", "-ar", "24000", "-ac", "1",
                 "-i", "pipe:0", "-c:a", "libmp3lame", "-b:a", "96k", "-f", "mp3", "pipe:1"],
                input=pcm, stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=30, check=True,
            ).stdout
        except (OSError, subprocess.SubprocessError):
            raise HTTPException(503, "MP3 encoder unavailable")
        if not encoded or len(encoded) > MAX_PCM:
            raise HTTPException(500, "Invalid MP3 output")
        return Response(encoded, media_type="audio/mpeg")
    return Response(pcm, media_type="application/octet-stream")

@app.delete("/voices/{voice_id}", dependencies=[Depends(auth)])
def delete_voice(voice_id: str):
    with lock:
        path_for(voice_id).unlink(missing_ok=True)
    return {"deleted": True}
