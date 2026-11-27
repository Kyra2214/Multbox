# Venice Provider

## Provider definition

- Key: `venice`
- Display name: Venice AI
- Start URL: `https://venice.ai`
- Recognized hosts: `venice.ai`, `www.venice.ai`
- Authentication: manual, through the official website UI
- Account association: stored per Box and provider key
- Conversation extraction: implemented as an on-demand heuristic; live DOM compatibility remains unverified

## Session behavior

The Box's AndroidX WebKit profile owns the cookies and web storage used by Venice. A different Box uses a different profile identity. The app does not read passwords or OAuth tokens and does not claim that the provider's account quota is reset by creating another Box.

## Google sign-in

The adapter advertises Google sign-in as a provider capability, but Google may restrict authentication inside embedded WebViews. The app recognizes common Google SignIn, OAuth, GSI, ServiceLogin and AccountChooser routes on accounts.google.com and warns when one is reached and offers an explicit external-browser handoff. External browser cookies may not transfer back to the Box profile.

## Scope

The Venice adapter provides provider metadata, host matching and initial navigation. The on-demand heuristic extractor and normalization pipeline are implemented; live selector compatibility and change detection remain pending.

## DOM inspection

The adapter exposes a metadata-only inspection script through the browser's **Inspecionar DOM** action. It reports the page URL/title, available `data-testid` values, and candidate node metadata (tag, role, class, aria-label, text length and child count). It deliberately does not return message text, form values, cookies, account identifiers or tokens.

The probe is implemented, but the live Venice DOM has not yet been inspected from a running Multbox build. Stable message selectors and conversation grouping remain unconfirmed and must not be treated as production extraction rules until the deferred runtime inspection is completed.

## Heuristic message extraction

The on-demand extractor searches for message-like nodes marked by data-testid, data-message-id or message-related class names. It walks nearby ancestors to infer USER/ASSISTANT roles and serializes accessible message content to Markdown. Extraction is accepted as structured only when at least two messages are found and both user and assistant roles are unambiguous. Otherwise, the ContextEngine falls back to the raw main-page capture and includes the reasons in its warnings. Identical message text is preserved because repeated turns can be legitimate; only nested candidate duplicates are filtered.

This is a conservative heuristic, not a verified Venice DOM contract. The real DOM must still be inspected in a running app and the candidate rules adjusted before treating structured extraction as validated.
