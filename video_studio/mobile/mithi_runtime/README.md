# Mithi v2 Flash on Android (local companion runtime)

The Android app talks only to `127.0.0.1:8765`. The bridge is designed for Termux + Ubuntu proot because the published Mithi runner currently depends on Python/PyTorch/Transformers; it is not a native Android library.

## Important

This is an experimental compatibility path, not a verified one-tap APK runtime. Validate it on the target phone before promising reliable synthesis. PyTorch ARM64 wheels, CPU instruction support, memory use and runtime speed vary by Android device. The model itself is about 199 MB, but PyTorch and its dependencies require substantially more storage and RAM.

## Setup outline

1. Install Termux from its official F-Droid/GitHub distribution.
2. In Termux install proot-distro and create an Ubuntu environment.
3. Enter Ubuntu and install Python 3.10+, pip and required system libraries.
4. Download the official model from `Oomni/mithi-v2-flash` into a local model folder.
5. Install the exact dependencies from the model card: PyTorch 2.4+, Transformers 5+, safetensors, sentencepiece, numpy, soundfile, misaki, espeakng-loader, phonemizer-fork, spaCy and num2words.
6. Copy `mithi_local_server.py` into that model folder and run it with `python mithi_local_server.py`.
7. Keep Termux running while generating narration in Preet Sports Studio.
8. In the APK, test the Mithi connection; select Hindi and a male voice, then generate a short 10-second sample before long scripts.

The bridge binds only to localhost and has no API key, cloud service or external network listener. The first model download requires internet; inference itself is local.

## Roman Hinglish and pronunciation

Keep the editable script in Roman Hinglish. Before synthesis, provide a separate Hindi/Devanagari TTS text field for Mithi's Hindi mode. Preserve player names and English cricket terms carefully and preview pronunciation before generating the full narration.
