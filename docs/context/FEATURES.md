# Features — what Kilex Music does, where it lives, how far it is

State: **Done** (built, in an APK), **Untested** (built, not yet tried on the owner's phone),
**Partial**, **Planned**. File details are in `ARCHITECTURE.md` §6. Update this when a feature changes.

## From BitChord (keep working, don't redesign)

YouTube Music Home, Explore, Radio (mixes), Search, Library, artist/album/playlist pages, the Now
Playing player (Canvas videos, synced lyrics incl. word-by-word, lyrics share cards, Automix, Best Part,
video/song switch, sleep timer, equaliser), downloads, Listen Together (Go backend), sign-in to
YouTube Music, Spotify playlist import (BitChord's own sp_dc reader), TV and Wear OS apps,
widgets, settings. How it works: `docs/HOW_BITCHORD_WORKS.md`.

## Kilex additions

### The Spotify extension — Done
- Spotify is a signed file, `spotify.kxt`, added in **Settings → Extensions**. Without it the app is a
  full YouTube Music player. Uses the Spotify session from Settings → Accounts (pasted sp_dc).
- Gives: Home rows, Library (playlists, albums), playlist/album pages, moods, search, like, save,
  add to playlist, remove from playlist, rename, create and delete playlists, liked song ids, radio.
  Version 1.3. Edits go the way Spotify's apps send them (`SpotifyEdits.kt`), Web API second.
- Planned: the app ships the kxt inside it and updates an older installed copy on start.

### Sources settings — Untested
Settings → Sources. Where likes go (YouTube Music / Spotify / both), where recommendations come from
(Up next: YouTube Music by default, Spotify radio, or main account), which Home (Both by default),
which Search tab opens first, whether Explore and Radio start on Spotify, play from (YouTube first).

### Home — Done
- **Both / YouTube Music / Spotify** Home, rows labelled with the service's logo.
- **Customise Home**: rearrange and hide rows. Also reachable from Content preferences.
- Opens at once from the last Home saved on the phone, then refreshes in place. Rows don't vanish
  and come back; Speed dial doesn't jump (Untested).
- Spotify's "Your mixes" shown as a grid of covers when long.
- **Moods**: chips with pictures from both services; a mood shared by both opens both; choosing a
  mood keeps Speed dial and Quick picks, filtered to the mood.

### Library — Done
- One list from both services. Kind chips (playlists, albums, artists…), source pill/logo, sort,
  grid switch. One Liked Songs entry per service (no duplicates).
- History/Replay at the top; New playlist and Import behind the + button; folders and downloads
  drawn like playlists.
- Spotify playlists and their songs kept on the phone, so they open at once. Library playlists are
  read ahead in the background. Long playlists show the first page first (Untested for 1000+ songs).
- Spotify playlists and albums can be saved to / removed from your Spotify library.
- Spotify saved albums and followed artists show under the Albums and Artists chips (extension 1.7).
- Sources: Both / YouTube Music / Spotify (no "On this phone"); Downloaded chip in each.
- Sort: Recents, A to Z, Z to A, Recently opened, Creator. Sort and grid buttons above Downloads.
- "Connect Spotify" card when the add-on is in but no account is signed in.
- Grid is 3 across (Radio's mix size). Downloads chip shows downloads from both services. Edit order: covers, pick, Select all, Delete.
- Player: comments button readable in the top-right; Moments tab in the comments sheet; tap the quality line for the Audio Pipeline.
- Spotify tab search: songs, artists, playlists and albums show while typing.
- Your own Spotify playlists: Edit details (cover and name together).
- Picked songs: the heart unlikes them all when all are liked.
- Home: a round Customise button ahead of the chips.
- Podcasts chip: your Spotify shows and Spotify's own podcast rows.
- Your own playlists: Suggested songs from YouTube Music or Spotify, Refresh, + to add.
- Lossless: Monochrome (built in) plays FLAC when it has the song; Settings → Sources has a Lossless card for Wi-Fi, mobile data and downloads.
- Artist menu: Don't play this artist (skipped in playlists, radio, AutoPlay and the DJ).
- Player lyric strip: a long line slides along instead of "…".
- Player three dots → Speed & pitch: Slowed + reverb, Sped up, Nightcore, dials, remember for this song.
- Moments: the bubble rises with waves on its seek-bar dot; the cover glows on a "drop"; others at the same second float up as faces; double-tap a bubble for hearts (kept on the phone); 🔥 on the most-liked moments' dots.
- Spotify search: songs and artists while typing; Top result card. Change cover on your own Spotify playlists.
- YouTube Premium audio: Premium and ordinary streams asked together, the faster one plays.
- Spotify podcasts: followed shows on Home's Podcasts chip and the Library's Podcasts chip; episodes play the publisher's own audio (not Spotify-only shows).
- Chips: Downloads, Playlists, Mixes, Podcasts, Songs, Albums, Artists, Profiles, Device files (X clears). Three dots on each row. Green mark on downloaded playlists and songs. Edit order (drag) and a "Your order" sort. Songs added to a downloaded playlist download by themselves.
- Source switch is Radio's (Both / YouTube / Spotify); History button only on Library.
- Playlist page: hold a song to pick several (Select all, Download, Add to Liked, Remove). Invite collaborators on your own playlists (YouTube and Spotify).

### Search — Done
Tabs **YouTube Music · Spotify · Library** (two tabs without the extension). The old Add-ons tab is gone.
Default tab set in Sources.

### Explore and Radio — Done
A sliding YouTube Music | Spotify switch (logos, service colour), shown only when the extension is in. Radio also has **Both** (default): both services' mixes in turn, each card with its logo. Paste a Spotify or YouTube Music link in Search and it opens at once. The Spotify tab shows Spotify's own suggestions while typing.

### Playing Spotify songs — Untested
- A Spotify song is matched to a YouTube Music song or video (strict match, live/remix kept apart),
  saved on the phone. Misses are retried after a day.
- **No match:** tapping it searches again (videos too) and plays. If still nothing, it opens the song
  in the Spotify app. Rows with no match are dimmed, not hidden.
- Spotify songs play Spotify's own audio in METH (Free and Premium), no YouTube search first; Free hears Spotify's ads, played in full before the song. Play from → YouTube finds the YouTube copy (D38).

### Queue vibe chips — Untested
Familiar, Discover, Deep cuts… at the top of the queue, for every song. Choosing one replaces
everything after the current song with a new station of about 40 songs, like YouTube Music — also
when playing from a mix. Spotify radio is used when recommendations come from Spotify.

### Spotify actions — Untested
- Like: goes where Sources says (YouTube Music, Spotify or both). Song menu and player heart.
  The heart changes at once; the newest tap wins; Spotify refuses → it goes back with a message;
  offline → kept on the phone and sent when back online (`ExtensionLikes.kt`). With likes going to
  Spotify, songs liked on Spotify show a full heart (through their saved YouTube match).
- Spotify playlists you made: rename, delete and remove a song from the Library and page menus;
  removing from Liked Songs un-likes. Changes show at once and the saved copy is edited in place.
- New playlist: the form has YouTube Music / Spotify pills. Default YouTube Music, Spotify when
  likes go to Spotify only.
- Add to playlist: the picker lists your Spotify playlists too, and Spotify Liked Songs.
- Radio from Spotify for "up next".
- Planned: reorder Spotify playlists. "Not interested" to Spotify. Live updates from the Spotify app.
- Recommendations from Spotify: the "All" chip and autoplay use Spotify's song radio (what
  Spotify's app plays next); a YouTube vibe chip still uses YouTube Music. When Spotify gives
  nothing, YouTube Music fills in and the reason is logged (tag `Kilex` / `KilexSpotify`).

### Song story — Done
Tapping the player's title opens the song's story: plays/likes, Start radio / Album / Artist,
Genius "what it's about" and explained lines, YouTube Music's Related, credits, the artist's story.
Half-height sheet; rows only take sideways swipes.

### Look — Done
Service logos instead of letters, Spotify logo in its own green, YouTube red; BitChord's design system everywhere.

### Kilex DJ — Untested (Beta, off by default; on in Customise Home)
A card at the top of Home makes a mix for you: your songs now, songs you loved and forgot, and new finds from YouTube Music (and Spotify radio with the extension). Type any request in the Ask box, or tap a chip (For you, Forgotten favourites, Something new, time of day, Workout, Focus, Party); Familiar · Mix · New. With your own free Gemini key it names the mix and orders it; without it, the app picks alone. Skipped songs and artists are left out for a while. Hide it in Customise Home.

### New menus, part 1 — Untested (2026-11-30)
- Hold a song or card: a short popup with the most used actions and More…. The ⋮, ⋯ and More…: a full sheet (item on top, three tiles, groups, red rows last).
- Player ⋯: Speed & pitch, Sleep timer (inside the sheet), Equalizer tiles. Artist page ⋯: artist sheet. Save to playlist and New playlist in the same look.
- Spotify-only listeners get Like, Dislike and Add to playlist in menus and the player's star.

### New menus, part 2 — Untested (2026-11-30)
- Every pop-up (Song info, language, update, Cast, sound path, confirm boxes) and drop-down in the menus' look, no blur. Library sort menus and the account sheet too.
- Reorder: hold anywhere on a row; the list scrolls by itself near the edge.
- Customise Home opens as a sheet over Home.
- Account sheet: big picture, who is signed in, Your profile, Settings, History, Customise Home, Switch account.
- Customise Home: the full page in Settings; Home's button opens the same screen as a sheet (✕ undoes, ✓ keeps).
- Play all on Quick picks, Recents and Listen again.
- New playlist: Private / Unlisted / Public switch under the name.

### Welcome screens — Untested (2026-11-30)
New installs see the mock's welcome (`ui/onboarding/`): the METH logo draws itself, fills and beats with rings while six short clips loop behind (cut into one 0.8 MB file); language button, Get started, I have a backup (restores a METH backup file and goes to Home). Then All your music / Sing along / Know the song with real app clips in a phone frame, your name (empty box, live greeting), Continue with YouTube Music, Add an extension (file picker, then the extension's own sign-in), All set with only what really got connected, and confetti from Take me home. Skip on the middle pages, small vibrations on taps. The old two-page welcome is gone. Light to run: the app behind is not drawn while the welcome covers it, the blur is a tiny pre-blurred copy of the loop, the logo trace is a sliding dash with a glow made once. YouTube sign-in (everywhere, new sign-ins only) saves by itself once the signed-in page settles; "Use this profile" stays as a backup.

### METH clean-up — Untested (2026-11-26)
No who's-online ping, no add-on phone check or lossless-only block, no JioSaavn. SponsorBlock switch for video versions. "Like all songs" on playlists/albums. History button on every main page. Defaults: DJ off, Home picture off, music videos as audio.

### METH batch 2 — Untested (2026-11-26)
White METH logo in the app (bigger on Home). Radio with Both: logos only by section titles. Library's floating **New** button sits above the tab bar and mini player; its sheet keeps one height. YouTube Music: New playlist, Collaborative playlist (invite link), Make a mix (type or tap, it plays), Blend (your top songs, a friend adds theirs). Spotify: New playlist, Collaborative playlist, Blend (Spotify's own invite). Import: Spotify link or CSV file. Hold a Home mood chip and drag to reorder. Red DJ button at the top while METH DJ is on. DJ card is one card; choose Top / After first row / Bottom in Customise Home. Defaults: Top picks, Find your mood, videos and DJ off; mood pictures on.

## Planned (see `/ROADMAP.md` for order)
Edit Spotify playlists · Spotify audio in-app · extension auto-update · search result badges ·
YouTube Premium downloads · "Take it with you" (copy a Spotify playlist to YouTube Music / offline) ·
One Liked (both services as one list) · "Missing on the other side" · queue design from the owner's
pictures · sign-in fix · rename the app to Kilex Music with its own logo · Spotify artist pages
(postponed by the owner) · listening history sent to Spotify · not interested routing.

## Ideas the owner asked for earlier (from the Myspoti days; not built here yet)
Recommendation provider per area (Home / Up next / radio / playlist suggestions = Spotify, YouTube
Music or both), listening-history destinations with clear sync status, quality profiles per network
and headphones, hi-res / bit-perfect output, per-source quality, settings export, adaptive glass for
slow phones, advanced sort/filter and smart collections, multi-select in the queue, "Surprise me",
comments/moments on songs, Spotify Jam, friend activity, Blends, Spotify Connect. Source: Orpheon
issue #331 text in `archive/USER_REQUESTS.md` (Nov 24) and `HISTORY.md`.

## Meth batch 3 (2026-11-26)
- App name **Meth**, package `com.meth.music`.
- Home mood chips: hold and drag, smooth, row scrolls at the edges.
- Library **New**: Playlist / Collaborative (same form as Add to playlist, Collaborate switch, share link), Taste match, Mix (pick artists or genres → Adjust → Play or Save). Spotify tab: Playlist, Collaborative, Blend.
- Radio: Customise button: opens on Both / YouTube Music / Spotify; drag sections into your order.
- Settings search: finds settings inside Customise Home and Sources; several words work.
- Settings search from the main page: each result names its page; a tap opens it and the setting flashes three times.
- Settings accent colour (Look): 8 choices, including the playing song's colour. Pop-ups are bottom sheets.
- Settings new look: page drawings (sound, crossfade, player, lyrics, storage bar), tiles and step sliders, logo pills with a choice sheet on the YouTube and Spotify page, Discord tiles, Extensions cards, METH DJ place in Beta.
- Settings layout (2026-11-28): main page in four groups that open 12 pages, each row saying what is set now; Paste on every link box; Discord preview pinned with ready looks; Spotify Canvas works without the extension; Speed and battery one-tap choice. Untested on a phone.
- Settings top (2026-11-28): four Quick tiles (tap flips, hold opens the page; Edit picks four of eight), round search with recent and popular searches and lit matches. Speed and battery now lives on the Look page; Language has its own main-page row.
- Downloads use the add-on quality you pick (Hi-Res / CD → lossless, High Fidelity → high, Data Saver → standard).
- Player: comments chip (count) beside Best Part; comments sheet with replies and tappable times; moment bubbles with the writer's picture; dots on the seek bar.

## Meth batch 8 (2026-11-26) — Untested
- Add-on and Monochrome songs start without a wait: the next 3 are found ahead. Settings: "Start songs in lossless" (on = wait at the start, off = swap during the song).
- Quality line always shows something (Standard / Data-Saver for YouTube's smaller copies).
- Tap the quality line → Play from: pick a source, it switches without a break; under it, what the audio is now and the full pipeline. "Try in this order": drag the sources; every song (YouTube or Spotify) tries them from the top, "the song's own service" is one row (D44). Picking an added source moves it to the top.
- Sources → Lossless → Manage: Monochrome page with servers, Check servers, Test the module.
- Speed & pitch and Sing are sheets from the player's three dots. Sing: Karaoke / Duet / Original, Classic / Band / Smart.
- Don't play this artist: artist page (dots beside Share) and every song menu.
- Song menu: Save cover art; player menu: Save queue as playlist.
- Discord (Settings → Discord): preview on top; your own name, lines, pictures and buttons; clear when paused.


## Release batch part 1 (2026-11-26)
- Library: hold to pick several playlists (download, add to Liked, delete, select all); Downloads chip has its own filters; picked chip moves to the front.
- Explore: Both, and Customise (order, hide sections). Radio Customise shows which service each section is from. Library and Search use the same switch; Search has a Library side.
- Song menu: Switch source opens Play from. Songs by a Don't-play artist are greyed out.
- Monochrome page test: pick from the songs found, then Play it.

## Release batch part 2 (2026-11-27)
- Playlists: genre chips (Afrobeats, Bongo Flava, Gospel…), learned from MusicBrainz per artist and kept on the phone; stacked faces of a shared playlist's people; suggestions from YouTube, Spotify or Both, each marked.
- Lyrics: a Sing mic with a voice slider.
- Chips and the service switch follow Liquid Glass.

## Release batch part 3 (2026-11-27)
- Sing has an AI engine: a one-time 9 MB download, then the voice is taken out by a model that listens to the song, nothing runs while it is not picked.
- A Mix saved from New → Mix gets new songs every day.
- Spotify shared playlists show their people's faces. Discord shows the METH logo small by default.

## Release batch part 4 (2026-11-27)
- Sing is marked Beta. The lyrics mic is off unless turned on in the Sing sheet; tap to sing, hold for the voice slider. Sing resets on every new song.
- Playlist genre chips come much faster and there are more of them.
- Spotify's Explore opens at once.
- New → Mix with only artists makes YouTube Music's own mix (it keeps it fresh); it shows as "Mix" in the Library.
- Settings has a Sing (Beta) switch, off at first. Off, Sing is nowhere in the app.
- The Mix page tells you if Save makes a YouTube Music mix or a METH playlist refreshed every day.
- Playlist genre chips fill in within seconds and there are many more (a genre with about 15 songs gets a chip).

## Spotify matched to the source (2026-11-27) — Untested

- Spotify artist page: verified, monthly listeners, your #N artist pill, liked songs by them, latest release, albums, singles and EPs, compilations, appears on, fans also like, follow.
- Play counts on Popular rows and in the Song story (Billions Club).
- Spotify songs: Go to radio, Share and Copy Spotify link, Go to artist on Spotify.
- Profiles search filter, profile pages with follow and block, Your profile in the account picker.

## Extension auto-update (2026-11-27) — Untested

- Extensions update themselves once a day from METH's releases page (Settings → Extensions → Update automatically; tap to check now). The app shows its own update prompt from the same page.

## Send listens to Spotify (2026-11-27) — Untested

- Settings → Extensions → Send listens to Spotify (off by default), Only on Wi-Fi. A silent device called METH plays the same song on Spotify, so it counts in history, Wrapped and top artists. YouTube songs count when Spotify has the exact same song.
- Downloads (2026-11-29): Save downloads to Inside METH or Music folder, with a Move / Not now card for older songs; Download liked songs from Both, YouTube Music or Spotify.

## 2026-12-03 additions
- App icons: blue skull (default) and seven skull choices (Settings → App icon).
- Player menu: Show on player (the player's switches), Edit transition (Edit AutoMix per song pair).
- Player: shuffle and repeat beside the skip buttons (switch in Settings and Show on player).
- Local files: Match on Spotify (hold menu) for listens, Canvas and lyrics.
- Player menu by use: Save, Download, Story, Share on top; one icon per row.
- AutoMix page (coming mixes) and Transition editor: fade curves, length, entry point, Fx per side, ten DJ presets (reverb, backspin, tape stop, loop roll, lo-fi, 3D orbit among them), Hear it.
- Settings sliders: a meter that follows the finger and snaps per level, every level named.
- New page: plain icons; Collaborate lives in Playlist.
- Discord: one card when Spotify already shows the song.
- Save to playlist: "Saved in" ticks the playlists that already hold the song; untick to remove.
- Mix this playlist: under a playlist's header; songs in mix order, a transition between each two (edit, hear), drag to reorder, Play mix.
- Transition editor: each song's whole waveform for any pair; a red playing line; tap the deck to jump.
- Nav bar: Search can sit anywhere.
- Home: the sign-in card has a ✕ (Customise Home brings it back).
