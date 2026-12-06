# Telegram Media Gallery

A fresh Android app project for browsing a user's own Telegram media and local phone files.

## Current milestone

Step 2: Native Android project and Material 3 navigation shell build successfully in GitHub Actions.

Step 3: Added the Telegram authorization state model, TDLib gateway contract, repository boundary, app-private storage directory preparation, and Telegram connection status screen. The native TDLib JNI runtime is not bundled yet, so actual sign-in is not available in this milestone.

### Planned modules

- Telegram account and media access through TDLib
- Gallery and full-screen image viewer
- Streaming video and audio playback
- Local device file browser
- Document and archive handling
- Downloads, sharing and permission-aware file actions

## Technology

- Kotlin
- Jetpack Compose
- Material 3
- MVVM / repository-based architecture (to be introduced as feature modules are added)
- Room, TDLib and Android Media3 are planned for later steps

## Important

Telegram login and media access are not implemented in this starter milestone. No API credentials or account secrets belong in the repository.


Build note: Telegram API credentials are supplied at build time through the repository Actions secrets `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`; they are not stored in source control.
