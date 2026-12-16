# Cóc Pro Voice — Android preview V1.0.0
Free Android app source. Current preview uses Android system Vietnamese TTS, speed 0.5x–2x, save voice preference, play/pause via stop, text chunking and local MP3/WAV preview.
**Not yet a complete voice-cloning app or Android system TTS provider.** File import is *preview only*; converting a voice recording into a synthesis voice requires licensed inference model, model runtime and explicit user agreement.
Coc Pro Cloud integration client source lives in cloud/CocProCloudVoice.kt but is not wired into preview: before enabling, register package vn.cocpro.voice in Firebase project coc-pro-truyen, add secure sign-in UI, and integrate Firebase dependencies.
CI builds an installable debug-signed preview artifact on GitHub Actions; **not** an owner-signed production APK. No emulator AutoTest.
Avoid embedding Gemini or Supabase service_role secrets in APK. Firebase public SDK config can be packaged only after registering the app.
