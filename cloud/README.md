# Cóc Pro Voice — Cloud Auto Connect Foundation

Android branch `feature/voice-online` retains its original Nano reference preparation, Android TextToSpeechService, optional private HTTPS Nano server and Sherpa ONNX runtime.

## New in preview v0.3.1
- "Cóc Pro Cloud" panel can sign in once using an existing **email/password Firebase account** from project `coc-pro-truyen`. It uses the publicly documented Firebase Identity Toolkit REST API and refresh-token endpoint, NOT a privileged Gemini/Supabase secret.
- Tokens are encrypted with Android Keystore AES/GCM and refreshed on demand. The password is not stored. Sign-out clears the session.
- Status check (no Gemini usage) and AI text-only advice about sample selection are available from Coc Pro Cloud.
- AI **does not listen to, upload, analyze acoustic features of, or clone** imported MP3/WAV samples. Only a user-confirmed text summary of sample duration/readiness goes to Cloud.
- Android system TTS playback is a separate fallback for listening to typed text; does not create a cloned speaker or install one into Android.
- No automated emulator testing.
- Existing private Nano VPS is separate and optional; it requires a real compatible inference server, not the Supabase/Gemini Cloud endpoint.

## Sign-in limitation
Existing Google/Facebook-only users cannot use email/password without first linking an email credential in Cóc Pro Truyện. Later version can add native provider sign-in.
Firebase project's Web API key is a public project identifier, not a Gemini secret. No user passwords, private Supabase keys, audio samples or signed tokens should be committed.

Physical Android testing and actual VieNeu speaker-conditioned synthesis remain pending.
