# Telegram Media Gallery

Standalone native Android Telegram gallery and file browser.

## Current release line

- Android version name: 1.1.0
- Android version code: 3
- Same application ID is retained so signed updates can install over previous releases and preserve app-private TDLib login/database data.
- GitHub Actions reuses a stable debug signing key cache for repeat debug APK updates. Do not clear the repository Actions cache named `telegram-media-gallery-debug-signing-v1`.

## Implemented milestones

- Native Compose Material 3 application shell and bottom navigation.
- Telegram sign-in through TDLib authorization states.
- TDLib chat list, live chat updates, search and pagination.
- Chat detail screen with message history and media-type filters.
- TDLib media file ID extraction and download requests.
- Downloaded image preview / full image dialog.
- Media3 playback for downloaded video and audio files.
- ABI-specific APK outputs for arm64-v8a and armeabi-v7a to avoid bundling unnecessary native libraries.

## Build

GitHub Actions builds debug APKs. Download the APK matching the device ABI from the workflow artifacts:
- `app-arm64-v8a-debug.apk` for most modern Android phones.
- `app-armeabi-v7a-debug.apk` for 32-bit ARM devices.

The stable debug signing key cache is required for in-place updates. Android preserves the Telegram TDLib session only when the app is updated over the existing installation with the same signing key and app data is not cleared.

## Security

- Telegram API credentials are supplied using repository Actions secrets `TELEGRAM_API_ID` and `TELEGRAM_API_HASH`; never commit them.
- Telegram login codes and two-step passwords must never be logged or shared.
- Only files accessible to the signed-in Telegram account are available; protected-content restrictions are respected.
