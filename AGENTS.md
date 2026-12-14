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

