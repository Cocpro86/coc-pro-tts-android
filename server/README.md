# Cóc Pro Voice Online — private Nano server (preview)
Single-owner authenticated API. Not a public multi-user service. Server stores the short authorized reference, and performs reference-conditioned inference on each request. No paid API. Native speed only; no claim of offline operation.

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
