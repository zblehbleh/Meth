# Decisions — choices already made

Newest first. Each one: what, why, and who decided. Don't undo one without asking the owner.
Add new ones at the top in the same short form.

### D36 · 2026-11-30 · Welcome: clips inside the app, one name
The welcome's videos ship inside the APK (about 2.2 MB, squeezed), so a first start with no data still looks right. The background is one file with the six clips already cross-faded. The name typed on the welcome is the one name setting the app already had (Listen Together's); no second name. Owner.

### D35 · 2026-11-29 · Keep the app's look; take only the new compact menus
The current UI stays (screens, player, nav bar, liquid glass). From the redesign mocks only the compact menus (sheets, hold popup) and small pages like Speed & pitch are built. Each new menu replaces the old one (old code deleted), and one menu is used everywhere it appears. Plan: `PLAN_MENUS_AND_ONBOARDING.md`. Owner.

### D34 · 2026-11-28 · Settings accent, bottom sheets, search that jumps
Settings pages use the listener's accent colour (Blue default); the rest of the app keeps its theme. Pop-ups rise from the bottom with a grab bar, list choices are tiles, the main button is filled in the accent. Searching from the main page opens the setting's page and flashes the row three times. A switch of 2 or 3 modes is a sliding tile switch with logos or icons (Who does what, Equalizer). Owner approved accent and highlight; chose Idea A.

### D33 · 2026-11-28 · Settings: tiles and sliders, never drop-downs or short forms
Ranges are sliders (cache limit, quality as step dots), 2 to 6 choices are tiles (with an icon or a small drawing), only long lists (languages) open a sheet. Services are shown by their real logo and full name, never "YT" or "Sp". Nothing scrolls sideways; chips wrap. A redesign never drops a setting (run the checklist compare). METH DJ settings live in Beta features. Owner, 2026-11-28.

### D32 - 2026-11-27 - Spotify-only songs play through the METH device, ads never skipped
A song YouTube Music lacks plays from Spotify's own file in METH's player (source EXTENSION, last, never searched). The file is asked for only when the song is playing, through the hidden METH Spotify device, so it is a real Spotify play. If Spotify wants an ad first the song is not played (METH can't play Spotify ads yet); never skip or block an ad. Owner, 2026-11-27.

### D31 · 2026-11-27 · Release builds keep what the extension calls
The extension runs on the app's own classes, from code R8 never sees. Every app class it uses must have a full `-keep … { *; }` rule in `app/proguard-rules.pro` (today: `extension.**`, `data.spotify.**`, `Http`, `TrackLog`, `SpotifyToken`, Kotlin, coroutines, serialization, OkHttp). Without it R8 renames or reshapes methods and Spotify silently stops in release only. Before handing over a release APK, run `python scripts/check_extension_release.py` (it must say OK).

### D30 · 2026-11-26 · The Discord card is the listener's, like Mochy's
Every line, picture and button is set on the Discord page (one `PresenceSettings`). Pictures made on the phone go to free hosts (catbox, uguu) only when the listener picks them. No BitChord links. — Owner.

### D29 · 2026-11-26 · Add-on copies are found ahead, and answers are kept
The next 3 queue songs are looked up on add-ons while the current one plays; found (15 min) and not found (30 min) are both remembered, so no song waits and a known miss never swaps mid-song. The listener chooses wait-at-start or swap-during-song ("Start songs in lossless"). The quality line is never empty. — Owner.

### D28 · 2026-11-26 · Sing is a filter, not AI, and is not saved
Sing cuts the centred voice with mid/side filters (offline, instant). It resets when the app restarts so a song is never missing its voice by surprise. — Owner asked; research: people want it to reach zero and change with no silence.

### D27 · 2026-11-26 · A song's sound is for that song
Speed, pitch and reverb changed in the player last for that song only, unless "Remember for this song" is on. The next song goes back to the speed in Settings. One speed flow (`AppSettings.playbackSpeed`), no second player setting. — Owner: "easier to change per song".

### D26 · 2026-11-26 · Monochrome takes only real FLAC
Monochrome is built in like YouTube and asked only when quality is Lossless. A file whose first bytes aren't FLAC is a miss, so YouTube plays it. It is waited for up front (direct stream), so FLAC plays from the first note rather than cutting in. — Owner: "fast and seamless".

### D25 · 2026-11-26 · One list of playlist suggestions, two services
A playlist's suggestions are always `DetailPage.suggestedSongs`; the listener picks whose (YouTube Music or Spotify). No second "Recommended" list. — Owner asked for Myspoti's feature.

### D24 · 2026-11-26 · Podcast episodes play the extension's own audio
Episodes are not matched on YouTube Music. The extension gives a fresh link to the publisher's own
file each time one plays (`ExtensionService.audioUrl`). Spotify-only shows don't play. — Owner asked for Spotify podcasts.

### D23 · 2026-11-26 · Premium audio races the ordinary stream
With YouTube Premium audio on, both streams are asked for at once. Premium gets a 2-second head
start, then the first good answer plays; Premium rests after repeated losses
(`StreamResolver.fastestInnerTubeX`). Starting fast matters more than the higher bitrate. — Owner (speed first).

### D22 · 2026-11-26 · Meth makes its own Mix and Taste match
YouTube Music's own Mix builder and Taste match run on its servers with no public way in. Meth
copies how they work, not their API: Mix = your picks' songs (search) + YouTube Music radio of
them, tuned by variety, discovery and filters (`dj/CustomMix.kt`); Taste match = a collaborative
playlist that starts with your top songs, shared by its invite link. Spotify's Blend is Spotify's
real one. — Owner request + design.

### D21 · 2026-11-26 · Collaborative and Blend follow each service's own way
YouTube Music: a collaborative playlist is unlisted with an invite link (`ACTION_CREATE_COLLABORATION_INVITE_LINK`); YouTube Music has no Blend, so METH's Blend is a collaborative playlist seeded with your top songs. Spotify: the invite-collaborators link and Spotify's own Blend invite, through the extension's `invite(kind, name)`. "Make a mix" uses the DJ's engine (`playDjMix`), not a second one. Settings pages: only the first card loses its header. Owner asked; decided by Claude.

### D20 · 2026-11-26 · No BitChord checks, no JioSaavn
METH sends nothing to BitChord's presence counter or add-on verification service: both are gone from the code. Add-ons are added and used without phone verification and without the "lossless output only" block. An add-on that itself demands BitChord's verification answers 401 and shows "This addon only works in the official BitChord app" (nothing we can fix: it trusts only BitChord's signed tokens). JioSaavn is removed. Still on BitChord servers (owner: keep for now): Listen Together, invite links, the Discord "Visit" button. — Owner.

### D19 · 2026-11-26 · The app is METH
Name on screen: **METH** (caps), full name **Music Experience That Hooks**, version 0.0.1 pre-release. Never "BitChord" or "Kilex Music" on screen; BitChord stays in code, package and protocol names (addons expect them). Credits stay in THIRD_PARTY_NOTICES. Priority: name and logo, then features and back end, looks last. Feature list: METH_CHECKLIST.md. — Owner.

### D18 · 2026-11-25 · Kilex DJ lives inside the app
The AI DJ is app code (`app/…/dj/`, picker rules in `shared/…/data/dj/DjPicker.kt`), not an extension: it uses no Spotify code and needs Home, the player and listening stats. It must never block music: code finds and checks every song, the AI only chooses by number and names the mix, and without a key or when Gemini fails the mix is picked by code. The key is the listener's own, kept with Android Keystore, never backed up, never in a link. — Owner.

### D17 · 2026-11-25 · Where Spotify changes go, and defaults
Likes follow Sources → "Liked songs go to" (default YouTube Music). Playlist changes go to the playlist's own service. A new playlist is made on YouTube Music by default, on Spotify when likes go to Spotify only, and the form's pills change it. Recommendations "All" is the chosen service's radio; a YouTube vibe chip stays YouTube's. All Spotify requests stay in the extension; the app only uses the contract. One way to say "like on both": "Both" (the hidden copyLikes setting is gone). — Owner.

### D16 · 2026-11-25 · Spotify likes and playlists the Melo way
When likes go to Spotify, and for Spotify playlists, use Melo's calls (collection/v2/write, Playlist4 changes) and Melo's seamless handling: the screen changes at once, one request per item, undo only if Spotify refuses, keep and resend when offline, saved playlist copy updated in place with no refresh. Playback stays as it is (BitChord's YouTube side). Sign-in stays as it is (the app already has password and cookie sign-in). No-match songs must play from Spotify, never by opening the Spotify app. Plan: PLAN_MELO_WAY.md. Replaces D15. — Owner.

### D14 · 2026-11-25 · Docs hold engineering rules only
The repo docs contain only the rules that stop the app from breaking (build, contract, structure).
No lectures or warnings about other services' rules. Licence credit stays (GPL-3.0). — Owner.

### D13 · 2026-11-25 · Up next defaults to YouTube Music
Recommendations for the queue come from YouTube Music unless the owner picks Spotify radio in
Settings → Sources. YouTube Music is also the fallback when Spotify gives nothing. — Owner asked for
the choice; default kept on the faster, always-available source.

### D12 · 2026-11-25 · No match plays anyway
A Spotify song with no YouTube match is never silently ignored. Tap → search again (videos too) →
play. (Opening the Spotify app was dropped by D16: no match → skip and mark it.) Dimmed, not hidden. — Owner, repeated many times, "top priority".

### D11 · 2026-11-25 · Queue chips replace what comes next
Choosing a vibe chip rebuilds everything after the current song (like YouTube Music), even in a mix.
It doesn't only change the autoplay tail. — Owner.

### D10 · 2026-11-25 · Show saved first, refresh in place
Home, Library and Spotify playlists draw from the phone first, then refresh without blanking or
moving rows. — Owner ("seamless, no jumping").

### D9 · 2026-11-25 · Logos, not words
Sources are shown by their logos (Spotify in its green, YouTube red), not by letters or "from…" text. — Owner.

### D8 · 2026-11-25 · Search tabs: YouTube Music · Spotify · Library
Two tabs without the extension. No "Add-ons" tab. — Owner.

### D7 · 2026-11-25 · Spotify is an extension file inside the app
No Spotify code in the app. `spotify.kxt` (zip of dex + manifest + signature) is added in Settings →
Extensions and loaded into the app. Not a separate app. Without it the app works fully. The extension
must not slow the app. — Owner ("an add-on you install… even if someone gets the source they see nothing").

### D6 · 2026-11-25 · Library is shared, whatever the Home choice
Changing the Home source never hides Spotify or YouTube Music playlists from the Library. — Owner.

### D5 · 2026-11-25 · Reuse BitChord, don't redesign
BitChord's screens, theme, player and YouTube side stay. Spotify data is wired underneath into
BitChord's models. New UI only for Spotify-only things, in BitChord's style. Never make duplicates
(two Liked Songs, two search pages). — Owner ("why create new stuff when it already exists").

### D4 · 2026-11-24 · YouTube is the main audio source
Even with Spotify as the main account, songs play from YouTube (BitChord's player). Spotify is the
fallback. — Owner.

### D3 · 2026-11-24 · Write rules for actions
- Like → where Sources says (default YouTube Music; can be Spotify or both).
- Add to playlist → the playlist's own service; a phone playlist stays on the phone.
- Not interested → the service that suggested the song, plus a local hide list (planned).
- History → kept on the phone; sent to each service where possible (planned for Spotify).
— Owner + design (`docs/KILEX_DESIGN.md`).

### D2 · 2026-11-24 · Build on BitChord, not on Myspoti
Myspoti (the Spotify-first fork) was slow and unstable. The owner chose BitChord (fast, stable,
YouTube Music) as the base and brought Myspoti's Spotify readers in (GPL-3.0, credited). — Owner.

### D1 · 2026-11-24 · Sign in to Spotify with a pasted sp_dc cookie
Spotify stopped allowing the in-app WebView sign-in around 2026-11-16. The owner pastes the sp_dc
cookie, like BitChord's token field. — Owner.

## Release batch (2026-11-26)
- One switch look for every tab: `ServiceSwitch` (sharedUi). Search uses it too, with an optional Library side. Customise (Tune icon) always sits right of the switch.
- Root tab titles live in the top bar on the phone (`AppUiHost.titlesInTopBar`); pages hide their own big title then.
- Monochrome ships off; the listener turns it on. Dolby Atmos off by default.
- Song genres come from MusicBrainz (Deezer fallback) per main artist, cached for good in `playlist_genres.json`, asked only while a playlist page is open. No API keys.
- Small controls take their surface from `AppUiHost.controlSurface` so they follow Liquid Glass.
- AI Sing reuses Automix's open-unmix vocals model and ONNX runtime (no new library, no bigger APK); it maps a song ahead of time and applies the map live, rather than running the model in the audio thread.
- Saved Mixes are playlists with a kept recipe, rebuilt daily (`LivingMixes`), since YouTube Music lets no app create a server mix.
- Sing is per song: it switches off on every song change, so the AI engine never works in the background unasked.
- A Mix of artists is YouTube Music's own radio-builder mix (ids from Wikidata's Knowledge Graph ids); only mixes YouTube can't make fall back to our daily-rebuilt playlist.
- Everything a person sees says METH (or "Meth" in folder names). "BitChord" stays only where a server or another app checks for it, in credits, and in code names.
- Beta features (Sing) are hidden until switched on in Settings, and off means nothing of them runs.
- Genre lookups go many artists per request (Wikidata, MusicBrainz); one-by-one Deezer only for leftovers. Local genres lead an artist's chips.
- The app's name is written METH everywhere a person reads it. Folder names stay "Meth".
- Actions follow the song's source: a song from Spotify (origin EXTENSION with a Spotify id) gets Spotify's radio, links and artist page; YouTube songs keep YouTube's. Artist and profile pages from Spotify reuse the artist page (`DetailPage.serviceArtist` / `serviceProfile`), no second screen.
- Updates come only from `Baraka-kileo/meth-releases`. An extension update replaces only an extension the listener added, only with a newer copy signed for METH; nothing new is added on its own.
- Sending listens to Spotify: one listen in METH is one listen on Spotify, never more. The mirror follows METH (pause, seek, speed), stops at the song's end, never takes playback from another device that plays, never skips or blocks an ad (that song is just not sent). Off by default. (A song METH plays from Spotify on a Free account is different: its ad plays aloud first, see D38.)
- (Changed by D38) Spotify as the source for every song is for Free and Premium. It is saved as `SourceSettings.playFrom`. The extension source is searched only for this pick (`ExtensionSource.picked`), never by the automatic walk.
- GitHub Actions: BitChord's Android Release APK, Check and TV jobs run only when started by hand (workflow_dispatch). On every push they failed and used up the private repo's free minutes. METH is built and tested locally; any new job must be by hand or rare.
- Quality line under the progress bar: playing from Spotify shows "High Quality" and the small Spotify logo (no word "Spotify"); YouTube Music shows only the quality (no logo, no name); other sources keep their name. Logos for every source are in the Play from sheet (owner, 2026-11-28).
- Songs YouTube Music lacks always play from Spotify's audio: no switch for it anywhere.
- Never write code that makes an existing setting meaningless (hard-coded tolerances, forced behaviour). Use the setting; if it seems to be the problem, ask the owner. A wrong match is worse than falling back to YouTube (owner, 2026-11-28).
- Settings layout (2026-11-28): the main page only opens pages (four groups, each row says what is set now, `SettingsHome.kt`); settings live on their page (`SettingsCategory`). A card's header is hidden only when it equals the page title. No coloured icon tiles; one SF Symbol per row, not reused on the same page. Never drop a setting: compare the setters before and after any move.
- A switch shown the positive way ("Volume bar" on = shown) keeps the same saved value and gets a NEW string key, because 20 translations hold the old meaning. Wording-only fixes may change the English value of an existing key.
- Spotify Canvas stays available without the Spotify extension and uses the one Spotify sign-in (`spotifySpdcToken`) shared with the library and the extension.

## D37 · One sheet kit for every menu; hold = popup, tap = sheet (2026-11-30)
- Every menu is built from `ui/components/MethSheet.kt` (sheet, header, tiles, groups, rows, note, pill). No menu draws its own shell.
- Holding an item opens the short popup at the finger (HeldContextMenu) with More…; the ⋮/⋯ and More… open the full sheet. Same actions, most used first, red last.
- An account action shows when the service it can go to is signed in (YouTube Music, or the extension with EDIT), not only YouTube Music. A like with YouTube Music signed out goes to Spotify.
- No blur behind any menu, sheet or pop-up: solid `MethSheetColors` (sharedUi). New pop-ups use `MethAlertDialog`, `MethConfirm`, `MethDropdownMenu`, `MethModalSheet`; never Material's own `AlertDialog` / `DropdownMenu` / `ModalBottomSheet` directly.
- Customise Home: the page stays in Settings; Home's button opens the same full screen as a sheet. Never remove a settings page or control to make a sheet (owner, 2026-11-30).
- Light theme sheets: grey sheet (#F2F2F7) with white groups. Sheets over the player stay dark.
- Song story stays the classic layout (owner, 2026-11-30): no tiles, orbit or bubbles.

## D38 · Spotify songs play from Spotify, YouTube songs from YouTube; Free too (2026-12-03)
- A Spotify song (playlist, album, Liked, Home card, search, Spotify radio) plays Spotify's own audio when the extension can play it (`ExtensionPlayback.direct`). No YouTube Music search first. Without the extension, rows are matched to YouTube Music as before.
- A Spotify song is matched to YouTube Music only when YouTube's copy is needed: the listener picks YouTube in Play from (`playSpotifySongFromYouTube`), downloads it (Spotify's audio is locked), adds it to a YouTube Music playlist, or YouTube's radio needs a seed (`youtubeCopy`).
- Free and Premium both see Spotify in Play from. Premium loads the next song ahead (no ads). Free: each song starts on Spotify first; an ad Spotify puts first plays aloud in full (`NativeEngine.playAds`, `SilentPlayer.runAd`), then the song. If Spotify still holds the heard ad, the device starts afresh. An ad is never skipped unheard. (Replaces D4 for Spotify songs.) — Owner, 2026-12-03 ("even if we keep ads, it's fine").
- A Spotify song with Lossless quality on goes straight to Spotify (no lossless search on other sources first).

## D39 · Blocked songs stay in lists, greyed, and are skipped (2026-12-03)

Don't play this song works like Don't play this artist: the song stays where it is, drawn at 40%, and
playback steps over it unless the listener tapped or queued it. A song is kept by two keys (its id, and
its plain title + main artist) so the same song from YouTube Music or Spotify is caught. See
`AppSettings.blockedSongs`, `Song.notToPlay()`, `PlaybackService.skipBlockedArtist`.

## D40 · Free Spotify plays directly, like Premium (2026-12-03)

Replaces D38's Free path (Spotify starts the song first so its ads play). Like Melo, a Free account's
song is handed to METH's player at once at 128 kbit/s, the file Spotify allows Free. No ads are played.
The old Free path (`SpotifyMirror.freeAudio`) is only used when the file can't be found.

## D42 · A Spotify row is a Spotify song whenever the extension is added (2026-12-03)

Spotify rows play Spotify's audio when "Spotify songs play from Spotify" is on and an audio
extension is added (`ExtensionPlayback.installed`), connected right now or not. They are never
matched to YouTube Music because of a reconnect; a song waits up to 6 s for the extension
(`ExtensionSource.stream`). Matching happens only where YouTube's copy is needed: Play from
YouTube, downloads, the song story's Related, and copying a playlist into YouTube Music.

## D41 · "Play from" changes the song playing now only (2026-12-03)

Replaces D38's sticky pick. Before, one tap on Spotify in Play from was saved, and every next YouTube
song was looked up on Spotify and swapped in, so YouTube Music playlists turned into Spotify songs one
by one ("upgrading"). Now the pick changes only the song playing now and is never saved; a saved old
pick is cleared at start-up. YouTube songs play from YouTube, Spotify songs from Spotify (D38). The
look-ahead swap (`keepPlayingFromExtension`, `lookAheadOnExtension`) was removed.

## D43 · AutoMix is one place; the listener's transition rides AutoMix's own engine (2026-12-03)

The player menu has one AutoMix row: the coming mixes, each opening the Transition editor. A saved
transition (`UserTransitions`, per pair) replaces AutoMix's plan: its fade curves override every
style's faders, its filter/echo/bass swap use AutoMix's own filters, and the six new effects run in
`TransitionFx` inside each sink's transition processor (idle, untouched, unless a mix asks). No
second mixer and no second overview page.

## D44 · One Discord card (2026-12-03)

When Spotify hears the song (Send listens) and the Discord account shows Spotify as its status,
Discord already shows a Spotify card, so METH clears its own (`DiscordRPC.spotifyCardShows`, asked
every 30 minutes). Otherwise METH's card shows as before.

## D45 · Search moves like any tab; Save to playlist also removes (2026-12-03)

Search is one of the nav bar's tabs in Settings → Nav bar, always shown, placed anywhere. The
glass bar's own circle is kept for it only while it is last. Save to playlist for one song shows
the playlists that already hold it, ticked and first ("Saved in"); unticking takes the song out the
same way each playlist page's Remove does (Liked Songs: an un-like). There is no second sheet.
A playlist that can't be read stays unknown, never "not in it".

## D43 · Extension files are read in ranges, and songs keep their source (2026-12-06)
An extension's audio file (no size in its link) is registered in `RangedStreams` and read by
`ChunkedDataSource` in small ranges, retrying on the other links. Automatic quality upgrades never
switch a Spotify song or a hand-picked song, and only cut in during a song's first 60 s. A hand pick
in Play from ignores the quality ceiling and is matched in three looser looks.

## D44 · One source order for every song (2026-12-06)
The stored source list is the whole priority order (`SourceRegistry.reorder`, `inPriority`); kind
ranks only set it once (`KEY_ORDER_V1`). YouTube Music's row is "the song's own service" and
Spotify's audio stays glued under it. Every song, YouTube's or Spotify's, tries the sources above
that row first (YouTube songs: `DirectSourceGate`; Spotify songs: `PlaybackService.routeSpotifySong`,
decided once per song and kept 1 h so a seek never mixes files), then its own service; sources below
it only when its own service fails. Default: each song on its own service until the listener adds
or moves a source. A new source goes just above the own-service row. Picking an added source in Play
from moves it to the top (`moveToTop`), so the next songs follow; picking YouTube Music or Spotify
still changes only the song playing (D41). Drag lists: Play from sheet and Settings → Sources.

