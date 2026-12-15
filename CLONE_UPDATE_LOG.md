# Clone Update Log

## Current development line
- Branch: `clone/stable-1.8.3`
- Stable branch `restore/stable-tmg-1.8.3` remains protected and untouched.
- Keep this log updated for every Clone feature/fix and build.

## Existing Clone update system (implemented before this log was created)
- In-app GitHub Releases update checker in Settings.
- User-approved APK download and Android Package Installer handoff through FileProvider.
- APK signing cache restoration; build fails safely if the prior signing identity is unavailable.
- APK checksum generation, artifact upload, and Clone pre-release publication.
- Version 1.8.5 / versionCode 21 was built successfully in GitHub Actions run #182 (run ID `49296381241`); real-device in-place update/data-preservation test was still pending.
- Relevant implementation commits: `794db98028c2e02feae073daccb786984a50ab61`, `c25d6b1e1ab5761ec29df7e2bb776bbae64adc6e`, `35faa15a089b66353ca945123ad91bc607f5eb28`, `1147dd6ab967e4a76fa67f7ad71b90b4b035902d`, `821eda64d2a9a44cfd9d302f512113114dfee31a`, `1d1bfe0428c8524fab77d3ec960622770a60c607`, `038f0c7134a036cd1dbf0e338e7bbfe761e78ee7`.

## 2026-12-14 — Landscape video fullscreen insets
- Scope: fix only the top/bottom system-bar gaps when opening a video in landscape fullscreen.
- Root cause from source inspection: video playback is hosted in a Compose `Dialog`, which owns a separate Android window. Immersive system-bar handling was applied to `Activity.window`, leaving the Dialog window inset.
- Change: resolve the actual Compose Dialog window through `DialogWindowProvider` and apply immersive system-bar hiding / edge-to-edge fitting to that window; restore system bars when the player is disposed or returns to portrait.
- Source commit: `6634865e59c5d7aeb97057c4dfe53b8c2300c85c`.
- Version bumped for distributable Clone APK: `1.8.6`, versionCode `22`.
- Version commit: `74973be5558a47083ec3196a4ae5897452384f20`.
- Tests: pending GitHub Actions build and artifact verification. Real-device landscape playback test is still required.
- Separate pending user test: after installing this update, test in-place update/data preservation (do not uninstall first), including Telegram login/session, app password, accounts, folders and favourites. Do not mark this complete until user confirms results.
- Known limitation: immersive fullscreen behavior cannot be fully verified without running the APK on a physical Android device.

## 2026-12-14 — TDLib initialization diagnostics and retry
- User-reported issue: after attempting the 1.8.6 APK update, Android reported package conflict; the app then displayed TDLib initializing and no phone-number field.
- Confirmed source behavior: phone-number input is shown only after TDLib emits `AuthorizationStateWaitPhoneNumber`. The app was left in `WaitingForTdLibParameters`; parameter-request errors were previously ignored by the generic request handler.
- Change: surface the exact TDLib `SetTdlibParameters` error in the connection screen and add a retry action that resubmits parameters without deleting or recreating the TDLib database/session directories.
- Added signing certificate fingerprint output to the APK build artifact so it can be compared against the certificate of the currently installed app. This is diagnostic only; it does not change signing identity.
- Source commits and build result: pending.
- Version: 1.8.7 / versionCode 23.
- Important: the package conflict is not yet resolved. It strongly suggests Android rejected the APK because its signing certificate differs from the installed package, but the installed APK certificate must be compared before confirming. Do not uninstall or clear app data.
- User's post-update data-preservation test remains pending; the 1.8.6 APK was not successfully installed according to the user's screenshot.

## 2026-12-14 — Pin permanent signing identity to currently installed Clone
- User confirmed the newer Clone APK is already installed and Telegram phone-number registration/login has been completed in it; no need to recover or reinstall the older APK.
- The active installed APK signing certificate SHA-256 is `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`.
- Future APKs must use exactly this signing identity. The workflow now requires durable GitHub Actions secrets for the keystore and credentials, verifies the keystore certificate before building, and verifies the final APK certificate before artifact upload. It fails closed rather than generating/using a different key.
- Required repository Actions secrets: `ANDROID_SIGNING_KEYSTORE_BASE64`, `ANDROID_SIGNING_KEYSTORE_PASSWORD`, `ANDROID_SIGNING_KEY_ALIAS`, `ANDROID_SIGNING_KEY_PASSWORD`.
- Important setup dependency: these secrets must contain the exact private keystore corresponding to fingerprint `3b3b1794...`. The certificate fingerprint alone cannot recreate the private key. Until these secrets are configured with that matching keystore, future builds will intentionally stop.
- Existing installed app and its local data must not be uninstalled/cleared as a workaround.

## 2026-12-14 — Landscape video side-gap / fill mode
- User-reported issue: landscape video still leaves side gaps; requests the video image to cover the full screen.
- Source inspection: `PlayerView` supports both FIT and ZOOM; the initial mode was FIT, which preserves the entire frame and can leave empty bars when the video and screen aspect ratios differ. The existing Crop control toggles between FIT and ZOOM.
- Change: default fullscreen video resize mode to `RESIZE_MODE_ZOOM` (Crop/fill) so the video covers the display immediately; the existing control remains available to switch back to Fit.
- Source commit: `5c6999f974b97b300c394b7d16a5dc71e2cdf591`.
- Version: 1.8.8 / versionCode 24; version commit: `0dbbe1cda37dabb260cbc089d9efd390ba9b8a09`.
- Build/device test: pending. This change crops some edges of videos when aspect ratios differ; it does not stretch or distort the image.
- Signing identity remains pinned to the currently installed Clone certificate fingerprint `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`. Workflow refuses to publish an APK unless the signing identity matches.


## 2026-12-14 — Rotate Clone APK signing identity (user-authorized fresh install)
- User explicitly chose to uninstall the previously installed app and install a fresh APK signed with the newly generated keystore; this is a new signing identity and is not an in-place update of the previous installation.
- Durable GitHub Actions signing secrets were loaded successfully in workflow run #203. The verified keystore certificate SHA-256 fingerprint is `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Updated both pre-build and post-build signing fingerprint pins in `.github/workflows/android.yml` to the observed fingerprint. Stable branch remains untouched.
- Bumped Clone APK to version 1.8.9 / versionCode 25.
- Build and artifact verification: pending GitHub Actions run.
- Data note: uninstalling the previous app may remove local app data and its Telegram login session. Telegram cloud content remains in Telegram; local app-only data may not transfer.


## 2026-12-14 — Landscape camera cutout / black edge fullscreen fix
- User-reported issue after installing Clone APK 1.8.9: landscape video does not fill the full display at the camera-punch-hole / display-cutout edge; requested full-screen fill or black fill only in the unused edge.
- Source inspection: the in-app video is rendered by Media3 inside a Compose Dialog with a separate Android window. Existing immersive mode hid system bars on that window, but did not explicitly opt the window into display-cutout layout. The Dialog already has a black fullscreen Compose surface.
- Change: for landscape playback, set the actual Dialog window to `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` on API 30+ and `SHORT_EDGES` on API 28–29, keep edge-to-edge layout and immersive system bars, and set the window decor background to black so any remaining cutout/system-excluded edge is black rather than the previous grey background. Restore the previous cutout mode and system bars when leaving the player.
- Source commit: `7838ecee5ca18cbc9b55f97c6ac8d4a4df4804c4`.
- Version: 1.9.0 / versionCode 26; version commit: pending.
- Build and APK artifact/signature verification: pending GitHub Actions.
- Device validation: pending user test on the phone; OEM display-cutout policy can still constrain the exact edge-to-edge area.
- Stable branch remains untouched; all changes are Clone-only.


## 2026-12-15 — Case-insensitive local search and public Telegram channel discovery
- User-reported issue: chat/channel search required exact capitalization and only found channels already present in the account's chat list. Requested case-insensitive name matching, public username / t.me link lookup, and the ability to join a public channel from search before browsing its media.
- Change: trim local search input and apply case-insensitive title matching; add TDLib public-directory search by title/username, exact public username resolution for @username and t.me links, a separate public results section, and a Join action. After TDLib confirms joining, the channel is opened so its messages/media can load through the existing chat details screen.
- Public discovery is limited to chats/channels exposed by Telegram's public search API. Private or invite-only channels are not searchable by public username; invite-link joining is not part of this change.
- Version: 1.9.1 / versionCode 27.
- Source commit and CI/device validation: pending.
- Stable branch remains read-only; changes are Clone-only.


## 2026-12-15 — Build #217 success and persistent agent memory
- Latest Clone source commit built: `0e14a3b7d4b24634716c291b973ea032807ca85f`.
- GitHub Actions Build #217 / run ID `49439356314` succeeded. Job `debug-apk` ID `152184487303` completed successfully.
- CI verified permanent signing fingerprint `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`, Gradle APK build and final APK signature. Artifact `telegram-media-gallery-debug`, ID `16832727636`, digest `sha256:54f214cfcaf8712f52034fd9b9c454dcfbd6028dbb3e2847bdea945f8ff8e6d9`, expires 2027-03-15.
- Build URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49439356314
- The earlier CI failures #214, #215 and #216 were Kotlin compile failures due to the TDLib `SearchPublicChats` constructor requiring a second argument. Commit `0e14a3b7d4b24634716c291b973ea032807ca85f` added the nullable type-filter argument; #217 passed.
- User reports a recent update installed without uninstall and existing data remained. Status: USER-REPORTED; exact device APK/signing certificate and Build #217 data-preservation test are not independently confirmed.
- Version expected: 1.9.1 / versionCode 27; verify current source metadata before distribution.
- Device tests still required: local case-insensitive search, public partial-name search, @username/t.me lookup, Join/Open behavior, channel media browsing, and data/session persistence.
- Agent memory folder created: `agent-memory/` with README, operating rules, project history, append-only update ledger and next steps. Root `AGENTS.md` now requires every agent to read/update these records.
- Stable branch remains untouched. All documentation changes are Clone-only.


## 2026-12-15 — Combine account actions in Settings
- User requested reducing the two bottom account buttons (Add Telegram account and Connect/Open selected account) to one visible button.
- Change on Clone: replaced the two visible buttons with one `Manage / Add Telegram account` button. Tapping it opens an account-actions dialog with `Add account` and `Open selected account`; existing account cards remain available for selecting/switching accounts. Existing account-specific Telegram sessions, folders and favourites data paths were not intentionally changed.
- Source commit: `7bcc3e6745d39fff15a0f6b3432311de55d79620`.
- Version: 1.9.2 / versionCode 28; version commit: `cf735c74c6c9e15a96d3d90b46de07a413a23c89`.
- Build/device validation: pending GitHub Actions and user test. Stable branch remains untouched.


## 2026-12-15 — Build #226 and strict UI-only agent rule
- Settings account-action consolidation is included in Clone v1.9.2 / versionCode 28, source commit `cf735c74c6c9e15a96d3d90b46de07a413a23c89`.
- GitHub Actions Build #226 / run ID `49442795078` succeeded. Job ID `152196222892`. Run URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49442795078
- Artifact: `telegram-media-gallery-debug`, ID `16835425130`, digest `sha256:1d64b4430164f71ccf762b0026385ba1f495897fd90e97a83fd045df6a2a7071`, expires 2027-03-15.
- User reports in-app update download/install flow now works successfully. Preserve it and test it during future release changes.
- Agent policy updated: design/UI requests are strictly limited to the exact user-requested UI elements. No unrelated UI or non-UI changes; ask permission if broader changes are technically required.
- Stable branch remains untouched.


## 2026-12-15 — Correct account-add flow per user clarification
- User clarified the intended Settings behavior: exactly ONE visible account action button, labelled `＋ Add Telegram account`. No account-action dialog and no separate `Open selected account` button.
- Pressing Add Telegram account must create/select a new account and immediately enter the existing Telegram phone-number authentication flow; after phone number + OTP (and 2-step password if Telegram requests it), that new account becomes logged in. Existing account cards remain available for selecting existing accounts.
- Clone source UI commit: `25fdcdf08195ab0d26f97bfdb234e6e06fd94c23`. Version: 1.9.3 / versionCode 29, commit `397a31c564e11d59ed619fb8a6bf9bbc17450745`.
- Removed the intermediate Telegram accounts dialog and its Add/Open choices. Reused existing `onAdd` flow that creates a new account ID, persists account list, sets it active, and returns to the Telegram connection/auth screen.
- CI and device validation pending. Stable branch untouched.


## 2026-12-15 — New-account phone login must precede account activation
- User clarified the Add Telegram account flow: tapping the single button must immediately show phone-number entry; then Telegram OTP (and optional 2-step password); only after successful authorization should the new account appear in the account list/become a completed account. Do not show Settings with the new account already marked Active before phone verification.
- Fix: new account ID is now staged in `pendingNewAccountId`; Add action switches to Telegram tab (`tab=0`) and initializes its isolated TDLib session. The new account is persisted into the account list only after `TelegramAuthState.Ready`. Existing account records and session paths are untouched.
- Source commit: `65b30e88778c36c6c0f124aefcdde660074ffe8f`. Version 1.9.4 / versionCode 30, commit `b19c13b4c217c45bf4e6f2db47cc859a5b158b4b`.
- CI and device validation pending. Stable branch untouched.


## 2026-12-15 — Build #243 success (v1.9.4 / code 30)
- Change: Add Telegram account now stages a new account ID, immediately opens phone-number authentication, and persists/activates the account only after Telegram auth reaches Ready (phone + OTP + optional 2-step password).
- Source commit: `65b30e88778c36c6c0f124aefcdde660074ffe8f`; version metadata commit: `b19c13b4c217c45bf4e6f2db47cc859a5b158b4b`.
- GitHub Actions Build #243 SUCCESS: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49448207805
- Artifact: `telegram-media-gallery-debug`, ID `16837665241`, ZIP https://api.github.com/repos/offtamil3-max/Telegram-Media-Gallery/actions/artifacts/16837665241/zip; expires 2027-03-15; digest `sha256:54f7bb9b4c72013576646dcf74b206530117095105331020f4590dfc3b4d1e3f`.
- CI verified APK build/signature and artifact upload. Phone/OTP behavior still needs user device verification.
- Agent response rule: always provide version, included changes, run link and artifact link for each build/update; run link must be provided even when pending or failed.


## 2026-12-15 — App lock choices, biometric unlock and chat pin feedback (v1.9.5 / code 31)
- App lock setup now offers full password, 4/6/8-digit PIN, and 3x3 pattern with confirmation. Credentials remain stored as salted PBKDF2 hashes; legacy password hashes remain compatible.
- Added fingerprint / supported face biometric unlock via AndroidX BiometricPrompt (BIOMETRIC_WEAK), with Android device-credential fallback and manual app-lock fallback. Face support depends on whether the phone exposes face unlock to Android BiometricPrompt.
- Account switching uses the selected credential type too.
- Chat pin/unpin keeps existing More menu and long-press menu; TDLib result is now checked and success/error feedback is shown. Existing pinned sorting and 10-chat cap retained.
- Version 1.9.5 / code 31. CI and device validation pending. Stable branch untouched.


## 2026-12-15 — Final security release target v1.9.6 / code 32
- Added biometric confirmation option to account switching as well as app unlock. Commit `0eba5d3149aca7ce873d7a4eddbaff9b57580a4a`.
- Final version metadata: 1.9.6 / versionCode 32, commit `35dbef0170f3556831e82dcddc403639a548a7ab`. This supersedes intermediate v1.9.5/code31 metadata; do not distribute code31 as the final scope.
- Final build status pending; verify the exact code32 run and artifact before sharing.


## 2026-12-15 — Settings organization and verified-account list cleanup
- Version 1.9.7 / versionCode 33.
- Reorganized Settings into distinct Security, App updates and Telegram accounts cards; Security is collapsible.
- Removed legacy generic unverified placeholder account rows from the persisted account list while preserving phone-number-labelled accounts. Existing TDLib session/media directories are not deleted.
- New account persistence now requires a submitted phone number and TDLib authorization Ready; the phone number is retained as the account label.
- Clone source commits: `982dcff40a111c5870e73983a85caabe6adc0deb`, `ff068fb4f8b2a44ebfc3825eea66e06371b16891`.
- CI and device validation pending.


## 2026-12-15 — Security relock, long-video streaming and per-account global search
- Target version 1.9.8 / versionCode 34 on Clone.
- App-lock behavior: biometric prompt automatically appears first at app launch and after returning from background/Recents; app relocks when Activity stops. PIN/password fallback is shown after biometric cancellation/failure. Account switching requests biometric first and retains credential fallback.
- Global search: case-normalized title search and exact bare/@/t.me username lookup run through each active account's own TDLib gateway.
- Long video: TDLib byte-range validation accepts any downloaded prefix covering the requested range; range download priority raised; Media3 HTTP read timeout is 120 seconds; playback errors show a retry option.
- Commits: `12221b88b16c662e196399b8a04c344ed1b24af9`, `6260d34b77a312c87563a296c80343eae04e5210`, `e3f8cccf57c6316ace7a241ec842128f5e6e3284`, `de55fca0692ac6b4b26a98fab9d1904d457f3938`, `c4cd141213fe5a221def8225b6dc97a88504a741`, `9747bf7091e99198509565d307fb4803dbdd5d85`.
- CI and physical-device tests pending.


## 2026-12-15 — Regression fixes from user screenshots (v1.9.9 / code 35)
- User installed Clone v1.9.8 / code 34 (Build #288 succeeded; run https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49462443836; artifact ID 16843183414) and reported second-account TDLib setup error 400, unsupported 4K H.264 decoder, missing video thumbnails, and refresh spinner/history reset behavior.
- Clone-only code changes: TDLib parameter submission now guarded against duplicate/stale submissions; chat history refresh serializes and waits for the request, preserves previously loaded media, requests latest 100, and returns lists to top; missing thumbnails are explicitly retried; Media3 software codec preference and decoder fallback enabled.
- Source commits: bb342ebd5bf9aebad8fa9c739f3b0f379879daa7, 16b60927a68f8f5b2cc1784b2127c44f1b80d2a7, 8eab9462b2eaa1ea02091602e7b483488caa4a8a; version bump a1469ad00d03a642e35e42de3f0ea467823e2cf2.
- Target version 1.9.9 / versionCode 35. CI pending at time of update; device testing NOT TESTED. Media3 software decoder fallback requires compilation and device verification; 4K 60fps playback cannot be guaranteed if the device has no capable software decoder.


## 2026-12-15 — Global Search account scope (v1.10.0 / code 36)
- User requested Global Search be brought to the second account and work correctly on every account; this is the immediate priority. Account resume/lock/TDLib retry regressions are noted for a later pass and were not changed here.
- Root cause: TelegramChatsScreen LaunchedEffect depended only on normalizedQuery; switching account with the same query did not rerun the search. MainActivity owns one NativeTdLibGateway per account, each with isolated publicSearchResults.
- Fix: add selected account ID to search effect key; query reruns for each selected account. Search now combines TDLib SearchChats (known chats for current account) with SearchPublicChats and SearchPublicChat (public directory). Results label is Global Search Results.
- Source commits: a1adc6a678e48b24d691b7af17df7ceed3a826d4, ec435af8bbd3b8759fc681bcd12c0035e6d0ac35, 1f911e49735d099c9336b8569f31d5a84270729d, version bump 18e948ffb3b44131d82057de635baa6652b7d7a4.
- Target v1.10.0 / code 36. Build #299 run https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49467473935; status in progress at time of entry. Device validation not yet done.


## 2026-12-15 — Recents resume / TDLib lock / biometric retry fix
- User screenshot shows TDLib error 400: `td.binlog` already in use by current program after returning from Recents. Source analysis identified that AppPasswordGate removes TelegramMediaGalleryApp from composition on relock, discarding the local gateway map while the native TDLib client remains alive. Reopening creates another client for the same account database.
- Added process-wide account-keyed `TelegramGatewayRegistry` to reuse each account's NativeTdLibGateway across lock/unlock composition changes. No TDLib database path or Telegram session data is deleted or renamed.
- Persisted selected account ID in existing `telegram_accounts` preferences; restore the saved account only if it remains in the verified account list, avoiding automatic reset to the first account.
- Biometric unlock: relaunch biometric prompt on Activity ON_START after relock; `onAuthenticationFailed` now leaves the biometric prompt active for another attempt instead of forcing PIN fallback. Explicit cancellation/error continues to permit PIN/password fallback.
- Version 1.10.1 / versionCode 37. Build and physical-device validation pending. Global Search unchanged. Stable untouched.
