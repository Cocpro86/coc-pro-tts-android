# Cóc Pro Voice Online — private Nano server (preview)
Single-owner authenticated API. Not a public multi-user service. Server stores the short authorized reference, and performs reference-conditioned inference on each request. No paid API. Synthesis accepts speed 0.5–2.0 (default 1.0); actual SDK behavior still needs live verification. No claim of offline operation.

On Ubuntu 24.04 ARM64, test availability of wheels and actual inference before deploying:
```sh
sudo apt update
sudo apt install -y python3-venv ffmpeg libsndfile1 espeak-ng
cd server
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
umask 077
printf 'COC_VOICE_TOKEN=%s\n' "$(openssl rand -hex 32)" > .env
set -a; . ./.env; set +a
.venv/bin/uvicorn app:app --host 127.0.0.1 --port 8000 --workers 1 --limit-concurrency 4
```
Use an HTTPS reverse proxy with a valid certificate and your own domain, restrict request body to 1 MiB, configure rate limits and upstream timeout 180 seconds. Do not expose port 8000 to the Internet. Configure systemd with a dedicated non-root user and private data directory for persistent operation. Keep token in local .env, never in Git or chat. Do not configure paid services automatically.
Set the server HTTPS origin and token locally in the Android app. Explicitly consent to uploading the prepared voice clip. Use only authorized samples. Server data is retained until deleted; do not use it as a shared service.
Test first with two authorized 24 kHz mono PCM16 WAV samples, each 3–8 seconds, authenticated PUT /voices/{uuid} then POST /voices/{uuid}/synthesize with new text. Verify intelligibility, similarity, nonempty PCM, timing and DELETE. No provisioning or live test has been performed yet. Pin model revision/digests and verify distribution terms before production.

## API acceptance checks
Use the locally configured token for every request (Authorization: Bearer). PUT requires X-Voice-Consent: yes and a WAV body. GET /voices lists registered UUIDs (up to 32). POST /voices/{uuid}/synthesize accepts JSON such as `{"text":"Hôm nay trời đẹp.","speed":1.0,"format":"mp3"}` and returns audio/mpeg; omit format for raw mono PCM16 LE at 24 kHz used by Android TTS. Verify MP3 with ffprobe and listening, test speeds 0.5, 1 and 2, reject invalid speed/format, check missing or incorrect authentication returns 401, missing consent returns 400, and synthesis after DELETE returns 404. Test through HTTPS and never log tokens or reference audio. These are acceptance steps, not completed live tests.
