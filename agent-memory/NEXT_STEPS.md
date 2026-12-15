# Next Steps

Update this file after every task/build attempt.

## Immediate next actions
1. Verify current Clone branch HEAD and source metadata; confirm `app/build.gradle.kts` versionName/versionCode and latest Clone release metadata.
2. Provide the Build #217 APK artifact/release to the user only after checking the actual release link and artifact details. Do not present a guessed APK URL.
3. User should install as a normal in-place update (do not uninstall first) and confirm app opens and existing Telegram login/session, password, accounts, folders, favourites and settings remain intact.
4. Ask the user to test the newly added search behavior on-device:
   - local channel/chat names match regardless of capitalization;
   - partial public channel name search;
   - exact `@username` lookup;
   - `t.me/username` lookup;
   - Join for non-member public channels, then open channel and browse media;
   - Open for already joined channels.
5. Record each device result in UPDATE_LEDGER and CLONE_UPDATE_LOG. If any failure occurs, capture exact screen/log behavior, inspect source, fix only Clone and rerun CI.
6. Confirm the currently installed APK signing certificate only if a reliable device-side certificate readout is available. Build #217 used fingerprint `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`; do not rotate or silently change it.
7. Continue feature-by-feature regression checks. Keep all work on Clone.

## Known pending / not yet device-verified
- Public Telegram channel search and Join/Open UX after Build #217.
- Real-device verification of user data persistence for the exact Build #217 APK, despite the user's general report that a recent update preserved data.
- Verify fullscreen landscape/cutout behavior on the user's device if it has not been tested against the latest relevant build.
- Check image browsing/swipe, document opening, video playback/streaming, slow motion, folders, favourites, account switching, password and settings during regression testing as relevant.

## Do not do
- Do not uninstall the app as a routine update step.
- Do not clear app storage or TDLib directories.
- Do not change package ID or signing key.
- Do not modify Stable or promote Clone without explicit exact-scope approval.
- Do not claim device tests passed based only on GitHub Actions.
- Do not remove existing features to get a green build.
- Do not commit secrets or private signing material.


## Latest task — account actions UI
- Clone now has one visible `Manage / Add Telegram account` button; dialog offers Add account and Open selected account. Existing account cards still handle account selection.
- Version 1.9.2 / code 28.
- Pending: CI build and on-device validation of dialog actions, account persistence, account switching/password confirmation and selected-account opening.
- Do not uninstall for update; preserve signing identity and user data.


## Latest build and user feedback
- Build #226 for v1.9.2 / code 28: CI SUCCESS. Run: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49442795078. Artifact ID: 16835425130.
- User reports the app's in-app updater can now download and apply updates successfully. Preserve and regression-test this path.
- Settings account-action consolidation is built; verify on device that the single button opens the dialog, Add account works, Open selected account works, and existing account switching remains intact.
- Enforce strict UI-only scope for future design tasks: only requested UI elements; no unrelated logic or screens. Ask before any necessary non-UI expansion.


## Latest correction — Add Telegram account flow
- Settings now shows one `＋ Add Telegram account` button only. It directly creates/selects a new account and opens the existing phone-number authentication flow; user verifies phone number and OTP, plus 2-step password if Telegram requests it.
- No intermediate dialog and no separate Open selected account button. Existing account cards remain for switching to accounts already added.
- Version 1.9.3 / code 29. CI and physical-device verification pending.


## Latest fix — phone verification before new account is committed
- Add Telegram account now stages a temporary account ID and switches straight to Telegram phone login screen. It does NOT add the new row to Settings immediately.
- Only after TDLib auth reaches Ready (phone/OTP and any requested 2-step password complete) is the new account added to saved account list.
- Version 1.9.4 / code 30. Build and physical-device tests pending.
- Test cancel/error path to ensure no phantom account row; test successful auth to ensure new account becomes visible/active and existing accounts remain intact.


## Build #243 — latest build link and artifact
- Version 1.9.4 / code 30, Clone commit `b19c13b4c217c45bf4e6f2db47cc859a5b158b4b`.
- Build #243 succeeded: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49448207805
- Artifact ZIP: https://api.github.com/repos/offtamil3-max/Telegram-Media-Gallery/actions/artifacts/16837665241/zip (artifact expires 2027-03-15).
- Included: Add Telegram account now goes directly to phone login; account is saved/listed only after successful Telegram authorization.
- Device test remains required: Add -> phone number -> OTP -> optional 2-step password -> new account appears Active only after successful auth.
- In every future APK/build response, include version, exact changes, run link, and artifact link.


## Latest security and chat pin changes — v1.9.5 / code 31
- Build the Clone branch and inspect full CI logs before sharing an APK.
- Test credential type selection, 4/6/8 PIN enforcement, password confirmation, 3x3 pattern confirm/unlock, old password hash compatibility, and account-switch verification.
- Test biometric enable prompt, app unlock via fingerprint and face where Android reports BIOMETRIC_WEAK available, cancel/failure behavior, and manual credential fallback. Do not claim face support on the user's model until verified; OEM face unlock may not be exposed to BiometricPrompt.
- Test pin/unpin from both overflow and long-press menus; verify Telegram confirms operation, correct toast feedback, pinned section/order update, unpin return to normal list, and 10-chat cap message.
- Version 1.9.5 / versionCode 31. CI/device validation pending.


## Final scope update
- Account switching also offers Biometric confirmation when enabled, alongside configured password/PIN/pattern.
- Final release target: v1.9.6 / versionCode 32. Verify final commit's Actions run and artifact; do not use any intermediate v1.9.5 artifact as the final release.


## Latest task — Settings cleanup v1.9.7 / code 33
- Clone-only changes: Settings now has ordered card sections; Security expands/collapses to show lock and biometric controls; App updates and Telegram accounts are separate sections.
- Legacy saved rows labelled generically as `Telegram account N` are removed from the saved account list on load; phone-number-labelled verified accounts are retained. Associated TDLib directories are intentionally not deleted.
- New account rows are persisted only after phone submission and TDLib authorization reaches Ready; the submitted phone number is used as the account label.
- Source commit: `982dcff40a111c5870e73983a85caabe6adc0deb`; version commit: `ff068fb4f8b2a44ebfc3825eea66e06371b16891`; version 1.9.7 / code 33.
- CI and physical-device verification pending. Verify exact Actions run, signing fingerprint, APK artifact, and in-place update safety. Do not uninstall or clear app data.


## Latest task — security relock, long-video streaming and account-scoped search v1.9.8 / code 34
- Clone commits: `12221b88b16c662e196399b8a04c344ed1b24af9`, `6260d34b77a312c87563a296c80343eae04e5210`, `e3f8cccf57c6316ace7a241ec842128f5e6e3284`, `de55fca0692ac6b4b26a98fab9d1904d457f3938`, `c4cd141213fe5a221def8225b6dc97a88504a741`, version commit `9747bf7091e99198509565d307fb4803dbdd5d85`.
- Version 1.9.8 / code 34.
- Biometric-first prompt auto-runs at launch/return, app relocks on ON_STOP; PIN/password fallback remains. Account switch biometric-first.
- Search now normalizes case and resolves bare usernames, @usernames and t.me links on active account gateway.
- Streaming accepts TDLib cached ranges that cover requested byte intervals; uses priority 1, 120s HTTP read timeout and player retry UI.
- CI pending; verify signing identity and artifact before release. Device test remains required.
- Regression tests: biometric on fresh launch and Recents return; fallback PIN/password; switch both accounts; search case variants and bare usernames on each account; play/seek long video; check photos/docs/folders/favourites/update flow unaffected.


## Latest user-reported regression set — v1.9.9 / code 35
- User installed v1.9.8 / code 34 (Build #288) and reported second-account TDLib 400 Unexpected setTdlibParameters on first switch, then success after app restart; 4K 2160x3840 60fps H.264 decoder NO_EXCEEDS_CAPABILITIES; video thumbnails missing; refresh spinner appears stuck and refresh loses older video results.
- Clone commits for attempted fixes: bb342ebd5bf9aebad8fa9c739f3b0f379879daa7, 16b60927a68f8f5b2cc1784b2127c44f1b80d2a7, 8eab9462b2eaa1ea02091602e7b483488caa4a8a, version bump a1469ad00d03a642e35e42de3f0ea467823e2cf2.
- Target version 1.9.9 / code 35. Run CI; fix compile issues before sharing APK.
- Check account switching initialization guard and stale callback handling; verify no TDLib auth/session paths changed.
- Check Media3 software decoder selector API/build compatibility and device codec fallback; 4K software decode may still exceed device performance. Do not promise guaranteed 4K decode without device testing.
- Verify refresh waits for history callback, keeps previously loaded media, fetches latest 100, returns scroll to top, and ends indicator; verify history timeout displays retryable error.
- Verify thumbnail IDs and ensureThumbnail requests actually produce thumbnailPath on device; if Telegram has no thumbnail metadata for some videos, inspect TDLib Video metadata before adding fallback.
- Device test all defects after CI: second-account switch without restarting app; 4K H.264 video; thumbnail grid; pull refresh while Video filter selected, confirm older items remain and spinner stops.
- No Stable edits; preserve signing identity, package ID and user data.


## Latest priority — Global Search for every account (v1.10.0 / code 36)
- User's current first priority is Global Search. They report it missing/nonfunctional on the second Telegram account. Fix is on Clone only.
- Root cause found: TelegramChatsScreen search LaunchedEffect was keyed only by query. On account switch with unchanged query, no search was issued for the new account. Each account already owns a separate NativeTdLibGateway and StateFlow.
- Added active account ID as searchScopeKey to rerun search on account change. Added TDLib SearchChats(query, 100) for chats known to the selected account, merged with SearchPublicChats/SearchPublicChat results. Heading renamed Global Search Results.
- Commits: a1adc6a678e48b24d691b7af17df7ceed3a826d4; ec435af8bbd3b8759fc681bcd12c0035e6d0ac35; 1f911e49735d099c9336b8569f31d5a84270729d; version 18e948ffb3b44131d82057de635baa6652b7d7a4.
- Version 1.10.0 / code 36. Build #299 run https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49467473935; inspect completion, signing identity, APK artifact and checksum before delivery.
- Device tests required: run same search query on main and second accounts; switch account while retaining same query and ensure search reruns; check joined and public channels, usernames and t.me links; test Join/Open actions.
- After Global Search is device-confirmed, ask/await user's priority to address account selection persistence, Recents resume/app lock, TDLib retry and chat loading. These were deliberately not changed in this task.

## Immediate next steps — v1.10.1 Recents / lock regression
1. Run GitHub Actions for Clone v1.10.1 / versionCode 37 and inspect the complete job result, APK signature and artifact.
2. Device test without uninstalling: select the second Telegram account, send app to Recents, reopen repeatedly; confirm selected account remains second and no TDLib `td.binlog` lock error appears. Also test app lock from Recents with fingerprint, a failed fingerprint retry, cancellation to PIN fallback, and successful unlock.
3. Confirm Global Search still works on both accounts; it was not modified in this change.
4. Keep any other account switching / retry / chat loading changes out of scope until these regressions are verified. Stable remains read-only.
