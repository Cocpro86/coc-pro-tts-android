# Cóc Pro Voice V1.0 — Cloud integration foundation
Repository currently contains no Android application/Gradle project, so no installable APK can be built yet.
`cloud/CocProCloudVoice.kt` is an integration source file for the future Android app.
It authenticates with an existing Firebase session and calls coc-pro-ai-v1 using no embedded secret.
Only text-based analysis prompts are currently supported; raw MP3 upload, cloning and audio synthesis are not implemented by the Cloud endpoint.
Shared backend: https://ojurbbilutcblibtjkqx.supabase.co/functions/v1/coc-pro-ai-v1
Limits: 20 requests/account/day, 200 requests/day shared across both apps (provisional, within available external provider quotas).
DO NOT embed sb_secret or Gemini API keys in Android. Never treat this source file as a completed V1.0 APK.
