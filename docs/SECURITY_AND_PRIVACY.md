# Security and Privacy

## Authentication and account associations

The Multbox stores only an optional account label/email supplied by the user, the selected authentication method, and a session status explicitly confirmed by the user. It does not capture passwords, intercept OAuth tokens, or store provider credentials.

Authentication happens directly on the provider's website inside the Box's isolated AndroidX WebView profile. Cookies and web storage remain in that profile.

## Google embedded sign-in

Some Google authentication flows restrict embedded WebViews. The app detects known Google sign-in routes on accounts.google.com, including SignIn, OAuth, GSI, ServiceLogin and AccountChooser paths, and displays guidance. It does not attempt to bypass Google's restrictions. The user may explicitly open the authentication URL in an external browser, but the external browser's cookies may not transfer back into the Box profile.

## Disconnect and data reset

Disconnecting a provider association removes the complete WebView profile for that Box, increments the profile generation, removes the account association, and clears the saved navigation snapshot. This logs the Box out of all websites, not only the selected provider, while preserving the Box name and basic configuration.

A general Box data reset also removes the WebView profile and marks associated account states as disconnected.

## Sensitive data handling

- Never log cookies, passwords, authorization headers, or tokens.
- Never persist passwords or OAuth access/refresh tokens.
- Use the profile-scoped CookieManager rather than the process-wide Default profile manager.
- Reject invalid TLS certificates; never provide an ignore-certificate option.
- Require explicit user consent for camera, microphone, location, and file selection.

## Context documents

Generated and imported Markdown documents are stored locally in the Room database and versioned by Box/project. They are not uploaded by the app. Copy, export, and share are separate user-initiated actions. Shared files are written to the app cache and exposed through a non-exported FileProvider with temporary read grants. Imported files are read only after the user selects them and are previewed before saving.

## WebView hardening

The default profile policy blocks mixed content, file access, content access, file-to-file access, universal file access, automatic JavaScript popups and multiple windows. Safe Browsing is enabled on supported Android versions. Third-party cookies are disabled by default. TLS certificate errors are cancelled. External intents are restricted to ACTION_VIEW and an explicit URI-scheme allowlist.

## Database and cleanup safety

A startup SQLite integrity check gates access to the main UI. Corrupt or unavailable databases are not automatically deleted or recreated. Box profile deletion is considered accepted only when ProfileStore.deleteProfile() returns true; the provider may finish physical disk cleanup asynchronously. Session and lifecycle persistence errors are surfaced instead of cancelling shared application scopes.
