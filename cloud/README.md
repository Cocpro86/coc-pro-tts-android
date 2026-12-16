# Cóc Pro Cloud client for existing Voice online TTS Engine
This feature branch already includes the Android TextToSpeechService and the VieNeu/Nano Voice runtime. Do not replace that engine with a simplified demo.
The shared client is `app/src/main/java/com/cocpro/tts/CocProCloudAi.kt`. It is a Firebase-ID-token-protected **text AI guidance** client, not a voice clone or audio synthesis endpoint.
Before connecting it to the Voice UI, register Android package `com.cocpro.tts` in Firebase project `coc-pro-truyen`, initialize Firebase Auth, and retrieve an ID token from an authenticated user session. No Gemini API key or Supabase service key belongs in the APK. Backend quota: 20 per account/day and 200 shared/day, provisional.
