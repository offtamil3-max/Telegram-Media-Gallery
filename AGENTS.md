# Repository Agent Rules

## 1. Stable source and clone workflow

- `restore/stable-tmg-1.8.3` is the user's protected, trusted Stable source branch.
- Treat the Stable branch as READ-ONLY at all times.
- Never commit, edit, reset, rebase, merge into, cherry-pick into, force-push, delete, rename, or otherwise modify `restore/stable-tmg-1.8.3` unless the user gives a direct, explicit instruction in the current conversation to promote specified tested changes into Stable.
- All requested feature additions, removals, fixes, refactors, experiments, and routine builds must happen only on `clone/stable-1.8.3` (or a clearly named feature branch created from that clone branch).
- The user will test the Clone APK feature by feature. A change being implemented, committed, built, passing tests, or appearing complete does NOT authorize promotion to Stable.
- Never automatically sync, merge, cherry-pick, copy, or deploy Clone changes into Stable.
- Never infer permission to update Stable from phrases such as "fix it", "finish it", "build it", "make it stable", "update the app", or general approval of Clone work.
- Only a direct instruction from the user specifically authorizing promotion to Stable counts. If the instruction is ambiguous, ask first and do not touch Stable.
- Even after explicit promotion authorization, promote ONLY the exact feature(s) or commit(s) the user identified and tested. Do not promote other pending Clone changes.
- Before promotion, report the exact Clone commit(s)/features proposed for promotion and verify the requested scope. If the user's instruction already unambiguously identifies the exact tested change(s), proceed only with that scope.
- After an authorized promotion, keep the Clone branch intact as the ongoing development line. Do not delete or replace the Clone branch.
- Keep the Stable source as an unchanged rollback/reference point whenever promotion has not been explicitly authorized.

## 2. Mandatory agent behavior

- These rules apply to every coding agent, automation, workflow, script, and contributor operating in this repository.
- Do not decide independently that a feature is ready for Stable.
- Do not ask the user to repeat these rules; read and follow this file before every task.
- If a task could affect Stable, stop and ask for explicit authorization. No Stable write operation may happen without it.
- Do not let a CI workflow, release workflow, bot, or merge automation promote Clone changes into Stable automatically.

## 3. Android update safety

- Preserve the existing package/application ID, signing identity, and user data paths unless the user explicitly requests a separate installable app.
- Increment versionCode for each distributable update.
- Preserve Telegram authentication and TDLib session/database data.
- Do not claim an APK is ready until the GitHub Actions build succeeds and the APK artifact is verified.
- Do not remove existing features unless the user explicitly asks for their removal.
- Before editing, inspect the current clone branch and understand the affected code; make focused changes and run the available build/tests.
- Routine APK builds and downloads must be generated from the Clone branch, not the Stable branch.

## 4. Clone backup, retirement, and fresh-clone recovery

- A user request to "delete the Clone", "remove the Clone", or similar MUST NOT trigger immediate deletion of the Clone branch, files, commits, build artifacts, or its development history.
- Before retiring or replacing a Clone, first preserve its complete state in a separate backup/archive branch, for example `archive/clone-stable-1.8.3-<date-or-id>`, pointing to the exact current Clone HEAD. Never overwrite an existing archive branch.
- Also create or update a durable `CLONE_UPDATE_LOG.md` on the archive branch. Record the archived Clone HEAD SHA, archive date, all known feature additions/removals/fixes, important implementation decisions, relevant commits, build/test outcomes, known bugs, and unfinished work. Include links or exact refs where available. Do not claim a feature exists unless verified from the archived source/history.
- Preserve the entire Git history by keeping the archive branch. Do not squash, rewrite, force-push, or delete the archived history as part of retirement.
- Verify that the archive branch points to the intended Clone commit and that `CLONE_UPDATE_LOG.md` is committed and readable BEFORE taking any deletion or replacement action.
- Even after backup verification, do not delete the old Clone branch unless the user gives a separate, explicit instruction to delete it. If the user only says "delete the Clone", treat that as a request to prepare a safe retirement: archive and verify first, then stop and ask for explicit confirmation before deleting the old branch.
- If the user asks for a fresh Clone from Stable, create a NEW uniquely named Clone branch from the exact protected Stable ref `restore/stable-tmg-1.8.3`. Do not reset or repurpose the old Clone branch. Keep the archive branch intact.
- A fresh Clone must initially be an exact source copy of Stable. Do not silently carry over previous Clone changes during the initial copy.
- When the user later asks to bring selected previous work into the fresh Clone, consult `CLONE_UPDATE_LOG.md` and the archived source/history. Re-apply only the features, fixes, or commits the user explicitly selects, adapting them to the fresh Clone and validating each change. Never bulk-copy all old Clone work by default.
- If the user says to restore the previous Clone work, first identify what is in the archive and summarize the recoverable changes; then follow the user's stated scope. Preserve both the fresh Clone and archive so recovery remains reversible.
- Never modify Stable while archiving, creating a fresh Clone, or recovering selected work. Stable remains read-only unless the user separately gives explicit authorization for a specified promotion.

## 5. Clone feature completeness and future Stable promotion gate

- Treat the Clone branch as the complete development source of truth for all new features, fixes, UI changes, settings, and behavior until the user explicitly authorizes promotion.
- The user intends to add and test features incrementally on Clone. Do not ask the user to restate the Clone-only workflow or the preservation requirements for every later feature request.
- Every future feature request applies to Clone only by default. Keep existing Clone features working; do not silently remove, replace, weaken, or omit any previously added feature while implementing a new one.
- Maintain a verifiable feature/change inventory for Clone (update `CLONE_UPDATE_LOG.md` on Clone as work accumulates, recording feature scope, relevant commit SHAs, tests, build outcomes, known issues, and unfinished work). Verify the actual source before recording a feature as implemented.
- When the user eventually says the Clone is ready and explicitly asks to promote it to Stable, do NOT promote immediately. First perform a full source and behavior audit of the exact Clone state proposed for promotion.
- Compare the complete Clone feature inventory and source against the protected Stable baseline. Account for every Clone-only feature, fix, UI change, data migration, configuration, permission, dependency, and workflow change. No requested or working Clone feature may be left behind in Stable.
- Run all available automated tests, static/build checks, APK build and artifact verification, and targeted regression checks for existing features. Test critical user-data behavior, including in-place update/signing compatibility, Telegram login and TDLib session persistence, app password, account switching, folders, favorites, and settings whenever applicable.
- Record test evidence and results. Clearly list any untested behavior, environment limitation, unresolved bug, or risk. Never claim literal 100% verification when a behavior could not be tested.
- If any feature is missing, any regression is found, or a critical test is incomplete, stop promotion, fix it on Clone, rebuild, and repeat the relevant checks. Do not promote a partial set merely to meet a deadline.
- Only after the complete feature inventory is reconciled and all feasible required checks pass, summarize the exact commits/features and test evidence, then obtain the user's explicit authorization to promote that identified scope. A general statement that the Clone is ready is not by itself permission to write to Stable unless it clearly authorizes promotion.
- Promotion must preserve all verified Clone features and must never overwrite the protected Stable history or remove the Clone development branch. Keep a rollback path and verify the resulting Stable build independently.
- Until that future explicit promotion approval, Stable remains strictly read-only and all work remains on Clone.

## 6. Permanent APK signing identity (critical)
- The currently installed Clone line is signed with certificate SHA-256 fingerprint `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`. Treat this fingerprint as the required signing identity for all future in-place updates unless the user explicitly authorizes a new app identity / data migration.
- Never generate a replacement debug keystore, rotate signing keys, or publish an APK with a different certificate. A versionCode increase does not make a differently signed APK updatable.
- The Android build workflow must verify the keystore certificate fingerprint against the pinned value before building and fail closed on missing/mismatched keys.
- The signing keystore must be persisted durably in GitHub Actions secrets (base64-encoded keystore plus its password and alias credentials), not rely only on an evictable Actions cache. Do not commit keystore files, passwords, or private key material to Git.
- After the user configures durable signing secrets, restore that keystore for every build and verify the resulting APK certificate fingerprint equals the pinned value before uploading or publishing it.
- Never tell the user to uninstall the currently installed app to work around a signature mismatch; protect app-private Telegram session, password, account, folder and favourite data.
- If the required private key cannot be recovered from the currently active signing store/cache, stop and explain that a compatible in-place APK cannot be produced from the certificate alone. Do not silently switch signing identities.


## 7. Mandatory persistent agent memory (all agents)
- Before any work, read `agent-memory/README.md`, `OPERATING_RULES.md`, `PROJECT_HISTORY.md`, `UPDATE_LEDGER.md`, and `NEXT_STEPS.md` in addition to this root file.
- These files are the cross-agent handoff record. Do not rely only on chat history or assumptions.
- After EVERY implementation, test, build or release attempt, record the outcome in `agent-memory/UPDATE_LEDGER.md`, including failures and exact causes. Update `agent-memory/NEXT_STEPS.md` and root `CLONE_UPDATE_LOG.md` when status changes.
- Distinguish CI-VERIFIED, SOURCE-VERIFIED, USER-REPORTED, DEVICE-VERIFIED, NOT TESTED and BLOCKED. Never turn a user report into verified test evidence.
- Keep the ledger append-only; do not erase failed attempts or rewrite history to hide a failure. Never store passwords, tokens, OTPs, keystores or private key material.

## 8. Signing identity clarification — current Clone line
- Historical records below mention the earlier certificate `3b3b1794e36537ca0a5eb16519c357408f5bd2174965dd8e0543ec12e07dc0d5`. A user-authorized signing identity rotation was subsequently recorded on 2026-12-14.
- The latest CI-verified Clone APK (Build #217, run ID `49439356314`) was signed with and verified against `9fb67ba382f3b6b1db939d632ef148d6cd3e2bace5c5c24094a09f6ff678f388`.
- Treat the 9fb fingerprint as the latest CI signing identity, but do not assume it matches the APK currently installed on the user's physical device unless independently verified. Before future signing changes, compare the actual installed certificate and stop if uncertain.
- The user's current requirement is in-place updating without uninstalling and without losing app data. Never suggest uninstalling/clearing data as a routine workaround. APK extraction location/folder does not determine update compatibility.
- For every new APK, preserve the installed app's signing certificate, package ID and data paths; increment versionCode; verify APK certificate before release.


## 9. Strict user-scoped UI/design changes (critical)
- When the user asks to change APK/app design, appearance, layout, styling, UI/UX, or visual organization — including when using any skill, connector, agent, or external design tool — treat the request as a UI-only task by default.
- Modify ONLY the exact screen, component, control, text, spacing, color, typography, layout or interaction explicitly requested by the user. Do not redesign neighboring screens or make unsolicited improvements.
- Do NOT change business logic, Telegram/TDLib behavior, authentication, account/session handling, database/storage paths, file/media handling, permissions, networking, APIs, dependencies, build/signing configuration, package ID, navigation semantics, or other non-UI code as part of a UI-only request.
- Preserve every existing function and behavior. A visual change must not remove, hide, disable, or weaken existing functionality unless the user explicitly asks for that exact behavior change.
- Do not infer extra changes from a screenshot or design reference. Reproduce only the specific requested change; keep all other visible and hidden behavior unchanged.
- If the requested UI change cannot be implemented without touching non-UI logic or changing behavior, STOP and explain the dependency. Ask for permission before expanding scope.
- Before editing, list the exact UI files/components in scope and inspect them. After editing, review the diff to ensure unrelated files/logic were not changed. Record scope and verification in Agent Memory and CLONE_UPDATE_LOG.
- This rule applies equally to work performed through skills, connectors, code generators, design tools, and other agents. Tool choice does not grant permission to expand scope.


## 10. Mandatory build/update response format for the user
- Whenever the user asks for an APK/build/update, or a new APK is produced, the response MUST include: app versionName + versionCode; a concise exact list of changes included in that build; GitHub Actions run/build link; and the APK artifact/download link when the artifact exists and is not expired.
- The GitHub Actions run link is mandatory even when the build is still queued/running/failed, so the user can open it and see the live status/conclusion. State the actual status accurately.
- If build is pending/running, say APK is not ready and provide the run link. If failed, say failed, summarize the failure and provide the run link. If successful, provide the run link plus artifact link and artifact expiry when known.
- Never invent a run URL, artifact URL, version, change list, or success status. Retrieve/verify the exact run and artifact for the exact source commit first.
- For each release, summarize only changes actually included in that commit/build; distinguish source changes from device-tested behavior.
