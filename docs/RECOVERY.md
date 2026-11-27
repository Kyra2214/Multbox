# Recovery and Failure Handling

## Database startup check

The app runs SQLite PRAGMA integrity_check before opening the main navigation. A healthy database permits normal startup. A corrupt or unavailable database displays a recovery-required screen.

The app does not use destructive Room migrations, does not automatically delete a corrupt database, and does not silently recreate user data.

## If the database is reported as corrupt or unavailable

1. Do not clear Multbox storage or uninstall the app.
2. Preserve the device and app data.
3. Record the displayed error detail.
4. Database repair/export tooling is not yet implemented; recovery requires a future explicit, non-destructive workflow.

## Session persistence

- Navigation snapshots are debounced while browsing.
- A snapshot is flushed immediately when the WebView is disposed.
- The app waits for pending persistence before restoring a Box.
- Persistence failures are surfaced in the UI and do not cancel the shared coroutine scope.

## Process restart

Boxes left in ACTIVE state after a process death are changed to SUSPENDED on the next healthy startup. Their profile storage and last navigation snapshot remain available for restoration.

## WebView profile cleanup

Cleanup is explicit and profile-generation scoped. After a delete request, the profile store is queried again. If the profile remains or the WebView provider reports an error, the app returns a failure result and does not mark the cleanup as successful.

## Network and navigation failures

- TLS certificate errors are cancelled.
- Mixed content, file URLs and universal file access from file URLs are blocked.
- External navigation is restricted to an allowlist of schemes.
- Unsupported Google embedded sign-in is explained; the app does not bypass provider restrictions.

## Diagnostic export

On the recovery-required screen, the user can explicitly export a ZIP containing the main SQLite file and any present WAL/SHM/journal sidecars. The Room database is closed before copying. The archive includes a metadata note and is a diagnostic copy, not a repaired database. The app does not replace or delete the original database after export.

## Explicit backup restoration

The recovery screen accepts a user-selected ZIP. The importer accepts only the known Multbox database entry names, rejects duplicate/unexpected entries and archives larger than 150 MB, validates the SQLite header, and stages files in the app cache. Before replacement it closes Room and copies the current database/sidecars to a persistent recovery-backup directory. The candidate database is opened through the normal Room builder and checked; on failure the prior files are restored. On success the app recreates its Activity to rebuild the database/repository graph. No restore happens without the confirmation dialog.
