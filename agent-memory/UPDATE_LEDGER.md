# Update and Build Ledger

Append-only operational history. Newest entries go at the bottom. Never delete failed attempts.

## 2026-12-14 — Fullscreen and update infrastructure baseline
- Branch: `clone/stable-1.8.3`.
- Existing updater/release workflow and APK checksum/signing checks were recorded in root `CLONE_UPDATE_LOG.md`.
- Version 1.8.5 / code 21 CI run #182 succeeded; device in-place update/data persistence pending at that time.
- Later fullscreen commits: `6634865e59c5d7aeb97057c4dfe53b8c2300c85c`, `74973be5558a47083ec3196a4ae5897452384f20`, `5c6999f974b97b300c394b7d16a5dc71e2cdf591`, `0dbbe1cda37dabb260cbc089d9efd390ba9b8a09`, `7838ecee5ca18cbc9b55f97c6ac8d4a4df4804c4`.
- Outcomes/device evidence are detailed in `PROJECT_HISTORY.md`; do not infer unrecorded build success.

## 2026-12-14 — Signing identity rotation
- User-authorized fresh-install signing rotation was recorded.
- New CI identity fingerprint: `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Durable GitHub Actions secret names configured; secret values intentionally not stored.
- Earlier certificate `3b3b1794...` is historical and must not be confused with the key used by latest CI.
- Do not rotate again without explicit informed user authorization and device certificate comparison.

## 2026-12-15 — Public Telegram search implementation and failed CI attempts
- Branch: `clone/stable-1.8.3`.
- Feature commits recorded: `a9dee5149751e757a3dfe122d3a89e86038566ab`, `e3d8ffeaaca3420151667530a0a6c41bc29d9acc`, `f8ba5bb730b346d95b87c049f01cfa1b42776afb`.
- CI runs #214, #215, #216 failed at Kotlin compilation because TDLib `SearchPublicChats` required two constructor arguments; the type filter was missing.
- Latest fix commit: `0e14a3b7d4b24634716c291b973ea032807ca85f`, passing `null` as the second type-filter argument.
- Failure cause was a compile-time API signature mismatch, not a signing secret failure. Build #216 logs showed the permanent key restoration and fingerprint verification succeeded before compilation failed.

## 2026-12-15 — Build #217 succeeded
- Branch: `clone/stable-1.8.3`.
- Source SHA: `0e14a3b7d4b24634716c291b973ea032807ca85f`.
- Run ID: `49439356314`; URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49439356314
- Job ID: `152184487303`; conclusion SUCCESS.
- TDLib runtime download/checksum, permanent key restore, key fingerprint check, Gradle APK build, APK signature verification, artifact upload and Clone release publication all succeeded.
- Verified signing fingerprint: `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Artifact: `telegram-media-gallery-debug`, ID `16832727636`, 31,329,079 bytes, expiry 2027-03-15; digest `sha256:54f214cfcaf8712f52034fd9b9c454dcfbd6028dbb3e2847bdea945f8ff8e6d9`.
- Result: CI VERIFIED. Public channel search/join behavior on a physical phone remains NOT TESTED by CI.
- User report after the installation discussion: update completed without uninstall and previous data remained. Status USER-REPORTED; exact installed build/certificate not independently checked.
- Next: verify release metadata/version and ask user to test search, public username resolution, Join/Open, and data persistence with a normal in-place update. Do not ask user to uninstall.

## Template for every future attempt
### YYYY-MM-DD — Short task name
- Branch / starting SHA:
- User request:
- Source files inspected/changed:
- Commit SHA:
- VersionName / versionCode:
- Tests run and results:
- CI run ID / URL / job conclusion:
- Artifact ID/name / checksum / expiry:
- Signing fingerprint and comparison result:
- Device test: DEVICE-VERIFIED / USER-REPORTED / NOT TESTED:
- Failure details / root cause (include even if later fixed):
- Known risks / unfinished work:
- Next action:


## 2026-12-15 — Settings account buttons combined
- Branch: `clone/stable-1.8.3`.
- User request: combine the separate Add Telegram account and Connect/Open selected account buttons into one visible button.
- Source commit: `7bcc3e6745d39fff15a0f6b3432311de55d79620`; changed `MainActivity.kt`.
- UI behavior: one `Manage / Add Telegram account` button opens an account-actions dialog offering Add account or Open selected account. Existing account cards still select the active account.
- Version bump: 1.9.2 / versionCode 28; commit `cf735c74c6c9e15a96d3d90b46de07a413a23c89`.
- Tests/CI: pending. Device behavior: NOT TESTED.
- Risks: validate Compose compilation, dialog actions, account switching confirmation/password, add-account persistence and opening selected account.
- Next: run/inspect GitHub Actions; record success or exact failure.


## 2026-12-15 — Build #226 success and in-app updater report / UI scope policy
- Account action consolidation version 1.9.2 / versionCode 28 was built from Clone commit `cf735c74c6c9e15a96d3d90b46de07a413a23c89`.
- GitHub Actions Build #226 run ID `49442795078`; job ID `152196222892`; job conclusion SUCCESS. Run URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49442795078
- Build steps verified TDLib runtime, restored permanent signing key, verified signing identity, built APK, verified APK/checksum, uploaded artifact and published Clone update release.
- Artifact `telegram-media-gallery-debug`, ID `16835425130`, size 31,332,325 bytes, expires 2027-03-15; digest `sha256:1d64b4430164f71ccf762b0026385ba1f495897fd90e97a83fd045df6a2a7071`.
- User reports the in-app updater now downloads and applies updates successfully. Status USER-REPORTED / user-tested; preserve this behavior.
- User requested a strict UI-only boundary for future design changes, including work done through skills/connectors: change only what the user explicitly requests; do not touch unrelated UI or non-UI logic. Root `AGENTS.md` and `agent-memory/OPERATING_RULES.md` now contain this rule.
- UI change itself has not yet been confirmed by user on device.


## 2026-12-15 — Account-add flow corrected after screenshot/user clarification
- Branch: `clone/stable-1.8.3`.
- User clarified that the previous dialog with two choices was not wanted. Desired UX: one `＋ Add Telegram account` button only; tapping it starts a fresh account's phone-number login/OTP flow directly. No `Open selected account` action/button and no intermediate dialog. Existing account cards remain for switching among already-added accounts.
- UI source commit: `25fdcdf08195ab0d26f97bfdb234e6e06fd94c23`; removed dialog state/rendering and wired the single button directly to the existing `onAdd` callback.
- Existing callback creates a new account ID, persists the account list, makes it active and clears selected chat; the existing authentication screen is then shown for that account. Phone number and OTP verification proceed through the existing Telegram auth flow.
- Version bumped to 1.9.3 / code 29, commit `397a31c564e11d59ed619fb8a6bf9bbc17450745`.
- CI/device validation: PENDING / NOT TESTED.
- Scope: Settings account-action UI and version metadata only; no TDLib/auth/session/database logic intentionally changed. Stable branch untouched.


## 2026-12-15 — Fix new-account flow ordering (phone/OTP before account activation)
- Branch: `clone/stable-1.8.3`.
- User requirement: tapping the one Add Telegram account button must first show phone number entry; after submitting phone, verify Telegram OTP (and 2-step password if requested); only once authorization succeeds should the second account be added/active. No premature Account 2 row/Active status in Settings.
- Source change: `MainActivity.kt` stages a temporary account ID in `pendingNewAccountId`, switches to Telegram tab immediately, and creates/persists the account list entry only after auth reaches `TelegramAuthState.Ready`. New TDLib database/media paths remain isolated per temporary ID; existing account session paths unchanged.
- Source commit: `65b30e88778c36c6c0f124aefcdde660074ffe8f`.
- Version: 1.9.4 / code 30; commit `b19c13b4c217c45bf4e6f2db47cc859a5b158b4b`.
- Scope: account-add navigation/state only. No changes to Telegram authentication implementation, TDLib methods, or existing account-switch logic.
- CI: PENDING. Device validation: NOT TESTED.
- Next: build on Clone; verify tap Add -> phone input screen immediately, submit phone -> OTP screen, successful OTP -> account becomes listed/active and chats open. Verify cancel/error does not add a phantom account.


## 2026-12-15 — Build #243 success and mandatory build-link response rule
- Source commit: `b19c13b4c217c45bf4e6f2db47cc859a5b158b4b`; Clone branch `clone/stable-1.8.3`; version 1.9.4 / versionCode 30.
- GitHub Actions Build #243 run ID `49448207805`; URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49448207805
- Job `debug-apk`, job ID `152214778681`, conclusion SUCCESS. TDLib runtime verification, permanent signing key restore/verification, APK build, APK/checksum verification, artifact upload and Clone release publication all completed successfully.
- Artifact: `telegram-media-gallery-debug`, ID `16837665241`, size 31,329,733 bytes, expires 2027-03-15; digest `sha256:54f7bb9b4c72013576646dcf74b206530117095105331020f4590dfc3b4d1e3f`. Artifact ZIP: https://api.github.com/repos/offtamil3-max/Telegram-Media-Gallery/actions/artifacts/16837665241/zip
- Included change: new-account flow stages the account ID, opens phone-number login immediately, and only persists the new account after Telegram authorization reaches Ready. Existing account records/session paths remain intact.
- New user communication rule: every APK/build update response must include version + versionCode, included change summary, GitHub Actions run link, and artifact link if available; run link is required even for pending/failed builds so user can inspect status.


## 2026-12-15 — App lock modes, biometric unlock and chat pin confirmation
- Branch: `clone/stable-1.8.3`; version 1.9.5 / versionCode 31; version metadata commit `c35b5e1377b56aaffbbc954e9d8786239e1224d3`.
- User requested two updates: (1) app lock interface supporting full password, 4/6/8-digit PIN, pattern, plus fingerprint/face biometric unlock; (2) reliable chat pin/unpin behavior.
- Security files changed: `AppPasswordStore.kt` now records credential type alongside existing salted PBKDF2 hash while remaining backward-compatible with existing password hashes; `SecurityCredentialUi.kt` adds password/PIN/pattern setup and confirmation; `MainActivity.kt` uses biometric prompt for app unlock and adds biometric enable/disable setting; account-switch verification accepts the configured credential type. `gradle/libs.versions.toml` and `app/build.gradle.kts` add AndroidX Biometric 1.1.0.
- Biometric uses AndroidX BiometricPrompt with BIOMETRIC_WEAK and device credential fallback, allowing enrolled fingerprint or supported face biometrics exposed by Android. If a phone's face unlock is not exposed to Android BiometricPrompt, it cannot be used by third-party apps; password/PIN/pattern remain fallback.
- Pattern currently uses a 3x3 tap-sequence pad (minimum 4 unique dots), not a continuous drag gesture. Verify usability and consider upgrading to gesture-based pattern drawing if user expects Android-style draw gesture.
- Chat pinning: existing More/long-press Pin/Unpin menu and 10-chat client cap retained; TDLib `ToggleChatIsPinned` now returns success/error feedback to user. Existing TDLib position updates determine pinned section/order.
- Gateway pin change commit: `5239438aa9b39436a056a0a9a5fe8055db2f795c`; MainActivity pin feedback commit `54b023f64b0a1fafac46b4fbcbc3b1440eff966a`.
- Main security integration commit: `7510d755bec63e4e577e654eadcab452f953fe08`; biometric state callback correction `9b982f0c89b22e77c841b23e3ac479dfaa3b0add`; PIN selector correction `9c451fbbb2b1ae7bea3d7d5f6ac8212953707a24` and UI selection `d3eba5cfeec83e540a23484d800a8dbaecacc219`; credential UI file commit `d9b744596d91fe19eadbe2dfbc5033ecd2e10ce7`; store `c59bbace93e2454abf8f1360c5c7019a79168d00`; dependency commits `cbe0c0e1c77b2c2ee6849fcf70c000dc72b24942`, `d59d141f1110dd23eafce592a69405d197aa0df1`.
- Build/compile CI: PENDING. Device verification: NOT TESTED. No claims of biometric hardware compatibility until tested on the user's phone. Stable branch untouched.
- Next: run CI; resolve compile/test failures only on Clone. Test existing password migration, password/PIN/pattern setup and verification, biometric enrollment/auth/cancel/fallback, account switching with each credential, chat pin/unpin success/error, pin cap and pinned ordering.


## 2026-12-15 — Final security scope extension and version 1.9.6
- Added biometric confirmation as an option in the account-switch confirmation dialog, in addition to the configured password/PIN/pattern. Commit: `0eba5d3149aca7ce873d7a4eddbaff9b57580a4a`.
- Final release version is 1.9.6 / versionCode 32 (version metadata commit `35dbef0170f3556831e82dcddc403639a548a7ab`). This supersedes the intermediate 1.9.5/code31 value above; code31 build was in progress but did not include the final account-switch biometric option.
- Final CI run for code32: pending discovery/verification. Do not share an APK until exact final commit build succeeds and artifact/signature are checked.


## 2026-12-15 — Final v1.9.6 Build #270 started
- Final source/version commit: `35dbef0170f3556831e82dcddc403639a548a7ab`; version 1.9.6 / versionCode 32.
- GitHub Actions Build #270 run ID `49451629999`; URL: https://github.com/offtamil3-max/Telegram-Media-Gallery/actions/runs/49451629999.
- Job `debug-apk` ID `152226247162` is IN_PROGRESS at the Gradle APK build step. TDLib runtime verification, permanent signing-key restore and signing identity verification have succeeded. APK compile/signature/artifact steps have not yet completed. Artifact not yet available.
- This run includes the final security and pin feedback code plus versionCode 32. Do not distribute an earlier intermediate build.


## 2026-12-15 — Settings organization and legacy unverified account cleanup
- Branch: `clone/stable-1.8.3`; starting source based on the current Clone line at version 1.9.6 / code 32.
- User supplied screenshots showing two real phone-number account labels and generic legacy placeholder rows (Telegram account 2 / Telegram account 3). User explicitly identified the generic rows as never phone-verified dummy accounts and requested their removal; the real phone-number rows must remain.
- `MainActivity.kt` changes: Settings is reorganized into clean card sections; Security is a collapsible section containing password/PIN/pattern and biometric controls; App updates and Telegram accounts are separate ordered cards; account rows remain selectable and the Add Telegram account button remains available.
- Legacy cleanup: on loading the saved account list, generic placeholder labels matching `Telegram account N` are filtered out and the cleaned list is persisted. Real phone-number-labelled accounts are preserved. TDLib session/media directories are not deleted.
- Phantom prevention: a newly staged account is persisted only after the user has submitted a phone number for that staged account and TDLib reaches `Ready`; the verified phone number becomes its label. This prevents an unverified staged account from appearing as a saved account.
- Source commit: `982dcff40a111c5870e73983a85caabe6adc0deb`; version bump commit: `ff068fb4f8b2a44ebfc3825eea66e06371b16891`; version 1.9.7 / versionCode 33.
- Scope: requested Settings UI + narrowly required account-list migration/new-account persistence guard. No Telegram authentication implementation, TDLib APIs, existing phone-number sessions, storage paths, signing, package ID or Stable branch changes. Stable remains untouched.
- CI/build: queued/not yet verified at time of this entry. Device verification: NOT TESTED. Account cleanup removes only saved list entries with generic placeholder labels; it deliberately leaves any corresponding local directories untouched to avoid deleting user data.
- Next: verify Clone Actions for the exact version 1.9.7 commit, inspect APK signing fingerprint and artifact; then device-test that both phone-number accounts remain, dummy rows disappear, Security expands/collapses, and an unverified Add flow never creates a saved row.


## 2026-12-15 — Automatic biometric-first relock, long-video range streaming, per-account global search
- Branch: `clone/stable-1.8.3`; previous release 1.9.7 / code 33.
- User requested: require biometric first every time app is opened/resumed from Recents or backgrounded; show PIN/password fallback without requiring a biometric button; use the same protection on account switching; fix long-video playback exits; make public global search find lower-case titles and bare usernames across every logged-in account.
- Security changes in `MainActivity.kt`: when an app lock is configured and biometrics are enabled/available, the fingerprint/supported-face BiometricPrompt launches automatically on app entry; leaving the app (Activity ON_STOP) re-locks it; on return the prompt is launched again. If biometric is cancelled/fails, a clear `Use PIN / Password` fallback is shown. Account switching now launches biometric first; if unavailable/fails, the existing credential confirmation remains the fallback. Existing credential hashes and account session paths are preserved.
- Search changes in `NativeTdLibGateway.kt`: title queries are normalized case-insensitively; @username, t.me/username and bare username forms trigger exact public username resolution; every active account uses its own account-scoped gateway and search state.
- Video changes: `downloadMediaRangeBlocking` now accepts a TDLib cached downloaded prefix whenever it covers the requested byte interval, rather than requiring an exact matching downloadOffset; streaming range downloads use priority 1. Media3 HTTP read timeout raised from 30s to 120s, and player errors are surfaced with a retry control instead of silently leaving the viewer.
- Source commits: `12221b88b16c662e196399b8a04c344ed1b24af9` (auto biometric and relock), `6260d34b77a312c87563a296c80343eae04e5210` (biometric-first account switch), `e3f8cccf57c6316ace7a241ec842128f5e6e3284` (case-insensitive / username search), `de55fca0692ac6b4b26a98fab9d1904d457f3938` (TDLib byte-range coverage), `c4cd141213fe5a221def8225b6dc97a88504a741` (player timeout/error recovery), `9747bf7091e99198509565d307fb4803dbdd5d85` (version 1.9.8 / code 34).
- Previous Settings cleanup release 1.9.7 / code 33 CI Build #279 succeeded: run ID `49458023422`; artifact ID `16841756073`; expiry 2027-03-15; digest `sha256:fd86c0a3c78e607ab53985628c1e6e34934766df0138ceafb34a430b1cf43554`. This is not the current 1.9.8 build.
- Current 1.9.8 CI: not yet verified at the time of this entry. Device tests: NOT TESTED. Specifically verify app foreground/recent-app lock, biometric cancel/fallback, switching between two logged-in accounts, username/title global search on each account, and long-video playback/seeking.
- Scope: only requested security relock/account-switch, global public search, long-video streaming/player handling and version metadata. No package ID, TDLib DB/session paths, app data, folder/favourite data, signing identity or Stable branch changes.


## 2026-12-15 — User-reported account-switch, decoder, thumbnail and refresh defects; fix attempt v1.9.9
- Branch: clone/stable-1.8.3; starting installed build reported by user is v1.9.8 / code 34 (Build #288, run ID 49462443836, artifact ID 16843183414; CI SUCCESS; artifact expiry 2027-03-15; digest sha256:e60d9ddca8329243c17c87eae7c3d0f1a4a9e5fb8ed1ee72d44637e274f96312). User installed this build and supplied screenshots/device observations.
- USER-REPORTED issues: switching to second Telegram account initially displayed TDLib 400 Unexpected setTdlibParameters and later worked after app restart; 4K portrait 2160x3840 59.99fps H.264 playback failed with Media3 NO_EXCEEDS_CAPABILITIES; video grid showed text placeholders instead of thumbnails; pull-to-refresh appeared stuck and after refresh only one message remained / Video filter showed no matching messages despite older video files in channel.
- Source inspection: SetTdlibParameters was submitted whenever TDLib emitted WaitTdlibParameters and Retry resent it whenever client existed, without a one-request guard; a late error callback could overwrite a later auth state. Refresh cleared all current chat messages before the asynchronous latest-history request and requested only 50 items; request guard could return immediately when another history load was active. Video thumbnail requests were started from message history, but grid cells did not retry a missing thumbnail. Player used default MediaCodec selection and exposed the full decoder error.
- Fixes attempted: NativeTdLibGateway atomic guard for SetTdlibParameters, track whether TDLib is actually waiting for parameters, ignore stale setup errors after state advances, and do not resend parameters from an unrelated error state. Chat history requests now serialize with a Mutex and await TDLib callback (20s timeout); refresh requests latest 100 without clearing previously loaded media pages; load-more avoids concurrent duplicate requests. TelegramChatDetailsScreen refresh awaits completion then scrolls both media/file lists to top; grid items explicitly retry missing thumbnails through gateway.ensureThumbnail; Media3 now prefers software codecs and enables decoder fallback; unsupported-format error is translated to a readable 4K/60fps decoder message.
- Version bumped to 1.9.9 / code 35.
- Commits: gateway main change bb342ebd5bf9aebad8fa9c739f3b0f379879daa7; refresh timeout/retry guard 16b60927a68f8f5b2cc1784b2127c44f1b80d2a7; media/refresh UI 8eab9462b2eaa1ea02091602e7b483488caa4a8a; version a1469ad00d03a642e35e42de3f0ea467823e2cf2.
- CI for v1.9.9: pending at ledger time. Must inspect compile output; Media3 software codec selector API compatibility is specifically unverified until CI.
- Device tests: NOT TESTED for v1.9.9. Need verify switching to second account without app restart, 4K H.264 playback on device, thumbnail rendering, refresh spinner termination and retention of existing video items/filter.
- Scope: Clone only; package ID, signing config, account database/session directories, saved credentials, folders/favourites, existing update flow and Stable branch unchanged.


## 2026-12-15 — Global Search account-scope fix v1.10.0 / code 36
- User clarified priority: fix Global Search first and make it work on every Telegram account, especially the second account. Other user-reported regressions (active account reverting to main on app restart/Recents resume; pattern unlock then Telegram session stuck on Retry; chats not loading) are recorded but intentionally deferred until the user asks to move to the next priority.
- Source inspection found `TelegramChatsScreen` runs its search effect with only `normalizedQuery` as key. When switching to another account while the query text remains unchanged, Compose does not rerun the search; the second account therefore receives no search request/results. MainActivity already creates one NativeTdLibGateway per account and each gateway has its own publicSearchResults StateFlow, so the fix is to include active account ID in the search effect key and pass it into the screen.
- Global search previously used only `SearchPublicChats` / `SearchPublicChat`; it did not also search the selected account's known chat list. Added TDLib `SearchChats(query, 100)` and merge its chat results with public directory results in the same account-scoped result flow. The search result heading now reads `Global Search Results`.
- Changed files: `TelegramChatsScreen.kt` (added `searchScopeKey`, rerun effect on account ID + query, global results label); `NativeTdLibGateway.kt` (combine account-local known chats via `SearchChats` with public Telegram directory search); `MainActivity.kt` (pass activeId as searchScopeKey); `app/build.gradle.kts` version bump.
- Source commits: screen a1adc6a678e48b24d691b7af17df7ceed3a826d4; gateway ec435af8bbd3b8759fc681bcd12c0035e6d0ac35; MainActivity 1f911e49735d099c9336b8569f31d5a84270729d; version 18e948ffb3b44131d82057de635baa6652b7d7a4.
- Version 1.10.0 / versionCode 36. Build #299 run ID 49467473935 started for version commit; CI status in progress at ledger time. Must inspect build and artifact before sharing.
- Reference: TDLib SearchChats is documented as searching title and username of chats already known to that account; SearchPublicChats searches the public directory. These are combined; private chats/channels not accessible to that account cannot be returned by public directory search.
- Device tests NOT TESTED: run same query on main account and second account; switch accounts without changing query and verify results refresh for the selected account; test title/name and @username / t.me lookups; verify Join/Open actions.
- Deferred (not modified in this task): persist active account selection across process death/Recents; app lock/TDLib reinitialization on resume; retry/chat load failures. Do not claim these are fixed.
- Scope: Clone only; Stable unchanged; package ID and signing setup unchanged.


## Build #299 failure and correction — 2026-12-15
- Build #299 / run 49467473935 FAILED at `:app:compileDebugKotlin` in `NativeTdLibGateway.kt:492`.
- Exact cause from CI log: `TdApi.SearchChats` constructor in the bundled TDLib requires `(query: String, typeFilter: TdApi.SearchChatTypeFilter, limit: Int)`; implementation passed only `(query, limit)`. Signing certificate verification succeeded before compilation. APK verification/upload/release steps were skipped; no APK artifact exists for this run.
- Clone-only correction commit `b1a5b561e35440129fe27be0723dd5bf25313c9d`: pass `null` type filter and limit 100 (`TdApi.SearchChats(titleQuery, null, 100)`). This is a compile-signature correction, not a behavior test.
- Rebuild required. Keep version 1.10.0 / code 36 because no distributable APK was produced from failed run. Verify new run and artifact before reporting readiness.


## 2026-12-15 — Recents resume, TDLib database lock, account persistence and biometric retry (v1.10.1 / code 37)
- User-reported: after leaving the app in Recents and reopening, Telegram sometimes returns to the first account; the connection screen shows TDLib setup error 400 because `tdlib_primary/td.binlog` is already locked; Retry does not recover. User also reports biometric unlock is skipped on resume and PIN/pattern is requested instead.
- Screenshot evidence: TDLib reports `Can't lock file ... app_tdlib_primary/td.binlog, because it is already in use by current program`.
- VERIFIED IN SOURCE: `TelegramMediaGalleryApp()` is removed from composition while AppPasswordGate is locked, but its per-composition gateway map is discarded without closing the TDLib client. Recreating the screen constructs a second gateway against the same account database. Also `activeId` was initialized from `accounts.first()` and never persisted, so app recreation defaults to the first account. `onAuthenticationFailed()` incorrectly treated a retryable biometric mismatch as a terminal error and forced manual PIN fallback; the lifecycle observer had no ON_START retrigger for biometric prompt.
- Clone-only changes: add a process-wide account-keyed TDLib gateway registry so lock/unlock composition recreation reuses the existing client; persist the selected account ID in `telegram_accounts` preferences and restore it only when the saved ID still exists; retry biometric prompt on Activity ON_START after relock; keep Android's biometric prompt open after a non-matching biometric attempt instead of switching to PIN.
- Files: `MainActivity.kt`, `app/build.gradle.kts`, `agent-memory/UPDATE_LEDGER.md`, `agent-memory/NEXT_STEPS.md`, `CLONE_UPDATE_LOG.md`.
- Target version 1.10.1 / versionCode 37. Build and device validation pending. Global Search code is untouched. Stable branch untouched.
