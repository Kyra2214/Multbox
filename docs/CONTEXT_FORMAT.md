# Context Markdown Format

## Generation

Context generation is user-triggered from the active Box. The user can supply project metadata before capture:

- Project name and objective
- Instructions and decisions
- Progress and pending tasks
- Problems and attempts
- Next task
- Gaps and uncertainties

The current web capture serializes the visible main page into Markdown, preserving headings, paragraphs, links, inline emphasis, code blocks, lists, tables and blockquotes when available. It excludes common controls and editable composer fields.

Because the live Venice message DOM has not yet been inspected, the current capture is intentionally labeled as raw page capture. It does not claim to distinguish user messages from assistant messages. The preview includes warnings so the user can review it before copying, exporting, sharing or saving.

## Persistence and versions

Saved context documents are stored locally in Room and associated with both a Box ID and a project name. Versions increment independently for each Box/project pair. Previous versions remain available through the Box's context history.

Importing a Markdown file or pasted text always opens a preview before confirmation. Confirming creates a new version; it does not overwrite previous documents.

## Transfer

- Copy places the Markdown text on the Android clipboard.
- Export writes a .md file through the Android document picker.
- Share sends a .md file through the app's private FileProvider cache.
- Import accepts Markdown/plain-text files or pasted text.

No context document is uploaded to a Multbox server. Sharing or exporting is initiated explicitly by the user.
