# Upstream

- BitChord is attributed in THIRD_PARTY_NOTICES.md. Review upstream source revisions after playback stabilization.
- Existing METH history carries the Codeberg listen and playback ports. Revera comparison is in progress.
- Revera `6d76eee8b229c912966535aa1cc61fec90da5624`: adapt bounded range validation and CDN link failover (`0267575`); leave native transport and host wiring outside this batch. Known provider IDs remain first choice; METH has no full shared ISRC contract. Token persistence and source integration review remain open.
- BitChord integration follows Android regression and release gates. History was squashed before this branch, so identify divergence from saved upstream attribution and content rather than assuming an available Git merge base.
- Confirmed canonical remote `https://github.com/kushagrasinghx/BitChord.git`, main at `84e796cd9145d7e4f3ded092b40fcdda0d31b5b2` when checked. No BitChord code integrated during this stabilization batch.

| Revision | Scope | Disposition |
| --- | --- | --- |
| BitChord `65a3688f` | Shared player queue inset and drag bounds | Adapted in `6f809b8` with reduced motion and cached fade brushes. Shared unit suite passed. Device queue drag/fling pending. |
| BitChord `84e796cd`, `11b6b6d1` | Keep-screen-on preference and localization | Outside this batch; holding the display awake does not address reported drain. |
| BitChord `624e84b9`, `2a4f1014` | Queue repeat retention change and its upstream revert | Left out; no independent reason to change METH’s repeat behavior. |
| BitChord `7eeef7b7`, `b942e13c` | TV build and karaoke architecture | Outside the playback and Android performance repairs. |
