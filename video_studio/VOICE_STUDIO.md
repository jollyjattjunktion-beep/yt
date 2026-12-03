# Preet Voice Studio (inside yt)

Preet Voice Studio is an optional module inside the existing `video_studio/` FastAPI application. It adds a mobile-friendly web page at `/voice` and API routes under `/api/voice`.

## Features
- Zero-shot voice cloning from a reference recording
- Hindi, Punjabi and Roman Hinglish text input (model language coverage varies)
- Optional reference transcript; OmniVoice can auto-transcribe when omitted
- 24 kHz WAV output with in-browser playback and download
- Lazy model loading so the existing cricket video dashboard works without the optional voice stack

## Install the optional runtime
From the `video_studio` directory, install the base app as usual, then install the optional voice dependencies:

```bash
pip install -r requirements-voice.txt
```

For NVIDIA GPUs, install the PyTorch build matching the machine's CUDA version first using the official PyTorch selector. OmniVoice downloads model weights on first use. A GPU with sufficient VRAM is recommended; CPU-only generation may be slow and memory-intensive.

## Open
Run the existing FastAPI app and visit:
- Cricket production dashboard: `/`
- Preet Voice Studio: `/voice`
- Voice runtime status: `/api/voice/health`

## API
`POST /api/voice/generate` accepts multipart form fields:
- `text`: target text
- `reference_audio`: speaker reference audio
- `reference_transcript`: optional exact transcript of the reference audio

The response includes a `download_url` for the generated WAV.

## Deployment note
The optional model dependencies are intentionally kept out of the default Render requirements because the existing web service may not have enough RAM/VRAM for model inference. The interface and endpoints are integrated, but voice generation will report that the runtime is missing until the optional stack is installed on a suitable self-hosted machine/worker. Do not install a large ML stack into the production Render service without checking its memory/disk plan first.

## Licensing and consent
OmniVoice source: https://github.com/k2-fsa/OmniVoice
Model: https://huggingface.co/k2-fsa/OmniVoice
Review the current model-weight license before commercial use. Only clone voices you own or have explicit permission to use.
