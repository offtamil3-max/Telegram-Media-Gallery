# Agent Memory — Telegram Media Gallery

This folder is the durable handoff/memory source for every coding agent working in this repository.

## Mandatory reading order
1. Read the root `AGENTS.md` first.
2. Read this file.
3. Read `agent-memory/OPERATING_RULES.md`.
4. Read `agent-memory/PROJECT_HISTORY.md` for prior decisions and events.
5. Read `agent-memory/UPDATE_LEDGER.md` for every recorded change/build outcome.
6. Read `agent-memory/NEXT_STEPS.md` before planning work.
7. Inspect the actual current Clone source, workflow, branch HEAD and latest CI run before editing. Memory is context, not proof that source still matches.

## Update this memory after EVERY work attempt
After each feature/fix/build attempt, successful or failed:
- Append an entry to `UPDATE_LEDGER.md` with date, branch, before/after commit, scope, files, tests, CI run URL/ID, result, failure reason, artifact/signature status, device validation, risks and next action.
- Update `PROJECT_HISTORY.md` only when a durable project decision/history item changes.
- Update `NEXT_STEPS.md` to reflect the actual remaining work.
- Update root `CLONE_UPDATE_LOG.md` as the human-readable release/change log.
- Commit the memory update on the Clone branch with the code changes it documents (or immediately after CI outcome is known). Never write secrets or personal credentials into Git.
- Record failures as carefully as successes; never erase or rewrite history to make a build appear successful.

## Evidence labels
Use these labels explicitly: VERIFIED IN SOURCE, CI VERIFIED, USER-REPORTED, DEVICE-VERIFIED, NOT TESTED, BLOCKED.
Never convert a user report into a CI/device verification claim. Never claim a feature is complete solely because code was committed.

## Current operating baseline
- Development branch: `clone/stable-1.8.3`.
- Protected reference branch: `restore/stable-tmg-1.8.3` (read-only).
- Package ID: `com.offtamil.telegrammediagallery`.
- Latest recorded source head: `0e14a3b7d4b24634716c291b973ea032807ca85f`.
- Latest checked workflow: Build #217, run `49439356314`, succeeded.
- Latest CI signing fingerprint: `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Latest artifact: `telegram-media-gallery-debug`, artifact ID `16832727636`.
- Latest app version expected from source: `1.9.1`, versionCode `27` (verify source/workflow metadata before relying on it).
- User's latest report: app update was installed without uninstall and old app data remained available. Record this as USER-REPORTED unless the exact installed APK/signature and device state are independently checked.
