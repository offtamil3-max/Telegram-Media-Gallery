# Next Steps

Update this file after every task/build attempt.

## Immediate next steps — v1.10.1 Recents / lock regression
1. Run GitHub Actions for Clone v1.10.1 / versionCode 37 and inspect the complete job result, APK signature and artifact.
2. Device test without uninstalling: select the second Telegram account, send app to Recents, reopen repeatedly; confirm selected account remains second and no TDLib `td.binlog` lock error appears. Also test app lock from Recents with fingerprint, a failed fingerprint retry, cancellation to PIN fallback, and successful unlock.
3. Confirm Global Search still works on both accounts; it was not modified in this change.
4. Keep any other account switching / retry / chat loading changes out of scope until these regressions are verified. Stable remains read-only.
