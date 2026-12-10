# Ads: requirements

1. Banner ads only: one on the result screen (large banner) and one on the generator screen (full banner), at the bottom.
2. No ads on the camera screen, no interstitial, no rewarded ads.
3. Debug builds show Google's test ad unit; release builds show the production unit. Real ads are never clicked during development.
4. The banner never overlaps content or controls and does not imitate app UI; there is no placeholder when an ad fails to load.
5. Scanned or generated content is never given to the ads SDK.
6. The app initialises the Mobile Ads SDK once at start (`App`).
7. A consent (EU/UK) flow is **not** implemented yet: tracked in `docs/plans/backlog.md` (B14); the Play Data safety form must match what the SDK collects (`docs/requirements/platforms.md`).
