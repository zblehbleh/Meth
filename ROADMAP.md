# Kilex Music roadmap

> Every AI keeps this file current (see AGENTS.md). Full feature list: docs/context/FEATURES.md.

What has been asked for, what is being built now, and what is done. Newest requests at the top
of each list. Each item says where it lives in the app.

## Now

- **0.0.4 released 2026-12-06** (source order, Spotify stops, Play from on Spotify songs). Next: listener feedback.

- **Source order (D44) built 2026-12-06:** drag order in Play from and Settings → Sources; Spotify songs follow it. Waiting for the phone test.

- **Stability batch built 2026-12-06** (see HANDOFF): Spotify ranged reads with backup links, no mid-song switching, Spotify falls back to YouTube instead of skipping, Play from sources match in three looks, Home keeps scroll, album artist tap, Spotify profile photo. Waiting for the owner's phone test with logs.

- **Owner's fix list + Discord list, built 2026-12-03** (branch `kilex/fixes-navbar-heart`, see HANDOFF): Spotify songs play from setting, nav bar editor, mini-player heart, BitChord 1.10.1 fixes, player hide switches, AutoMix Wi-Fi only, Don't play this song, radio in front, Spotify album/discography, refresh spinner, download lyrics/covers, Downloads Add to queue, Sent to Spotify list. Waiting: APK when the owner says the fixes are final; Copy log for the pausing bug.

- **Spotify direct, no matching, Free too, built 2026-12-03** (APK `apk-test/meth-spotify-direct.apk` + `apk-test/spotify-direct.kxt`, D38). Waiting for the phone test on Free and Premium. Next: show "Ad" in the player while a Spotify ad plays.
- **Onboarding: built 2026-11-30; made lighter and sign-in saves by itself (same day). Waiting for the owner's phone test.** Owner will send full-size screen recordings (Home, lyrics, song story) to replace the 392 px phone-frame clips. Ask: keep the 0.8 MB background or use the sharper 1080p clips (about 2–3 MB)?
- **Fixes from the phone test built 2026-11-30** (APK `apk-test/meth-fixes-2.apk`, mock `docs/design/meth-fixes-mock.html`; Customise Home put back whole, page in Settings + same screen as a sheet from Home): Song story back as it was, account sheet, Customise Home tabs, grouped New sheet, Play all, New playlist keeps the keyboard, clearer Don't play note, light sheets. Waiting for the phone test and for screenshots of what is still broken in light theme.
- **New menus part 1 + 2 built 2026-11-30** (APK `apk-test/meth-menus-2.apk`): every menu, sheet and pop-up in the mock's look, no blur; Reorder easier; Customise Home is a sheet. Waiting for the owner's phone test. Song story rebuilt from the approved mock (APK `apk-test/meth-song-story.apk`); Show all stays a page (owner). Later from the mock: music video, your plays, other versions. Then: Customise Home tabs (Moods, Look). After it: no Spotify UI without the extension, Spotify Premium source toggle, Last.fm offline scrobbles check, METH logo in Discord, app icon options, M.E.T.H naming, remove Find Your Mood cards.

- **METH.** The app is METH (0.0.1 pre-release). Logo next (owner sends it), then the rest of docs/context/METH_CHECKLIST.md. Batch 1 done 2026-11-26 (see HANDOFF).

- **Spotify likes and playlists the Melo way** (docs/context/PLAN_MELO_WAY.md): instant, reliable, no refresh. Then no-match songs play from Spotify, not the Spotify app.

## Next
- **Original-language titles toggle** (Spotify, Korean etc.): test which Accept-Language brings native names, then add the toggle through the extension contract.
- **Pause/skip bug** (previous song keeps playing, pause ignored) and **send listens glitches**: need a phone log.
- **Spicy Lyrics:** sign-ups closed (2026-12-04). When a publishable key (sl_pk_…) exists: add as a lyrics source with their credit line.
- **Battery drain:** measure on the owner's phone (batterystats), then fix the top items.
- **Settings crash after updating:** wait for the crash catcher's text from a listener.
- **Add-on problem:** owner is checking what is wrong.
- **Spicy Lyrics:** no public API; the owner asks them for a key, then add it as a lyrics source.
- **Transition editor, next:** voice/bass levels need stems (owner: leave lyric lines).
- **Phone test of meth-fixes-8:** Saved in sheet, Mix this playlist, editor waves and playing line, Search in the middle of the nav bar, closing the Home sign-in card.
- **Phone test of meth-fixes-7:** new player menu, AutoMix page and editor (all ten presets), meter slider, New page, one Discord card.
- To discuss: Spotify-only listeners (no YouTube Music sign-in) get the Spotify Home by default? (The Home sign-in card can now be closed.)

- **Owner's next list (from the METH Discord, 2026-11-29):**
  - Merge BitChord's newer fixes into METH (look at what changed upstream since the fork; keep METH's changes).
  - Fix YouTube Music Premium audio (ask what is wrong: quality, not loading, or not used).
  - Spotify as a song source only when the account is Premium, with a switch (same as "Spotify Premium source toggle" on the fix list).
  - Fix the Settings pages (refine, per D35).
  - Onboarding and the new compact menus (docs/context/PLAN_MENUS_AND_ONBOARDING.md).
  - New player, new nav bar and mini player: ask. D35 says the current player and nav bar stay; check if the owner now wants them from the mock.
  - Speed and battery (the audit waiting since 2026-11-29), and easier to use overall.
  - Spotify-only listeners (signed in to Spotify, not YouTube Music) lose account actions: Like, Save to playlist and others are hidden because they check the YouTube Music sign-in (for example `signedIn` in `SongActionsMenu.kt`). They should work and go to Spotify. Check every place that hides an action when not signed in to YouTube Music.
  - Player: a better place for the Repeat / Loop forever (and Shuffle) buttons. Ask what feels wrong now, then show a small mock first.
  - Song matching for Chinese titles (Discord report): 伴奏版 / 纯音乐 not read as instrumental; simplified vs traditional artist names not treated as the same, so a same-name song by someone else wins and many songs grey out. Ask the reporter for version, Premium or Free, and a Copy log.
- **Home without YouTube Music sign-in** (owner, 2026-11-30: "after a year"): what Home shows when only Spotify or nothing is signed in. Later.
- **From 0.0.4:** the release file can be named `M.E.T.H-<version>.apk` (0.0.3 accepts both names).
- **Downloads revamp (2026-11-29).** "Download all" on an album saves it as an album, in its own folder (like the app the owner calls "Mort"). Owner wants that app's download engine used for every download, 24-bit included. First research how it works; ask which app "Mort" is.
- **Mood chips order, Recommendations switch in the queue/player, story as cards, tablet layout:** in docs/context/PLAN_MENUS_AND_ONBOARDING.md ("Added by the owner").
- **Long-press crash inside a playlist** (owner: fix later). Not reproduced yet.
- **Quick tiles: keep or delete?** Owner finds them "a bit useless"; an off switch is on Look for now. Decide together.
- **Downloads, later:** choose any folder (SD card), one folder per playlist, and match the phone's own music files to playlists (Discord request, 2026-11-29). No sound matching.
- **Settings title folds into a slim bar on scroll** (from the Quick/search mock): needs the top bar in MainActivity; not built.
- **Song "…" menu** in the Settings look, with a way to hide items. Set aside 2026-11-28: owner found mock v2 (apk-test/song-menu-mock.html, local) still too poor. Redo only when asked.
- **Player screen text overlap**: waiting for a screenshot.
- **Discord preview like Mochi's**: waiting for the owner's screenshot.
- **Audio pipeline drawing**: owner set it aside ("still poor"); redo only if asked.
- **Our own GitHub jobs**: the owner wants METH's own Actions (2026-11-28); ask what they should do. Keep them by hand or rare, to save minutes.
- **Waiting on the owner (2026-11-28):** play the ad then the song on Free? Album cover instead of the single's (Dom)? Hide the extension's code (R8)? OK to upload the kxt to meth-releases?
- **"Another big problem"**: the owner started to say this on 2026-11-28; ask what it is.
- **Library page fix**: owner said "also like this library page"; waiting to hear what is wrong.
- **Send listens to Spotify, part 2**: the Spotify queue shows METH's next songs, and pause/skip from the Spotify app control METH. Part 1 (history) built 2026-11-27, untested on a phone.

- **Batch 5 (built: comments button and Moments tab, 3-wide grid, Downloads from both services, Edit order with delete, Radio button row, quality line opens the pipeline, faster Premium audio, Spotify search typeahead and Top result, Spotify cover change). Spotify podcasts built after (extension 1.10). Fun moments built after (rising bubble, seek-bar waves, drop glow, floating faces, double-tap hearts, 🔥 marks). Left: downloading episodes; sending moment likes to YouTube.**
- **Batch 6 (built, extension 1.11):** Spotify typing list with songs and playlists, Edit details (cover + name), unlike all picked songs, Customise button on Home, Spotify podcast rows, playlist suggestions from YouTube Music or Spotify.
- **Batch 7 (built, extension 1.12):** search menus for Spotify songs, Podcasts chip fix, Monochrome lossless built in (fast, FLAC from the first note, Lossless card on Sources), Don't play this artist, sliding lyric line, Speed & pitch with slowed + reverb.
- **Batch 8 (built):** add-on songs looked up ahead (no start delay), wait-or-swap wording, quality line never empty, Speed & pitch sheet, Don't play this artist on the artist page and song menus, Play from sheet with audio details, Monochrome page (servers, check, test), Save cover art, Save queue as playlist, Sing (karaoke).
- **Lossless fixes (built):** Next waits at most 1.5 s, next song's FLAC opening fetched early, no false "not found", settings apply without a restart, Coming up card on the Monochrome page.
- **Genre chips, fast (built):** Wikidata + MusicBrainz many artists a request, Spotify's 15-song rule, up to 16 chips. Later: mood chips via Last.fm (needs a key); MDX-Net vocal model (owner: later).
- **Spotify top result + Sing switch (built):** top result plays; Sing (Beta) hidden until turned on in Settings; Mix page says mix or playlist. Next: genre chips research (more and faster), MDX-Net if owner says yes.
- **Copy log + METH names (built):** Copy log carries the last 3 minutes of every song; share cards and folders say METH. First-song upgrade skip waits for a new log.
- **Real YouTube mixes (built):** Mix of artists is saved as YouTube Music's own mix and labelled Mix in the Library. Phone test of the save left.
- **Release batch part 4 (built):** Sing as Beta (hidden lyrics mic, hold for slider, off on next song), fast genre chips with more genres, Home chips clear of the profile, Spotify Explore instant. Next: real YouTube mixes via the radio builder; MDX-Net vocal model (rebuild ONNX runtime); first Spotify search song bug (needs the owner's log).
- **Release batch part 3 (built, extension 1.13):** Discord METH logo as the small picture, saved Mixes rebuilt every day, Spotify shared playlists show their people, AI vocal remover in Sing (optional 9 MB download). Left: battery report, which menu opens below the buttons.
- **Release batch part 2 (built):** Home chip order and lasting Spotify mood chips, Start in best quality, Discord "{artist} on METH", playlist genre chips, glass pick bar, suggestions with Both, marks and no repeats, collaborator faces, Sing mic on lyrics, glass chips. Left: AI vocal remover (optional download, off by default), Mix as a real mix, which menu opens below the buttons, battery report.
- **Release batch part 1 (built):** Library pick-several and Downloads filters, titles in the top bar, Explore Both and Customise, Radio customise service marks, Library Customise, Search switch with Library, Monochrome and Dolby Atmos off by default, source-wide wording, Monochrome test pick and play, Switch source, greyed Don't-play songs, in-app logo on Discord. Left from the batch: playlist page items, Mix as a real mix, Sing button like Apple Music, theme pass, battery report; Cooking, genre buttons, Home chips, Discord line, player looks, vocal model, pin scope and bulk-like message wait on the owner.
- **Discord page like Mochy's (built):** your own name, lines, pictures (logo, badge, rotating artwork, your own), buttons with your link, clear when paused, preview. No Visit BitChord.
- **Next (release batch, from the owner's call, 2026-11-26):** same top bar on every tab (logo and profile same size and level, title level, equal spacing; Both/YouTube/Spotify switch plus Customise on Radio, Explore, Library, Search; Library icon in Search); service icons in every reorder list; Edit order: select all, delete, download all, pin to top, add to Liked; hold a Library playlist to pick several (delete, download, add to Liked) with a result message (added, already there, failed, total); Downloads chip shows only its own filters (Songs, Albums, Artists, Playlists, Podcasts) as capsules; Downloads and Device files tiles in grid mode; picked chip moves to the front; collaborators as stacked faces; playlist buttons closer, menu opens below; multi-select bar in METH style with real Spotify logo; suggestions from Both with a source icon, no duplicates, faster YouTube; Mix saved as a real mix (research); genre buttons; Switch source instead of Revert to original; greyed Don't play rows; Sing button on lyrics like Apple Music and real vocal removal; Monochrome and Dolby Atmos off by default; rename Start songs in lossless to a source-wide wording; Monochrome test with your own song; Discord Cooking activity and the in-app METH logo; every new element follows the chosen theme (Liquid Glass etc.); low-RAM and battery check.
- **Beta option, owner asked 2026-11-27 (remind them):** a better Sing vocal remover with an MDX-Net (UVR) model, an optional 30–67 MB download, off by default. Needs the ONNX runtime rebuilt with its operators (`native/onnxruntime/build.sh`, Linux/WSL).
- **Off BitChord (when METH has a website or a public repo):** AI models from METH's own releases, invite links on METH's site, own Listen Together server, a METH Discord app id, "METH" in web requests.
- **Next:** YouTube quality chips in Play from; big lyrics view while Sing is on; Discord: artist artwork, Spotify Canvas as the picture, a METH Discord application id (owner makes it).
- **Next (owner to choose, from BitChord-X):** Live now on Explore (YouTube live radio, HLS); DJ Sets on Explore; account menu icons (person + plus, people + gear); Monochrome provider pool with health checks and failover; a separate lossless cache budget.
- **Next (decide later):** AI lyric translation with your own key (OpenRouter/Groq/Gemini/OpenAI-compatible), cached once per song.
- **Later:** Myspoti/Orpheon `audio.source` extensions through BitChord's QuickJS module sandbox.
- **Batch 4 (parts 1 and 2 built; left: Spotify song reorder, Ask Music rename and icon).** Library (one source picker, chips for every source, sorting, reorder, downloads with playlists and auto-sync, progress bar), playlist multi-select and reorder, invites, Spotify search like YouTube Music, Explore picker, faint comment chip, Not interested on Spotify, Ask Music rename. Full list: docs/context/PLAN_BATCH_4.md.

- **Join links in METH.** Open a Spotify Blend or collaborator link, or a YouTube Music `jct` link, inside the app.

- **Kilex DJ step 2.** Ask sheet (type a request), DJ voice with TTS, arrange a playlist. Steps 0–1 are built (Home card, chips, Gemini key, skips).
- **Spotify queue chips.** Familiar, Discover, Deep cuts, decades, moods made from Spotify's data.
- **Reorder Spotify playlists.** (Rename, remove, create and delete are done.)
- **Spotify changes show in Kilex by themselves.** Quick check on return after 10 minutes, then live updates while the app is open (PLAN_MELO_WAY.md steps 4–5).
- **Extension updates itself.** Ship spotify.kxt inside the app and replace an older installed copy
  on start, so an old extension never hides new features.
- **Search badges.**
- **YouTube Premium downloads.** With a Premium account, download the higher-quality audio
  Premium allows.
- **Take it with you.** Copy a Spotify playlist to YouTube Music, or download it for offline.
- **One Liked.** Liked songs from both services as one list.
- **Missing on the other side.** Songs you have on one service but not the other.
- **Queue design from your pictures.** Waiting for the screenshots.
- **Sign-in fix.** Waiting to hear which sign-in, and what goes wrong.
- **Kilex name and logo.** The dev build still says "Meth" on the phone; give it the Kilex Music name and logo.
- **Not interested** to the service that suggested the song, plus a local hide list.
- **Send listens to Spotify** (history), a switch in Sources, off by default; YouTube Music history always on. **On hold (2026-11-25):** the owner will decide with the other developer. Options: Myspoti hidden Web Player (real plays + same queue, costs data/battery) or a play report (cheap, unproven).

## Done

- 2026-12-03 (meth-fixes-8): Saved in sheet (tick, untick, remove); Mix this playlist (order, transitions, preview); editor waves for any pair and a playing line; Search can move anywhere in the nav bar; Home sign-in card closes.

- **2026-12-03 batch 2 (APK meth-fixes-7):** player menu by use with one icon each, AutoMix page + Transition editor with DJ presets and six new effects (D43), meter slider on every Settings page, New page restyled without the duplicate Collaborative row, one Discord card when Spotify shows the song (D44), song story for every Spotify row, shuffle/repeat on again.

- **2026-12-03 batch (APK meth-fixes-6):** skull app icons, no ring on the Home profile, grey Spotify songs fixed (D42), Show on player page, song story for Spotify songs, Match on Spotify for local files, shuffle and repeat on the player, Edit AutoMix (first version), YouTube lists stay on YouTube (D41). Phone test left.

- **Where downloads go, Spotify liked songs, Library wording (2026-11-29):** Save downloads to (two tiles) with Move / Not now for older songs; liked songs from Both, YouTube Music or Spotify; Quick tiles can be turned off. Phone test left.
- **Look page, Quick tiles, new Settings search (2026-11-28):** Speed and battery inside Look, Language row on the main page, four editable Quick tiles, search pill with recent/popular and lit matches. Phone test left.
- **Settings round 3 (2026-11-28):** overlap fix, even squares, White accent default, readable switches, Lossless card, Paste everywhere, lyrics quote mark, upgrade-after-miss fix, Customise Library. Phone test left.
- **Settings round 2 (2026-11-28):** accent colour, bottom sheets, jump-and-flash search, Who does what sliding switch, shortcut cards, brand icons, overlap fix, Monochrome once, EQ mode switch, player style drawings. Phone test left.
- **Settings new look (2026-11-28):** soft cards, key toggles, icon wells, tiles and step sliders, page drawings, new main page, logo pills on the services page, Discord tiles, Extensions cards, DJ place in Beta. Phone test left.
- **Settings redesign (2026-11-28):** main page in four groups, 12 pages, Paste on link boxes, Discord (pinned preview, looks, chips), Spotify Canvas page, Speed presets, cache sizes, swipe choice, EQ chips, Add a source, Drive and Listen Together folds, watch steps. Phone test left.

- Spotify songs start faster (extension 1.19). Spotify as the source for every song on Premium, with logos on the Play from line (2026-11-28, not yet on a phone).

- 2026-11-28 (extension 1.18): Your Episodes plays in METH; white Play, small white logo and bold counts on artist pages, YouTube subscribers under the name; blue Liked songs card; themed artist ⋯ menu; Settings on top of the account box; Spotify search chips with Profiles; plain Send listens status; playlist suggestions never empty, added songs show at once.

- 2026-11-27: Play songs YouTube doesn't have, from Spotify, in METH's player (Widevine; source EXTENSION; Settings switch; ads never skipped) — extension 1.17. Untested on a phone.
- 2026-11-27: Spotify/YouTube artist page look (logo chip, green Play, blue tick, gold pill, Liked under buttons, latest release card), profile ⋯ menu with Block, "Profile" in search and people in All, settings groups, short play chips, artist tap follows the song (extension 1.16).
- Send listens to Spotify, part 1 (2026-11-27, extension 1.15): silent METH device on Spotify Connect, history and Wrapped. Untested on a phone.

- Extension auto-update (2026-11-27): daily check of meth-releases, signed newer kxt swapped in; app update dialog points at meth-releases.

- Spotify matched to the source (2026-11-27, extension 1.14): Spotify artist page with badges and discography, play counts, source-matched radio/share/artist actions, profile search and pages with follow and block, Your profile.

- 2026-11-26: Mix crash fixed, Mix from history and likes with real pictures and proper names, saved mix opens full; Radio reorder crash fixed; comments in the cover corner; quality badge names the source; download fallback notice.
- 2026-11-26: clear message for old extension files; pasted Spotify and YouTube Music links open at once; Spotify search suggestions (extension 1.6).
- 2026-11-26: Meth name and package; smooth chip reorder; Mix builder; Taste match; collaborative via the playlist form; Radio customise (order, opens on); settings search finds page settings; downloads follow add-on quality; comments and moments on the player.

- **METH batch 2** (2026-11-26): white logo, Radio logos by section titles, New sheet with every row working (collaborative, Make a mix, Blend, CSV import), drag to reorder mood chips, red DJ button, DJ card position, one DJ card, owner's Home defaults, all translations, stale code removed.

- **METH batch 1** (2026-11-26): ping and add-on check removed, JioSaavn removed, Spotify links in Search, SponsorBlock, Like all, Radio Both, new defaults (see METH_CHECKLIST.md).

- **Kilex DJ steps 0–1** (2026-11-25): Home card, chips, Familiar · Mix · New, own Gemini key with test, daily budget, mix without AI as fallback, skip memory.

- **Queue shows who recommends.** Spotify or YouTube Music logo by the AutoPlay heading.
- **Spotify edits through the Web Player's own calls** (extension 1.4): likes, saves, follow, playlist add/remove go the way open.spotify.com sends them; notification heart follows Sources; old Spotify playlist pages open as the extension's page; edit results in Copy log.

- Spotify the Melo way (extension 1.3): likes change at once, newest tap wins, undo if refused, kept offline and sent later; Spotify playlists you made can be renamed, deleted and have songs removed; new playlists can be made on Spotify; saved copies are edited in place; Spotify likes show a full heart.
- Recommendations from Spotify really come from Spotify: the All chip and autoplay use Spotify's radio; failures are logged.
- Spotify likes, saves and add-to-playlist use Spotify's Web API (GraphQL as backup); playlists update right after a change.

- No match: tapping it looks again (videos too) and plays; if still nothing, it plays in Spotify.
- Queue vibe chips work like YouTube Music: they replace what comes after the song, even in a mix.
- Spotify: like songs, save playlists and albums, add songs to your playlists and Liked Songs.
- Recommendations from Spotify (its own radio) or YouTube Music, YouTube Music as the fallback.
- Settings > Sources: likes, recommendations, Home, Search tab, Explore and Radio defaults.
- Spotify playlists draw from their first page; your Library playlists are read ahead.
- Home stays on screen while it refreshes; rows no longer vanish and come back.
- New Explore/Radio service switch.
- Home opens at once from the last Home kept on the phone, then refreshes.
- Rows and chips take a sideways swipe more easily.
- Spotify logo in its own green.
- Radio: a long list of your mixes shows as a grid of covers.
- Queue chips (Familiar…) keep the station's music videos instead of cutting it to one song.

- Service logos instead of letters (rows, mood chips, Library, Explore/Radio switch).
- Spotify rows and mood chips retried while the extension starts; refresh reloads the chips.
- Queue vibe chips fixed at the top of the queue, for every song.
- Best Part button stays through the best part; worked out as the song starts.
- Library: Replay on History, New playlist and Import behind +, folders drawn like playlists.
- Explore and Radio: YouTube Music / Spotify switch.
- Spotify songs with no YouTube Music match open in Spotify.

- Queue vibe chips (Familiar, Discover, Deep cuts…) with a light running round the chosen one.
- Speed dial follows the chosen mood.
- Fixed: Spotify search and Spotify moods always came back empty.
- Share card shows only the animated covers a song really has.
- Search tabs: YouTube Music · Spotify · Library; the Add-ons tab removed.
- Mood chips from both services; a shared mood opens both.
- Spotify library and playlists kept on the phone, so they open at once.
- Song story easier to read; one place for Home options.
