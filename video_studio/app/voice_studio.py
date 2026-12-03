"""Optional OmniVoice-powered voice cloning endpoints for Preet Voice Studio.

Install the optional stack from requirements-voice.txt. Model loading is lazy so
the existing cricket-video dashboard continues to work without OmniVoice installed.
"""
import asyncio
import importlib.util
import uuid
from pathlib import Path
from threading import Lock

from fastapi import APIRouter, File, Form, HTTPException, UploadFile
from fastapi.concurrency import run_in_threadpool
from fastapi.responses import FileResponse
from .config import settings

router = APIRouter(prefix="/api/voice", tags=["Preet Voice Studio"])
_model = None
_model_device = None
_model_lock = Lock()
_generation_lock = Lock()
VOICE_DIR = settings.data_dir / "voice_studio"
VOICE_DIR.mkdir(parents=True, exist_ok=True)

def _device_and_dtype(torch):
    if torch.cuda.is_available():
        return "cuda:0", torch.float16
    if hasattr(torch.backends, "mps") and torch.backends.mps.is_available():
        return "mps", torch.float16
    return "cpu", torch.float32

def _load_model():
    global _model, _model_device
    with _model_lock:
        if _model is not None:
            return _model, _model_device
        if importlib.util.find_spec("omnivoice") is None:
            raise RuntimeError("OmniVoice is not installed. Install video_studio/requirements-voice.txt on a machine with sufficient RAM/VRAM.")
        import torch
        from omnivoice import OmniVoice
        device, dtype = _device_and_dtype(torch)
        _model = OmniVoice.from_pretrained("k2-fsa/OmniVoice", device_map=device, dtype=dtype)
        _model_device = device
        return _model, _model_device

@router.get("/health")
def voice_health():
    installed = importlib.util.find_spec("omnivoice") is not None
    return {
        "ok": True,
        "feature": "omnivoice",
        "installed": installed,
        "model_loaded": _model is not None,
        "device": _model_device,
        "model": "k2-fsa/OmniVoice",
        "message": "Ready" if _model is not None else ("OmniVoice installed; model loads on first generation." if installed else "Optional voice runtime is not installed.")
    }

def _generate(text: str, ref_path: Path, ref_text: str | None, output_path: Path):
    model, _ = _load_model()
    kwargs = {"text": text, "ref_audio": str(ref_path)}
    if ref_text:
        kwargs["ref_text"] = ref_text
    # Serialize inference to avoid overlapping large model allocations.
    with _generation_lock:
        audio = model.generate(**kwargs)
    if not audio:
        raise RuntimeError("OmniVoice returned no audio.")
    import numpy as np
    import soundfile as sf
    sample = audio[0]
    if hasattr(sample, "detach"):
        sample = sample.detach().cpu().numpy()
    sample = np.asarray(sample).squeeze()
    if sample.size == 0:
        raise RuntimeError("Generated audio is empty.")
    sf.write(str(output_path), sample, 24000)
    return int(sample.shape[-1] / 24000)

@router.post("/generate")
async def generate_voice(
    text: str = Form(...),
    reference_audio: UploadFile = File(...),
    reference_transcript: str = Form(default=""),
):
    text = text.strip()
    reference_transcript = reference_transcript.strip()
    if not text:
        raise HTTPException(400, "Enter the text to speak.")
    if len(text) > 12000:
        raise HTTPException(413, "Text must be 12,000 characters or fewer.")
    content_type = (reference_audio.content_type or "").lower()
    if content_type not in {"audio/wav", "audio/x-wav", "audio/mpeg", "audio/mp3", "audio/ogg", "audio/flac", "audio/mp4", "audio/aac", "application/octet-stream"}:
        raise HTTPException(415, "Upload a WAV, MP3, M4A, FLAC or OGG reference recording.")
    raw = await reference_audio.read(20 * 1024 * 1024 + 1)
    if not raw or len(raw) > 20 * 1024 * 1024:
        raise HTTPException(413, "Reference audio must be under 20 MB.")
    job_id = uuid.uuid4().hex
    job_dir = VOICE_DIR / job_id
    job_dir.mkdir(parents=True, exist_ok=True)
    suffix = Path(reference_audio.filename or "reference.wav").suffix.lower()
    if suffix not in {".wav", ".mp3", ".m4a", ".flac", ".ogg", ".aac"}:
        suffix = ".wav"
    ref_path = job_dir / ("reference" + suffix)
    output_path = job_dir / "preet-voice-output.wav"
    ref_path.write_bytes(raw)
    try:
        seconds = await run_in_threadpool(_generate, text, ref_path, reference_transcript or None, output_path)
    except RuntimeError as exc:
        raise HTTPException(503, str(exc))
    except Exception as exc:
        raise HTTPException(500, f"Voice generation failed: {exc}")
    return {
        "ok": True,
        "job_id": job_id,
        "duration_seconds": seconds,
        "download_url": f"/api/voice/download/{job_id}",
        "message": "Voice generation complete."
    }

@router.get("/download/{job_id}")
def download_voice(job_id: str):
    if not job_id.isalnum() or len(job_id) != 32:
        raise HTTPException(400, "Invalid voice job ID.")
    path = (VOICE_DIR / job_id / "preet-voice-output.wav").resolve()
    if not path.is_relative_to(VOICE_DIR.resolve()) or not path.is_file():
        raise HTTPException(404, "Generated audio not found.")
    return FileResponse(path, media_type="audio/wav", filename="preet-voice-output.wav")
