# Project History and Handoff

## Project identity
- Project: Telegram Media Gallery / Telegram Media Player.
- Repository: `offtamil3-max/Telegram-Media-Gallery`.
- Android/Kotlin Multiplatform + Compose project; Telegram integration uses TDLib.
- Android package ID: `com.offtamil.telegrammediagallery`.
- User works primarily from an Android phone and prefers cloud/GitHub Actions builds.

## Branch history and workflow
- `restore/stable-tmg-1.8.3` is the protected Stable baseline and must remain read-only.
- `clone/stable-1.8.3` is the only normal development/build/release branch.
- Clone is the feature-testing line. A successful build or user approval of an individual change never authorizes Stable promotion.
- Root `AGENTS.md` contains repository governance and must be read first.

## Product goals and preserved capabilities
The user wants a Telegram-connected media manager/player with a file-manager-like browsing experience:
- Browse Telegram chats, groups, channels and Saved Messages.
- Organize and browse photos, videos and documents, with categories such as all photos/videos, recent, large videos, favourites and folders.
- Stream/play Telegram videos without requiring a prior full download where supported; use the existing player stack.
- Open photos and swipe through adjacent images; support document viewing and video playback controls including slow motion where already implemented.
- Preserve authentication, TDLib local database/session, app password, account state, folders, favourites and settings during updates.
- Preserve every already-working Clone feature when adding new features.

## Timeline of recorded work

### Earlier Clone update infrastructure
- In-app GitHub Releases update checker in Settings.
- User-approved APK download and Android Package Installer handoff through FileProvider.
- APK signing cache restoration with fail-safe behavior if key unavailable.
- APK checksum generation, artifact upload and Clone pre-release publication.
- Version 1.8.5 / versionCode 21 reportedly built in Actions run #182 (run ID `49296381241`); device in-place update/data preservation was pending at that point.
- Implementation commits recorded in root CLONE_UPDATE_LOG: `794db98028c2e02feae073daccb786984a50ab61`, `c25d6b1e1ab5761ec29df7e2bb776bbae64adc6e`, `35faa15a089b66353ca945123ad91bc607f5eb28`, `1147dd6ab967e4a76fa67f7ad71b90b4b035902d`, `821eda64d2a9a44cfd9d302f512113114dfee31a`, `1d1bfe0428c8524fab77d3ec960622770a60c607`, `038f0c7134a036cd1dbf0e338e7bbfe761e78ee7`.

### 2026-12-14 — Landscape fullscreen
- Fixed system-bar gaps caused by immersive handling being applied to Activity window rather than Compose Dialog's separate window. Source commit `6634865e59c5d7aeb97057c4dfe53b8c2300c85c`; version 1.8.6 / code 22 commit `74973be5558a47083ec3196a4ae5897452384f20`.
- Later changed fullscreen video default from FIT to ZOOM/Crop to fill the display; existing Fit/Crop control remains. Commit `5c6999f974b97b300c394b7d16a5dc71e2cdf591`; version 1.8.8 / code 24 commit `0dbbe1cda37dabb260cbc089d9efd390ba9b8a09`.
- Added landscape display-cutout handling on the actual Dialog window, using cutout layout modes by Android API level and black decor background for excluded areas. Commit `7838ecee5ca18cbc9b55f97c6ac8d4a4df4804c4`. Device/OEM validation remained necessary.
- User later reported fullscreen issue fixed. Treat as USER-REPORTED device result unless specific build/device evidence is attached.

### 2026-12-14 — TDLib initialization diagnostic
- User reported TDLib initializing indefinitely with no phone-number field after an update attempt.
- Source review found phone input waits for TDLib `AuthorizationStateWaitPhoneNumber`; generic parameter request errors were not surfaced.
- Change recorded: show `SetTdlibParameters` error and add retry without deleting/recreating TDLib database/session. Build/device outcome was pending in the previous log.

### 2026-12-14 — APK signing identity events (important chronology)
- Earlier installed Clone certificate fingerprint was recorded as `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`.
- A later user-authorized fresh-install/signing rotation was recorded. New keystore: `telegram-gallery-release.jks`, alias `telegramgallery`; RSA 4096, 10,000-day validity.
- Durable Actions secret names recorded: `ANDROID_SIGNING_KEYSTORE_BASE64`, `ANDROID_SIGNING_KEYSTORE_PASSWORD`, `ANDROID_SIGNING_KEY_ALIAS`, `ANDROID_SIGNING_KEY_PASSWORD`. Never request or expose their values.
- New certificate fingerprint verified by CI: `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Version 1.8.9 / versionCode 25 was recorded during that rotation; version 1.9.0 / code 26 followed for cutout fix; version 1.9.1 / code 27 followed for public channel search.
- The earlier 3b fingerprint is historical. Build #217 verified the 9fb key. Do not rotate again or claim current phone certificate independently verified without device evidence.

### 2026-12-15 — Public channel search
- User requested case-insensitive channel/chat name matching; public channel search by display name/partial name and username; resolving `@username` and `t.me/username`; Join if not a member, Open if already a member; join then open channel to browse media.
- Clone source changes recorded in:
  - `domain/model/TelegramChat.kt`: membership flag.
  - `data/telegram/NativeTdLibGateway.kt`: TDLib public search, exact public username resolution, JoinChat.
  - `MainActivity.kt`: state collection and callbacks.
  - `presentation/telegram/TelegramChatsScreen.kt`: case-insensitive local filter, debounce and public results UI.
- TDLib `SearchPublicChats` constructor compile issue fixed by passing second nullable type-filter argument.
- Latest source commit: `0e14a3b7d4b24634716c291b973ea032807ca85f`.
- Private/invite-only channel search is not supported by public search; invite-link joining is not included.

### 2026-12-15 — User's update-installation clarification
- User says a recent app update was installed without uninstalling and existing app data remained saved.
- User also clarified they sometimes extract the APK into a folder before opening/installing it; this file location/extraction method is not the cause of Android package update conflicts.
- Technical rule: in-place update compatibility depends on matching application ID and signing certificate plus a higher versionCode; extraction folder does not change signing identity.
- Record this as USER-REPORTED. Do not claim which exact APK was installed or independently verified unless confirmed.

## Current verified CI state
- Build #217, run ID `49439356314`, source branch `clone/stable-1.8.3`, source SHA `0e14a3b7d4b24634716c291b973ea032807ca85f`.
- Job `debug-apk`, job ID `152184487303`: completed SUCCESS.
- CI restored permanent signing key and verified fingerprint `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Gradle reported BUILD SUCCESSFUL; APK signature check passed against the expected fingerprint.
- Uploaded artifact: `telegram-media-gallery-debug`, artifact ID `16832727636`, 31,329,079 bytes, expires 2027-03-15.
- CI run URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49439356314
- Artifact archive URL: https://api.github.com/repos/offtamil3-max/Telegram-Media-Gallery/actions/artifacts/16832727636/zip
- Artifact digest: `sha256:54f214cfcaf8712f52034fd9b9c454dcfbd6028dbb3e2847bdea945f8ff8e6d9`.
- Build #217 is CI-VERIFIED. Physical-device tests of public channel search/join and other new behavior are NOT TESTED unless user separately confirms.


## 2026-12-15 — In-app updater user confirmation and UI-only scope rule
- User reports that downloading and installing an update through the app's own in-app update flow now works successfully. This is USER-REPORTED / user-tested; CI does not independently verify the phone's end-to-end installer flow. Preserve this working feature during future changes.
- New mandatory rule for all agents/tools/skills/connectors: when the user requests design/UI changes, modify only the exact requested UI elements. Do not touch unrelated screens, business logic, Telegram/TDLib, authentication, sessions, storage, media handling, APIs, dependencies, permissions, signing/build configuration or navigation behavior. If a UI request requires non-UI changes, stop and ask permission.
- Root `AGENTS.md` and `agent-memory/OPERATING_RULES.md` updated to enforce this boundary.


## 2026-12-15 — Account-add UX clarification
- The earlier combined `Manage / Add Telegram account` button and dialog with Add/Open options did not match the user's intent.
- Correct requirement: only one visible `＋ Add Telegram account` button. Tapping it immediately creates/selects a new account and presents the phone-number login/OTP verification flow. Do not show an intermediate choice dialog or an Open selected account button.
- Keep existing account cards for switching existing accounts. Existing per-account TDLib session/data paths remain unchanged.


## 2026-12-15 — Staged account creation until Telegram authorization
- Follow-up clarification: after Add Telegram account, phone entry must be the first screen; account 2 must not appear as Active before phone/OTP verification.
- Implementation stages the new account ID and navigates to Telegram auth. The persisted account list is updated only after TDLib reports authorization Ready. Existing account session and storage paths remain unchanged.


## 2026-12-15 — App security lock choices and chat pin feedback
- Added selectable app lock types: full password, 4/6/8-digit PIN, and 3x3 pattern (minimum four unique dots), stored as salted PBKDF2 hashes with credential-type metadata. Existing stored password hashes remain readable as legacy password type.
- Added AndroidX BiometricPrompt integration for fingerprint and supported face biometrics using BIOMETRIC_WEAK, with device-credential fallback and manual app-lock fallback. Hardware/OEM support must be verified on device; Android only exposes biometrics allowed by its BiometricPrompt class.
- Account-switch confirmation now accepts the configured password/PIN/pattern type.
- Chat list already exposed Pin/Unpin from overflow and long-press menus. TDLib pin result handling now reports success/failure to the UI while retaining existing pinned ordering and 10-item client cap.
- Version 1.9.5 / versionCode 31. Build and device testing pending.
