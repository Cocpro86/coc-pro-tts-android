# Cóc Pro Voice – Android Offline Edition

Decision 15/12/2026: use VieNeu-TTS v3 Nano as the primary experimental model. Keep the separate package com.cocpro.tts and the navy/gold screen requested by the owner. No paid API, no mandatory VPS or PC. Existing Sherpa/VITS adapter is not Nano and must not be presented as cloning.

## Sources
- https://huggingface.co/pnnbao-ump/VieNeu-TTS-v3-Nano (Apache-2.0, preview; verify exact revision, licenses, NOTICE and file digests before distribution)
- https://docs.vieneu.io/docs/sdk/voice-cloning/
- https://pypi.org/project/vieneu/3.8.7/

## Staged implementation
1. Android reference picker, local private storage, duration validation and original sample playback. UI uses navy #111E2A, panel #213244 and gold #E1CA8B. Decorative waveform is labeled. Clone button disabled until a real runtime works. One reference slot initially; limit 64 MiB. Short speech sample 3–8 seconds recommended.
2. Run tools/nano_reference_test.py with SDK in an isolated developer environment and an authorized sample. Verify novel Vietnamese text, output, two distinct speakers and audible similarity. First-time SDK/model download needs internet; PC test does not satisfy Android acceptance.
3. Pin SDK source, model revision and SHA-256 of each graph and associated assets. Port preprocessing (MP3 decoding/crop, 16/24 kHz resampling, fbank), speaker encoder, codec encoder, reference encoder, optional denoiser, text normalization/phoneme frontend, duration predictor, flow estimator loop, decoder and constants to Android ONNX Runtime. Compare tensors and outputs against Python reference.
4. Store speaker embedding and style tokens with format/version metadata; validate dimensions and finite values. Load offline after restart. Use private storage and deletion; never auto-upload samples.
5. Advertise only verified usable voices through Android TextToSpeechService; handle cancellation, rate, long text and errors. Test with Coc Pro Truyen without replacing its existing engine until interoperability is demonstrated.

## Developer reference test (not a user requirement)
Install ffmpeg and Python dependencies in an isolated environment: pip install vieneu==3.8.7.
Run: python tools/nano_reference_test.py local-sample.mp3 generated.wav --authorized --start 0 --seconds 5
Use authorized local files; do not upload voice recordings or generated outputs to GitHub.

## Status
UI/reference import code and reference test script added; CI and actual reference inference not yet verified. Nano Android runtime and model download are not implemented. No V1.0 release. Existing V0.2 service stays fail-closed with no approved pack.
