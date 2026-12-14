# Repository Agent Rules

## Stable source and clone workflow

- `restore/stable-tmg-1.8.3` is the protected reference branch for the stable 1.8.3 source.
- Never commit, edit, reset, rebase, or force-push `restore/stable-tmg-1.8.3`.
- All requested feature additions, removals, fixes, refactors, and experiments must be implemented only on `clone/stable-1.8.3` (or a clearly named feature branch created from that clone branch).
- Never build or publish an APK from the protected stable reference branch. APK builds for ongoing work must run from `clone/stable-1.8.3`.
- Do not merge clone changes back into the stable reference branch unless the user explicitly requests it.
- Keep the stable source branch unchanged as a rollback/reference point.

## Android update safety

- Preserve the existing package/application ID, signing identity, and user data paths unless the user explicitly requests a separate installable app.
- Increment versionCode for each distributable update.
- Preserve Telegram authentication and TDLib session/database data.
- Do not claim an APK is ready until the GitHub Actions build succeeds and the APK artifact is verified.
- Do not remove existing features unless the user explicitly asks for their removal.
- Before editing, inspect the current clone branch and understand the affected code; make focused changes and run the available build/tests.
