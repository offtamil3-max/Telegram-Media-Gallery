# Agent Operating Rules

## Branch and safety
- All ordinary work, experiments, fixes, version bumps, builds and releases go ONLY to `clone/stable-1.8.3`.
- `restore/stable-tmg-1.8.3` is protected READ-ONLY. No edits, merges, cherry-picks, resets, rebases, force-pushes, releases or automation to Stable without the user's explicit authorization in the current conversation for the exact tested scope.
- Never auto-promote Clone to Stable. Keep Clone history and all existing features.
- Before editing, inspect current branch/head, root `AGENTS.md`, this folder, affected source, workflow and latest CI status.

## Android update and user data
- Package/application ID must remain `com.offtamil.telegrammediagallery`.
- The user wants normal in-place APK updates: do NOT tell them to uninstall for routine updates. Preserve app-private data, Telegram login, TDLib database/session, password, accounts, folders, favourites and settings.
- Preserve the signing identity of the APK currently installed on the user's phone. Signing compatibility, not the folder/extraction method, determines whether Android accepts an in-place update.
- Latest CI used fingerprint `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388` in Build #217. An older recorded installed fingerprint was `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`; a user-authorized signing identity rotation was recorded on 2026-12-14. Do not casually change or infer the device's currently installed certificate. Before any future signing change, compare the actual installed APK certificate with the workflow key and stop on mismatch.
- User has reported a recent in-place update kept old data. This is USER-REPORTED, not proof that every future APK/key combination is compatible.
- Never generate a new keystore, rotate key, change application ID, clear app data, delete TDLib data, or suggest uninstalling as a workaround without explicit informed authorization.
- Never commit keystores, private keys, passwords, API tokens, OTPs or GitHub secret values.
- Increment versionCode for every distributable update. Keep versionName consistent.
- APK extraction location / folder organization does not itself affect Android update compatibility.

## Build/release gate
- Do not say APK is ready until GitHub Actions succeeds, the exact artifact exists, checksum is available, and APK certificate matches the intended installed-app identity.
- Record CI run ID/URL, commit SHA, artifact ID/name/expiry, app version/versionCode, APK checksum and signing fingerprint.
- CI success does not equal real-device validation. Ask user to test the actual behavior and record the result.
- On failure, inspect complete job logs, identify root cause, make the smallest Clone-only fix, increment versionCode if a new distributable is produced, rerun CI, and record both failure and success.

## Feature preservation and testing
- Never remove or weaken existing features to implement a new request.
- Review relevant architecture and tests before editing; make focused changes.
- Test compile/build and relevant automated tests. Include regression checks for login/session persistence, playback, image viewing, documents, folders, favourites, settings, account switching and updates as relevant.
- Mark unavailable physical-device checks as NOT TESTED.
- Public Telegram discovery only exposes public searchable channels. Private/invite-only channel discovery/joining requires a separate supported invite-link flow; do not promise otherwise.

## Required memory maintenance
- Every coding agent MUST read `agent-memory/README.md`, `PROJECT_HISTORY.md`, `OPERATING_RULES.md`, `UPDATE_LEDGER.md`, and `NEXT_STEPS.md`.
- After every attempt, append to UPDATE_LEDGER even if it failed or was abandoned. Record the exact cause and evidence; do not omit unsuccessful runs.
- Update NEXT_STEPS and root CLONE_UPDATE_LOG when status changes.
- Do not fabricate historical details. Mark uncertain items as unknown/pending and verify source/history where possible.


## Strict UI-only change boundary
- Any request to alter design, layout, styling, screen arrangement, labels, colors, typography, or UI/UX is UI-only unless the user explicitly says otherwise.
- This remains true when using skills, connectors, external tools, code generators, or another agent.
- Change only the precise UI elements/screens the user named or clearly pointed to. Do not redesign adjacent areas or add "helpful" extras.
- Do not touch non-UI logic, Telegram/TDLib, auth, sessions, database/storage, media behavior, APIs, permissions, dependencies, build/signing config, package ID, or navigation semantics for a UI-only task.
- Preserve all existing behavior. Do not hide/remove/disable functionality unless specifically requested.
- If a UI change requires non-UI modifications, stop and ask permission before proceeding.
- Inspect the diff for unrelated changes before commit and record the exact UI scope in the ledger.

## In-app update confirmation
- User reports the app's own in-app updater now downloads and applies updates successfully. Status: USER-REPORTED / user-tested, not independently reproduced by CI. Preserve this working flow; do not replace it or regress it during unrelated work.


## Required APK/build response to the user
For every APK/build/update request, always include all available items: (1) versionName and versionCode, (2) exact changes included, (3) GitHub Actions build/run URL so the user can inspect status, and (4) artifact/download URL if successfully uploaded and still available. The run link is mandatory even while running or after failure. Clearly label queued/in progress, failed, or succeeded. Do not claim ready until artifact and signature checks are confirmed. Never guess links or version data; verify them from the exact commit/run.
