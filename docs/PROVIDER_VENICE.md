# Venice Provider

## Provider definition

- Key: `venice`
- Display name: Venice AI
- Start URL: `https://venice.ai`
- Recognized hosts: `venice.ai`, `www.venice.ai`
- Authentication: manual, through the official website UI
- Account association: stored per Box and provider key
- Conversation extraction: not implemented yet; planned for the ContextEngine phase

## Session behavior

The Box's AndroidX WebKit profile owns the cookies and web storage used by Venice. A different Box uses a different profile identity. The app does not read passwords or OAuth tokens and does not claim that the provider's account quota is reset by creating another Box.

## Google sign-in

The adapter advertises Google sign-in as a provider capability, but Google may restrict authentication inside embedded WebViews. The app warns when a known Google sign-in URL is reached and offers an explicit external-browser handoff. External browser cookies may not transfer back to the Box profile.

## Scope

The first Venice adapter only provides provider metadata, host matching and initial navigation. Site-specific message extraction, normalization and change detection remain in later roadmap phases.
