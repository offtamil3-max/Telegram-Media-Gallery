# Telegram Media Gallery

A standalone Android app for browsing the signed-in user's Telegram chats and media, alongside local phone files.

## Milestones

- Step 2: Native Android project and Material 3 navigation shell; GitHub Actions debug APK build.
- Step 3: TDLib Android Java/JNI runtime, app-private TDLib directories, Telegram authorization state handling, phone/code/2-step password UI. Telegram API credentials are supplied at build time through repository Actions secrets `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`.
- Step 4: TDLib main chat-list loading, live chat update handling, chat title/type/unread preview models, search, and load-more UI.

## Planned modules

- Telegram chat and channel media browser
- Photos, videos, audio, documents and archives grouped by chat
- Gallery and full-screen image viewer
- Streaming video and audio playback
- Local device file browser
- Downloads, sharing and permission-aware file actions

## Technology

- Kotlin
- Jetpack Compose
- Material 3
- TDLib Java/JNI runtime
- Coroutines and StateFlow

## Security

- API credentials must remain in GitHub Actions secrets and must never be committed to source control.
- Login codes and 2-step verification passwords must never be logged or shared.
- Only media the signed-in account is allowed to access will be displayed. Telegram protected-content restrictions are respected.
