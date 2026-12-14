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
