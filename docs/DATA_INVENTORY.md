# Data Inventory

## Room database (app-private)

- Box ID, display name, start URL, provider key, lifecycle state and profile generation.
- Selected Box ID.
- Navigation snapshot: last URL, title, scroll position and timestamp.
- Account association: provider key, user-entered email/alias, authentication method and manually confirmed session status.
- Context documents: project name, source URL, Markdown content, version and creation timestamp.

## App preferences (app-private SharedPreferences)

- `multbox_app_preferences`: theme mode (system/light/dark). No credentials, cookies, tokens or conversation content. Kept outside Room so it is readable even when the database needs recovery.

## WebView profile storage (app-private, profile-scoped)

Each Box has a profile identity. The WebView provider stores that profile's cookies, web storage (including Local Storage and IndexedDB), cache, service worker data and website authentication state.

## Temporary and user-selected files

- Shared Markdown files are temporarily written under the app cache (`context_exports`) and exposed with FileProvider read grants. Settings > Armazenamento removes only these temporary copies, after explicit confirmation; saved contexts and files exported by the user are not affected.
- Exported Markdown is written only to the destination explicitly selected by the user.
- Imported Markdown is read only after the user selects a document.
- Clipboard content is written only after the user presses Copy.

## Permissions

- INTERNET: required for website navigation.
- CAMERA and RECORD_AUDIO: requested only after a site asks for those resources.
- ACCESS_COARSE_LOCATION and ACCESS_FINE_LOCATION: requested only after a site asks for location.
- File selection uses the Android system document picker; the app does not request broad storage access.

## Data not collected by the app

- Website passwords are not captured.
- OAuth access or refresh tokens are not read or persisted.
- No context document is uploaded to a Multbox server.
- No Box IP rotation or quota automation is implemented.

## Retention and cleanup

- Reset Box data deletes that Box's WebView profile and navigation snapshot, and marks its account associations disconnected.
- Disconnecting an account clears the complete Box profile, not only one provider.
- Deleting a Box removes its Box metadata, account associations and navigation snapshot. Saved context documents remain local so they are not silently discarded; they may become detached from the deleted Box.
- Uninstalling the app removes app-private database/profile/cache data. Files exported to user-selected locations remain outside the app.
