# METH checklist — everything from the owner's 2026-11-26 talk

**METH = Music Experience That Hooks.** Version 0.0.1, pre-release. Short name "METH" (caps) everywhere
on screen; BitChord stays only in the code (package, class names, protocol headers).

Tick an item (`[x]`) when it's built **and** checked. Add the commit. Keep the owner's order of priority:
1. name and logo, 2. features and working back end, 3. looks (UI polish) last.

Legend: 🔴 priority now · 🟡 next · ⚪ later · ❓ needs research or an owner decision first.

---

## 1. Name, logo, version 🔴
- [x] App name METH on the phone, in every language, everywhere on screen (strings, errors, DJ). — 2026-11-26
- [x] Settings footer: "METH 0.0.1 · pre-release" + "Music Experience That Hooks", no links. — 2026-11-26
- [x] Version 0.0.1 (versionCode kept, so it installs over the current app). — 2026-11-26
- [x] Old BitChord update check off (it would offer to replace METH with BitChord). — 2026-11-26
- [x] Logo: owner's skull with headphones (`assets/meth/meth-logo.svg`; `scripts/meth_logo.py` makes the drawables). App icon on purple, every icon-picker option, splash, in-app marks in colour, welcome screen; notification icon is a white shape (Android rule). Dev app name "METH Dev". — 2026-11-26
- [ ] Later: Discord link + changelog channel (owner creates the server). No links until then.
- [ ] ❓ Check the name METH is free to use (owner researching).
- [ ] Discord "Visit" button on Discord presence still says BitChord and links to BitChord's site: change when METH has a site.

## 2. Remove what we don't use 🔴
- [x] Remove JioSaavn completely (source, settings, code). — 2026-11-26
- [x] Paste a Spotify link in Search → opens that playlist/album (a song link searches that song). — 2026-11-26
- [x] Old Import Spotify button moved into New → Import → From a Spotify link. — 2026-11-26
- [x] Spotify sign-in in Settings (Canvas): only shown once an extension is added. — 2026-11-26
- [ ] Remove "Upgrade quality"; replace with **Switch source** (pick any installed source/extension, like Mochi's "force change").
- [x] No "lossless output only" block and no phone (bootloader) check: add-ons are added and used without verification. — 2026-11-26
- [x] Play in the chosen source's quality from the first second: Direct source stream on by default. — 2026-11-26
- [x] Who's-online ping (BitChord presence counter) removed from the code. — 2026-11-26

## 3. Defaults 🟡
- [ ] YouTube Premium accounts: premium audio on by default.
- [x] METH DJ off by default and marked Beta (turn on in Customise Home). — 2026-11-26
- [x] Red **DJ** button left of History while METH DJ is on: one tap plays a "For you" mix (`ui/dj/KilexDjTopButton.kt`). — 2026-11-26
- [x] Home defaults (owner): Top picks off, Find your mood off, music videos off, METH DJ off, mood pictures on. — 2026-11-26
- [x] Mood picture behind the top of Home stays **on** (owner, 2026-11-26).
- [x] Music videos off by default: videos play as their audio version and Home hides video rows. — 2026-11-26
- [x] "Direct source stream" **on** by default (owner, 2026-11-26). Cached songs folder off by default (already was).
- [x] YouTube Premium audio stays off by default (owner).
- [x] SponsorBlock switch (Settings, on): skips sponsor/intro/talk parts in video versions; sends only a 4-letter hash. — 2026-11-26 (Spotify playback doesn't exist yet, so nothing to grey out.)

## 4. Library 🟡
- [ ] Downloads, local music and cached songs: one clean place. Cached = like downloads (merge, or hide behind a switch). Better icons.
- [x] Floating **New** button → sheet with **YouTube Music | Spotify | Import**. Working: New playlist (both), Import from a Spotify link. Shown as "Coming soon": collaborative playlist, Make a mix, Blend, SoundCloud link, CSV. — 2026-11-26
- [x] Every row works (2026-11-26). Sheet keeps one height, app colours; button rides above the tab bar and mini player.
  - YouTube Music: New playlist; Collaborative playlist (unlisted + invite link, `ACTION_CREATE_COLLABORATION_INVITE_LINK`); Make a mix (DJ engine from words or chips, plays it); Blend (collaborative playlist seeded with your top 25, friend adds theirs).
  - Spotify (extension 1.5, `invite`): Playlist; Collaborative playlist (invite-collaborators link); Blend (Spotify's own Blend invite).
  - Import: Spotify link; CSV file (Exportify / TuneMyMusic / spreadsheet, matched on YouTube Music). SoundCloud dropped (no stable way in).
  - The old + and Import rows are gone; the floating button is the one way in.
- [ ] **Make a mix** screens (like YouTube Music): pick artists/songs → tune (familiar / blend / variety, popular / deep cuts / new releases, more filters if possible) → preview → rename, privacy, save.
- [x] History button at the top of Library (and now every main page). — 2026-11-26
- [ ] Replay/Recap: a clear "Recap" button; the cards must not look clickable when they aren't (or all open the right place).
- [ ] Quick account switch from Library (expand to see accounts, add account).
- [x] Profile picture: frame removed (top bar, account pop-up, Settings). — 2026-11-26
- [x] "Like all songs" in a playlist/album menu (goes where Sources sends likes). — 2026-11-26

## 5. Home, Radio, Explore, top bars 🟡
- [ ] Top bars everywhere: same height and margins as the nav bar; less empty space above titles (Radio is the lowest — make all pages consistent).
- [ ] Tab chips and buttons: same width and margins across the app.
- [x] History next to the profile on every main page. — 2026-11-26
- [x] DJ button top right (see §3). Floating on Search still waits for the full DJ page (§6).
- [x] Radio: **Both** (default) | YouTube | Spotify. With Both, each section title carries its services' logos (both for a blended Your mixes); cards carry none. — 2026-11-26
- [x] Home mood chips: hold and drag to reorder; the order is saved by mood name. — 2026-11-26
- [x] In-app logo white only, bigger on Home. — 2026-11-26
- [ ] Radio rows: move rows up/down (customise, like Customise Home).
- [ ] Spotify Radio/Explore speed (fixed once in 5af4eaf8 — owner to confirm).
- [ ] Profile pop-up opens with an animation (like the Library context menu).

## 6. AI DJ (beta, off by default) ⚪
- [x] One rounded DJ card: cover wash behind all of it; Ask box, chips and Familiar/New inside on one fill. — 2026-11-26
- [x] Choose where the DJ card sits on Home: Top / After first row / Bottom (Customise Home). — 2026-11-26
- [ ] Expand button → a full DJ page.
- [ ] Full chat page reachable from the card and from Search; chat history kept on the phone only.
- [ ] Makes **mixes** by default, not playlists; a playlist of N songs when asked ("30 songs").
- [ ] Save an AI mix to the Library or add it to a playlist.

## 7. Player 🟡
- [ ] Full album art (like BitChord's "full art cover"), and rearrange around it.
- [x] **Moments** (2026-11-26: chip beside Best Part, not top-left; owner asked for a quiet spot): YouTube Music comments shown as bubbles at their time in the song; a comments button top-left of the player; a mark on the progress bar where a moment is.
- [ ] **Best part**: keep it on the album art; also in the player's ⋮ menu (greyed out when the song has none). Make it faster (it was slow on "Blinding Lights").
- [ ] Moments in the ⋮ menu too (greyed out when none).
- [ ] Player ⋮ menu is too big (fills the screen): make it a smaller bottom sheet.
- [ ] AutoMix: real transitions (beat-matched), not just fade out/fade in.
- [ ] Spacing/padding fixes at the top of the player (bubbles now sit at the foot of the art).

## 8. Playback and quality 🟡
- [ ] Play in the highest chosen quality straight away (like Myspoti), never upgrade mid-song.
- [ ] Switch source button (see §2).
- [ ] Song not on YouTube Music → play it from Spotify (Spotify player only for those songs; YouTube Music stays the default source). ❓ Spotify playback needs a player; owner agreed: only as fallback.
- [ ] Option to use Spotify as the audio source (Premium users) — not recommended, off by default.
- [ ] ❓ Consider Mochi's (or Melo's) playback engine if BitChord's can't be freed of its limits.

## 9. Downloads ⚪
- [ ] YouTube Premium: download in the plan's high quality (YouTube Music allows it). ❓ research.
- [ ] Downloads from sources/extensions in high quality (use Morin's download add-on as reference).

## 10. Sources and extensions ⚪
- [ ] ❓ Mochi's Monochrome source: find how it works (their servers / source code) and make a METH version.
- [ ] ❓ Mochi module support (sources only, not their UI modules).
- [ ] ❓ Fix the Morin hi-res add-on (it was slow) and ship it with Monochrome as built-in channel extensions.
- [ ] BitChord addons say "only works with the app it was made for": they check BitChord's own verification. Decide: keep BitChord's check working (if allowed) or make METH's own extensions.
- [ ] Look at Melo's extra features and settings (home customisation, layouts, liquid glass on/off) and bring the useful ones (credit them).

## 11. Settings ⚪
- [ ] Revamp the whole Settings page (later).

## 12. Looks (last) ⚪
- [ ] Replace AI-looking icons with proper ones.
- [x] Spotify name next to its logo in Library list mode: owner wants it kept (reverted 2026-11-26).
- [ ] Chips/buttons with a "weird glow": match the app's style.
- [ ] Liquid glass: keep BitChord's for now; owner has a liquid-glass repo for later.
