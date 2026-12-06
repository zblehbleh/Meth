# Handoff log — newest first

Every AI adds an entry at the top at the end of its session (or of a big step). Keep it short:
what was done (commits), what is half-done, what is next, anything the next AI must know.
Read the top 3 entries when you start.

---

## 2026-12-06 (night) — Claude Opus 5.5 · Release 0.0.4 published
- Version 0.0.4 (code 45), Spotify extension 0.0.4. Release build prodRelease arm64, zipaligned and signed with this PC's debug key (same cert as 0.0.3), `check_extension_release.py prod` OK.
- Published (owner asked) https://github.com/Baraka-kileo/meth-releases/releases/tag/v0.0.4 as a pre-release with METH-0.0.4.apk and spotify-0.0.4.kxt; notes from docs/release/METH-0.0.4-changelog.md. Phones on 0.0.3 get the update pop-up after the app restarts, and the extension updates itself.
- Local copies: apk-test/release-0.0.4/.

## 2026-12-06 (later) — Claude Opus 5.5 · Source order (D44)
- One draggable order for all sources, in the Play from sheet ("Try in this order") and Settings → Sources. YouTube Music's row is "The song's own service"; Spotify stays under it. Every song tries the sources above it first, Spotify songs too (`routeSpotifySong` in PlaybackService, using DirectSourceGate's look-ahead). A new source is added just above it. Picking an added source in Play from moves it to the top. See D44.
- Phone log before this: Play from Qobuz on Spotify songs now works (5 swaps to FLAC). One Spotify song failed once with "Invalid integer size" (bad cache entry) and played on the retry.
- Known limit: the next song already read ahead keeps the route it was opened with; the songs after it follow a changed order.
- Tests: AddonOrderTest uses `reorder` and has two new cases (own service moves, Spotify follows; move to top).

## 2026-12-06 — Claude Opus 5.5 · Stability: Spotify stops, sources, skips
- Spotify songs stopped at ~9 s: the app read the extension's file in one long request from the first link only. Now `RangedStreams.kt` (generic, no Spotify code) marks extension files; `ChunkedDataSource` reads them in 256 KB ranges, learns the size from Content-Range, and on a failed, cut or stalled range tries the next link (8 s limits, slow hosts tried last). Idea from Revera/Myspoti's CdnItem; no code copied.
- No mid-song switching: automatic upgrades skip Spotify songs and hand-picked songs, and only cut in during the first 60 s (`UPGRADE_LATEST_MS`). Play from uses `swapIn(..., automatic = false)`.
- A Spotify song that fails twice plays its YouTube Music copy (`spotifyRescued` in `recoverFrom`), else the queue moves on; no more silent 1–2 song skips for it.
- Play from Spotify after Play from YouTube puts the same Spotify song back (`restoreSpotifyOriginal`).
- Play from a source (Qobuz, Tidal, add-ons): `SourceResolver.streamFrom` ignores the quality ceiling, searches once (MemoSearch) and looks three times: exact copy, then same artist ±12 s, then the matcher alone (rows without a length, artist in another script). `PlayFrom.TRY_MS` 25 s.
- Home keeps its scroll on Back (the mood scroll-to-top ran every time Home came back). Album page: artist with no id (Spotify albums) is tappable and found by name (`openDetail` with a blank id). Profile button shows the Spotify photo when only Spotify is signed in (`ServiceProfilePhoto.kt`).
- Phone log fix (same day): Play from a source on a Spotify song always failed: the picked stream is stored by queue id, but `QualityUpgrade.forcedStream` looked only at the "v" parameter, and the resolver's source branch never checked it, so the audition reopened Spotify's file ("decoder was handed audio/mp4a-latm") and asked Spotify again and again. Now forcedStream falls back to `mediaIdIn(uri)` and the source branch serves it first. APK apk-test/meth-stability-2.apk.
- Not done: titles in their original language (Spotify answers in the request language; needs a phone test of Accept-Language before adding a toggle through the extension contract); "pause doesn't work / previous song keeps playing" and send-listens glitches need a phone log; app speed audit.

## 2026-12-04 (late) — Claude Opus 5.5
- Edit song: Preview button in Select audio/video (EditSongPreview.kt, own small player; main player pauses and resumes). Row shows on every song; outside the library it says "add to library first". Video and audio now second, lyrics box slim.
- Profile button: opens the account sheet even without a YouTube sign-in (AccountProfileSelector handles Spotify-only and nobody).
- Artist signatures: on by default, URL https://artistsignature.velixir.run (AppSettings).
- "Stream best quality when online" (Settings > Downloads, off by default): toMediaItem skips the download while online (streamsOverDownload in PlayerConnection.kt); PlaybackService.recoverFrom falls back to the download if the stream fails.
- Mix this playlist: song waves saved on the phone (UserTransitions.loadWave/storeWave, cache/mix_waves, 300 kept), so each song is downloaded and decoded once. Editor frame loop runs only while playing.
- Battery: watchDirectWindow ticks every 3 s when paused (was 0.5 s forever).
- Removed the "Song" accent colour: it crashed Settings when nothing was playing (Default WHITE has no colour, `!!`). Saved "song" reads as White.
- Commits 39768a74, 9950144a, 83c6c9c4, b61029fe. APK apk-test/meth-batch5.apk.
- Next: release build when the owner says the debug is fine; Spicy Lyrics; add-on issue.

## 2026-12-04 · Claude Opus 5.5 · Listener fixes + Edit song (APK METH-0.0.2-editsong)

- Commit 23dce243: backup file `METH-backup-<date>.json` (`Backup.kt`; the inner "bitchord" tag stays so old backups import); Library keeps grid/list (`AppSettings.libraryGrid` via `AppUi.host`); Remove from Home (`sharedUi/.../HomeHide.kt`: long-press a Home tile → BrowseActionsMenu row, Undo bar on Home, `AppSettings.homeHiddenItems`); Spotify likes show when YouTube is signed out and for direct Spotify songs (`MainViewModel.likeStatuses`, `likeStatusOf`); Settings → Sources → "Artist pages open on" (`SourceSettings.artistPages`, `openServiceArtistIfFrom`).
- Edit song (owner OK; Mochy idea, METH code): `data/edits/SongEdits.kt` (shared; file `files/song_edits.json`, loaded in `BitChordApplication`), applied in `SongRow`, `Song.toMediaItem`, `StreamResolver.resolve` (picked audio), `LyricsRepository.lyrics` (hidden source FILE), `showsMusicVideo` (No video). Sheet `app/.../ui/songedit/EditSongSheet.kt`, hosted beside `BitChordApp` in `MainActivity.setContent`; menu rows in `SongActionsMenu` (popup and More). Save on a downloaded song deletes and downloads again (new audio + tags). A Spotify song's pick also goes into `SpotifyMatchCache`.
- Not done: Spicy Lyrics (sign-ups closed; needs a publishable key), battery audit (needs the phone plugged in + batterystats), the Settings crash (waiting for the crash catcher's text), the add-on problem (owner checking). Year is saved but not shown anywhere yet. Lyrics loaded for the song playing show on its next load.

## 2026-12-04 · Claude Opus 5.5 · Crash catcher, Mix this playlist in Beta, no sign-in banner on Radio (APK METH-0.0.2-crashfix)

- A listener's video: tapping the account button (signed out of YouTube, Spotify extension on) closes the app. Signed out, that button opens Settings, so Settings crashes. Not reproduced: the same release APK opens Settings fine on the emulator without the extension; the public spotify-0.0.2.kxt passes `check_extension_release.py` against this build; translations and the local-folder label are fine. Cause still unknown.
- Crash catcher (owner said yes): `CrashCatcher.kt`. `install()` in `BitChordApplication.onCreate` saves the stack trace to `files/last_crash.txt`; `showIfAny()` in `MainActivity.onCreate` shows it once next start (Copy / Share / Close). Next: get the listener's copied text and fix the real cause.
- Mix this playlist is a beta: Settings → Beta features → "Mix this playlist (Beta)", off by default (`AppSettings.mixPlaylistEnabled`).
- Radio tab (`MixesScreen`): no sign-in banner when signed out (owner asked "Explore"; the banner was only on Radio). Signed out, Radio is empty.
- Release APK: `apk-test/METH-0.0.2-crashfix.apk` (prodRelease, debug-key signed). Extension not changed.

## 2026-12-03 · Claude Opus 5.5 · Saved in, Mix this playlist, editor waves + playing line, Search moves, Home sign-in card closes (APK meth-fixes-8)

- Home sign-in card: a ✕ closes it for good (`AppSettings.homeSignInHidden`, `ui/HomeSignIn.kt`); Customise Home → On Home → Sign-in card brings it back. `SignInBanner(onDismiss)`.
- Search can move: `NavTabs.KEYS` holds "search" (always shown). Orders saved before keep it last. The glass bar draws it as its own circle only while it is last (`BarTabs.searchLast`).
- Transition editor waves: the editor had only AutoMix's preview (next pair, around AutoMix's planned spot, after analysis). Now `UserTransitions.waveWanted` → `PlaybackService` decodes each song whole (`TrackAnalyzer.songWaveform`, a source song through its YouTube match) → `UserTransitions.waves`. Any pair, wherever the mix sits; the overview bars show the whole song.
- Playing line: `UpNext.position` (the stable `PlaybackPosition`) drives a red line on the deck and on the song's overview bar, read in draw only. Tap the deck to jump the playing song there. "Now 1:42 · song 1" under the deck.
- Saved in (a listener's request): `PlaylistPickerSheet` for one song ticks the playlists that hold it (`ui/components/SavedIn.kt`: YouTube rows by `playlistEntries`, Spotify pages, Spotify Liked by `liked`), lists them first, untick removes (`MainViewModel.removeFromPlaylists`). Rows show a small spinner while checked.
- Mix this playlist (Mochy's Mix It): row under a playlist's header → `ui/automix/MixPlaylist.kt`: songs in mix order with a transition chip between each two (tap: editor; ▶: plays that mix via `UserTransitions.hearSongAt`), drag to reorder, Play mix. Order kept per playlist (`MixOrders`); the listener's own YouTube playlist is reordered too. Spotify playlists keep their order on Spotify.
- Not done: lyric lines in the editor (owner: leave it); voice/bass levels (no stems). Extension not changed.

## 2026-12-03 · Claude Opus 5.5 · Player menu order, AutoMix page + Transition editor, meter slider, New page, Discord one card (APK meth-fixes-7)

- Mock first: `docs/design/meth-menu-automix-mock.html` (owner said OK, "sliders more creative", "do everything").
- Commits acd95852 (AutoMix page, Transition editor, six effects, player menu), ba851b71 (New page, meter slider), and the Discord / song story / shuffle commit after it.
- Player menu (`SongActionsMenu`, player branch): tiles Save, Download, Story, Share; then Liked, artist, album, radio; Player (sleep timer, speed & pitch, equalizer, AutoMix, lyrics timing, Sing, Show on player); Queue; More; Don't play last. One icon per row. The Download tile never deletes; Delete stays a row in More.
- AutoMix: `ui/automix/AutoMixPages.kt`. The menu's AutoMix row opens the coming mixes (queue from `UpNext`, published by `rememberPlayerState`); a mix opens the Transition editor (decks with the preview's waveforms for the next pair, draggable fade curves, length edge, overview bars, Fx per side, DJ presets, Hear it, Reset, Save). "Automix overview" is now "Watch the next mix" on that page.
- Engine (D43): `TransitionPlan` carries the listener's curves and effects (`userOutFrom…`, `outFx`, `inFx`); `CrossfadeController.mixRise/mixFall` follow the curves; `rideUserFx` drives `TransitionFx` (reverb, lo-fi, 3D orbit, tape stop, backspin, loop roll) in each sink's `TransitionFilterProcessor` (Float32 route only).
- Meter slider (`SettingsParts.MeterSlider`): every StepSlider/SliderRow and Discord's spin speed. The old dot slider's gesture restarted on each pick, so a drag stopped after one step.
- New page: plain icons in soft circles; the "Collaborative playlist" row is gone (the Collaborate switch in Playlist does it).
- Discord (D44): when Send listens makes Spotify hear the song and the account shows Spotify on its profile, METH clears its own card.
- Song story: any Spotify row without a YouTube id (direct, `sp:`, `sp-miss:`) is asked about with its YouTube copy.
- Shuffle/repeat switch key renamed (`meth_show_shuffle_repeat_v2`), so it is on again for everyone.
- Not tested on the phone (not connected). Not done: lyric lines in the editor; Mochy's voice/bass/instrument levels (METH has no stems); waveforms only for the next mix. Extension not changed.

## 2026-12-03 · Claude Opus 5.5 · Icons, grey Spotify songs, player menu, local match, shuffle/repeat, Edit AutoMix (APK meth-fixes-6)

- Commits 43c4eb36 (skull app icons; blue is Default; Glass/Neon aliases kept hidden and moved by `AppIcon.migrate`, so nobody loses the launcher icon), a709e3c2 (profile alone has no glass circle), eab4dd08 (grey Spotify songs), the Show on player page, 64304dec (song story for Spotify songs), 867fb665 (Match on Spotify for local files), f7cd0da2 (shuffle and repeat beside the skip buttons), Edit AutoMix.
- Grey songs: two causes. (1) Rows were made Spotify songs only when the extension was *connected* at that moment; a reconnect sent lists down YouTube matching (`ExtensionPlayback.installed`, D42). (2) Extension: Spotify answered relinked songs under the other id and `Resolver.lookup` dropped them (now taken; log says when Spotify has no copy).
- Spotify playlist import into YouTube Music still matches: a YouTube Music playlist can only hold YouTube songs. Spotify playlists in Library are not matched.
- Local files: `LocalSpotifyMatch` (pick per file) feeds Send listens (serviceId), Canvas and lyrics. Extension's automatic match keeps all scripts and tries the title alone at the same length.
- Edit AutoMix: `UserTransitions` (per pair) replaces AutoMix's plan in `CrossfadeController.considerSmartTransition` and skips the loop mix. Page: player menu → Edit transition. Not done from Mochy's Mix It: waveforms, beat snap, voice/bass sliders.
- Not done: Spicy Lyrics (no public API; owner to ask them for a key). No mock was made for shuffle/repeat (owner approved building it); it can be turned off.
- Extension changed (relink, local match), still 0.0.2: give the new kxt.

## 2026-12-03 · Claude Opus 5.5 · YouTube Music playlists stay on YouTube (APK meth-fixes-5)

- Owner: Spotify works, but a YouTube Music playlist started well then switched song by song to Spotify ("upgrading").
- Cause: the phone had Play from Spotify picked (`kilex_sources_play_from=EXTENSION`); `keepPlayingFromExtension` and `lookAheadOnExtension` moved every next YouTube song to Spotify. On Free this used to fail, so nobody saw it; after D40 it worked.
- Confirmed in the phone's logs: "next song found on Spotify ahead" then "playing from Spotify as picked".
- Fix (D41): Play from changes only the song playing now and is never saved; the old saved pick is cleared at start-up; the look-ahead swap was removed. Extension not changed.
- Next (owner asked, research only, no build yet): a better place for repeat and shuffle; today they sit under the queue and people can't find them.

## 2026-12-03 · Claude Opus 5.5 · Free Spotify plays directly (Melo way); likes; star (APK meth-fixes-4)

- Owner's phone (Free account): Spotify songs fell back to YouTube ("Spotify didn't start the song"), likes failed, Don't play this song not found, wanted a star not a heart.
- Studied Melo (github.com/aarush-io/melo, protocol/07 and 08): Free plays directly at 128 kbit/s, no Connect start, no ads. Revera not found; ask the owner for its link.
- Done (D40): Free loads Spotify files ahead like Premium (`ExtensionPlayback.loadsAhead`, extension `SpotifyMirror.premiumStart/file`; `freeAudio` stays the fallback). Tested on the owner's phone over adb: Free songs decode Widevine AAC 128, first audio in under 0.5 s.
- Likes: a Spotify song played from Spotify (no YouTube id) likes on Spotify whatever "Liked songs go to" says (`setLike`, `noYouTube`); before, YouTube got a `src:` id and refused it.
- Mini-player like is a star. Don't play this song is in the hold menu too. Send listens: the Sources copy follows the Extensions switch.
- Watch: the mirror showed "at 0s (paused)" while METH played; check that listens reach Spotify's history (Send listens is Wi-Fi only by default).

## 2026-12-03 · Claude Opus 5.5 · Owner's fix list: settings, nav bar, BitChord 1.10.1, Discord fixes (branch kilex/fixes-navbar-heart)

- Commits 1170370e (Spotify songs play from: Spotify or YouTube, `SourceSettings.spotifySongsDirect`), 06ab10d9 (Settings → Nav bar: hide Explore/Radio, reorder tabs, `NavTabs.kt`; heart before play in the mini player, `rememberMiniLike`), 60d1fced (BitChord 1.10.1 fixes, package names fixed; skipped 98a19ae7, 5e29ae49, 3e28c490 and the Musixmatch removal), 1a835bd3 (Send listens wording), c021bce4 + the next commit (the Discord list).
- Discord list done: keep screen on in Now Playing; hide quality label / story arrow / "This phone" line (Best Part, volume, comments already had switches); AutoMix Only on Wi-Fi (`AppSettings.automixNow()`); short add-on names (`shortSourceName`); Don't play this song (greyed + skipped, `AppSettings.blockedSongs`, D39); pages opened from the player close it (`PageStackWatch`), radio not stacked; Spotify Go to album opens Spotify's album (`openServiceAlbumOf`, YouTube album kept only when names agree); Spotify artist page has the whole discography with years (extension `SpotifyPeople.discography`, `SpotifyRows.releaseCard`); refresh spinner always stops (20 s limit); downloads of every type get lyrics and cover, MP3/OGG lyrics in `LyricsSidecar`; Downloads select bar has Add to queue; Sent to Spotify list under Extensions (`SentListens`) and a Spotify line in Stats for nerds (`NerdStats.listenLine`).
- Not done: the pausing bug (need a Copy log from the phone); no APK yet (owner asked for it after the last fixes). MP3/OGG lyric sidecars are keyed by the file address, so a download moved to Music/METH loses them.
- Extension changed (discography), still 0.0.2.

## 2026-12-03 · Claude Opus 5.5 · Spotify songs play from Spotify, no matching; Free too (APK meth-spotify-direct)

- Commit 529122de. Built with tests; APK `apk-test/meth-spotify-direct.apk`, extension `apk-test/spotify-direct.kxt` (extension changed, still 0.0.2). Not tested on a phone.
- Owner: Spotify songs slow, always falling back; wants Spotify songs from Spotify, YouTube from YouTube, no matching except when Play from -> YouTube is picked; Spotify for Free accounts too (ads are fine).
- Checked the music-app folder: it is Orpheon (Myspoti's new name). Its default player is the same native engine METH has; the hidden Web Player page is only its backup. Kept the native engine.
- Causes found: (1) every Spotify row was searched on YouTube first; (2) with Lossless on, other lossless sources were searched before Spotify; (3) `loadsAhead` wanted extension 1.20+, so the renumbered 0.0.2 never loaded Premium songs ahead; (4) Free: a song with an ad was refused and Spotify kept the ad, so later songs fell back to YouTube.
- Done (D38): `ExtensionPlayback.direct/isDirect/youtubeCopy`; Spotify rows, Home cards, taps and Spotify radio play Spotify's audio; YouTube copy found only for Play from -> YouTube (`playSpotifySongFromYouTube`), downloads, YouTube playlists and YouTube radio seeds. Play from lists Spotify for Free. Next Spotify song's file looked up ahead (`prepareNextSpotifySong`). Free: ad played aloud in full (`NativeEngine.playAds/loadAd`, `SilentPlayer.runAd`), then the song; Spotify still holding a heard ad -> device starts afresh. Free wait limits 100 s (`HEARD_WAIT_MS`).
- Watch: ad reporting is built from ADS.md, not a capture; check Copy log "ad:" lines on a Free account. While an ad plays, the player shows the song loading (no ad screen yet).

---

## 2026-11-30 · Claude Opus 5.5 · Customise Home put back whole (APK meth-fixes-2)

- Owner (angry): the tabbed Customise Home sheet hid the mood switches and other controls, and the Settings page was gone. Fixed:
  - `CustomiseHomeScreen` is back to the full screen it always was (Show on Home, every On Home switch, rows).
  - Settings → Customise Home opens that **page** again (`AppRoute.CustomiseHome`, `CustomiseHomePage`).
  - Home's Customise button opens the **same full screen** as a sheet, with ✕ (undo) / title / ✓ on top. No tabs.
- The red ring around the picture in the account sheet is removed.
- Rule for later: never remove a settings page or a control to make a sheet; a sheet only adds a quicker way in.

---

## 2026-11-30 · Claude Opus 5.5 · Fixes from the phone test (APK meth-fixes)

- Mock `docs/design/meth-fixes-mock.html` (dark + light). Owner's verdict: account sheet, Customise Home and Home fine; Song story: **put it back the way it was**; Speed & pitch chips: keep as they are.
- Song story reverted to before 6ba47b27 (no tiles, orbit, bubbles, share card). The rebuild stays in git history if wanted again.
- Account sheet (`AccountProfileSelector.kt`) is now a bottom sheet: big picture with the red ring, name, "YouTube Music and Spotify signed in", then Your profile (Spotify), Settings, History, Customise Home; Switch account opens the profiles in place with Add / Manage accounts.
- (Replaced the same day, see above) Customise Home sheet: ✕ / Rows · Moods · Look / ✓. Rows: handle, picture, name with service logo, switch, in one group. Moods: mood chips, mood pictures, Find your mood, and the chips' order (DragList, now public). Look: Home comes from, Recents / Top Picks / videos. ✕ puts back everything as it was when the sheet opened; ✓ or swipe keeps.
- Library New sheet (`MethNewButton.kt`): groups Create / With friends / Import with coloured icons; one height (80% of the screen) and no size animation between YouTube Music and Spotify.
- Home: Play all pill on the list rows (Quick picks, Recents, Listen again) in `HomeScreen.kt` (`onPlayAll`).
- New playlist: Who can see it is an inline Private / Unlisted / Public switch that never takes the focus, so the keyboard stays.
- Don't play note: "METH won't play this artist anywhere: not in your playlists, radio, Autoplay or the DJ."
- Light theme: sheets are light grey with white groups (`MethSheetLight`), so groups show. Player sheets stay dark in both themes on purpose.
- Not tested on a phone. Light theme: the owner said many screens are broken but sent no screenshots of them; ask which.

---

## 2026-11-30 · Claude Opus 5.5 · Menus part 2 finished (APK meth-menus-2)

- Commits cbbf5291 … (this entry). Built with tests; APK `apk-test/meth-menus-2.apk`. Extension unchanged. Not tested on a phone.
- Pop-ups: Song info, language, translation, update, lyrics sources, account alerts, Cast and the sound-path card now use the menus' sheet colour, 34 dp corners and grab bar, **no blur** (`SheetFrame.kt`, `AudioPopupCard.kt`). Every Material `AlertDialog` (Settings, Extensions, Listen Together, Library, Edit order) is `MethAlertDialog`; drop-downs (Library sort, DJ) are `MethDropdownMenu` (both new in sharedUi `ui/components`).
- Library sort / device-folder menus (`FrostedMenuPanel` in MainActivity): hold pop-up look, no blur. Account sheet (`AccountProfileSelector`): sheet colour, hairline, card groups, no blur. Share buttons on the lyrics card use the card colour. Song story's small note sheet floats.
- Reorder (`DragList` in `RadioCustomise.kt`, used by Edit order, Customise Radio, Explore): hold anywhere on a row to drag, bigger handle, Edit order's list scrolls by itself near the edges.
- Customise Home is a sheet over Home (`CustomiseHomeSheetHost` in `CustomiseHomeScreen.kt`); the page route `AppRoute.CustomiseHome` is gone. Same settings and content; the Rows / Moods / Look tabs from the mock are **not** built (the page never had Moods or Look).
- Fixed: a duplicate `meth_playlist_name` string had broken the full build since part 1.
- Mock for the owner: `docs/design/meth-song-story-mock.html` (Song story as cards under the player, with every part of today's story kept). Owner said: keep Show all as a page.
- Also this day (no code): the blocks-app research and `docs/blocks-app/ARCHITECTURE.md` (parked; owner chose to keep building METH).
- **Song story rebuilt** (owner approved the mock; APK `apk-test/meth-song-story.apk`): solid cards in the menus' colour, the song appears small in the top bar once you scroll, numbers as tiles with Billions Club as a gold band, Start radio / Album / Artist as three tiles, Credits as people orbiting the cover (tap a face; colours by kind of work; full list under Show all), "Fans also like" as drifting bubbles, a Share card at the end, cards rise in. Everything from the old story kept. Not built from the mock: music video, your plays, other versions (no data for them yet).
- Left: Customise Home tabs (Moods, Look); phone test of everything.

---

## 2026-11-30 · Claude Opus 5.5 · Menus part 1 fixes + part 2 started (stopped at usage limit)

- Done (compiles, NOT built as APK yet): hold pop-up redrawn in the sheet look (tiles + groups, no blur; old IosMenu parts deleted); picker: New playlist on top, plain name box, Add button pinned; Rename stays above the keyboard (KeyboardLiftsSheet in MethSheet.kt); Delete/Block ask in MethConfirm pop-up; player sheets (PlayerDrawer, lyrics timing) floating look; colours moved to sharedUi `MethSheetColors.kt`; every ModalBottomSheet (Sing, Speed, Play from, Customise Radio/Explore, Edit order, comments, New, DJ setup, Monochrome, Quick edit, share, Listen Together) now `MethModalSheet`.
- Left: inner rows of those sheets, sort/folder menus (FrostedMenuPanel), dialogs (Song info, Cast, language, update), account sheet, Customise Home as a sheet, Share restyle, Reorder handles; mocks for Song story and Show all; full build + APK + docs (ROADMAP/FEATURES/USER_REQUESTS with the owner's 2026-11-30 messages).

---

## 2026-11-30 · Claude Opus 5.5 · New menus, part 1 (song, playlist, artist, Save to playlist)

- Commit 9c4c8d99 (+ docs). One set of sheet parts, `ui/components/MethSheet.kt`, from the approved mock: floating sheet (8 dp in, 34 dp corners, grab bar, pull down to close), item header, round X/‹/✓ buttons, three tiles, rounded groups of 54 dp rows with lines, red rows, grey note, white/black pill, `MethSheetDialog` for menus opened inside a page.
- **Hold = short popup** (HeldContextMenu frame kept): song: Play next / Like / Share tiles, Add to a playlist, Add to queue, Start radio, Go to album, Go to artist, Song story, More…; playlist/album: Play / Shuffle / Share, queue rows, Download, Add to a playlist, More…. **⋮, the page ⋯, the player ⋯ and More… = full sheet.** Every action and rule of the old menus kept; see PLAN_MENUS_AND_ONBOARDING.md "Context menus in detail".
- Player ⋯: tiles Speed & pitch, Sleep timer (opens inside the sheet: End of song, 15/30/45 min, 1 hour, Custom, fade, turn off), Equalizer (opens the equaliser page); then Sing, Save queue, Automix, Lyrics timing.
- Song story from a menu: only for the song playing (`ui/player/SongStoryRequest.kt` asks the player to open it).
- Artist page ⋯ (`ArtistMoreButton`): the artist sheet (radio/share/copy link tiles for Spotify artists, Don't play in red with its note; profiles: Block asks by a second tap, no dialog).
- Save to playlist / New playlist (`PlaylistPickerSheet.kt`): the mock's look; search, ticking several, Spotify playlists with their logo, Collaborate, Who can see it (a step inside the sheet), Rename and Edit details restyled.
- Removed: `IosMenuPopover` and the page/player snapshots it blurred (menus open lighter), the rename-in-a-second-sheet path, the unused `AccountChannelDialog.kt`, `SheetTrackHeader` and `SheetHeading`.
- **Sign-in rule:** Like, Dislike and Add to playlist show when YouTube Music *or* Spotify (extension with EDIT) is signed in; the player's star too. With YouTube Music signed out, Spotify takes likes whatever "Liked songs go to" says; a song Spotify can't find says so instead of silently dropping the heart. Not built: saving such a like on the phone (the phone's Liked list only holds files).
- Still blocked for Spotify-only users (report for the owner, not changed): Home's sign-in banner can't be closed; on pages Save album/Subscribe/release library need YouTube Music; album "Add to playlist" needs YouTube Music; the account button opens Settings.
- Not done from the plan: album Start radio (no album radio to call yet). Library sort/folder menus and the other ~40 sheets are part 2.
- Lost work note: the session crashed mid-write and zero-filled MainActivity.kt and SongActionsMenu.kt; both were rebuilt from git plus the edit scripts and compile.

---

## 2026-11-30 · Claude Opus 5.5 · Welcome lighter; sign-in saves by itself

- Owner tested the welcome: slow start, laggy logo, blurry clips, "Use this profile" a pain. Commit 4f5e6f0b:
  - `MainActivity`: the main Row is not drawn while the welcome fully covers it (like `coveredByPlayer`).
  - Blur pages fade to `res/raw/meth_welcome_bg_soft.mp4` (180x320, blurred and saturated by ffmpeg, 150 KB), kept in step with the sharp loop; no RenderEffect. Same look on every Android version.
  - Logo: dash path effect instead of cutting paths each frame; glow blurred once into a bitmap (`drawWithCache`). Videos start at 1.2 s. The first page's moving bar redraws without recomposing.
  - `YtMusicLoginScreen`: `autoCapture` (default on for SIGN_IN): 1.5 s after a signed-in music.youtube.com page loads, reads ytcfg (needs signing cookie, LOGGED_IN and an identity) and hands the session over, up to 6 tries. Button kept. SWITCH_CHANNEL never auto-captures (BitChord's reason: several channels).
- Kept as is on the owner's word: background clip quality (0.8 MB), local music permission (asked when Local music opens).
- Waiting: owner's full-size recordings for the phone frames; phone test. Not seen running here.

---

## 2026-11-30 · Claude Opus 5.5 · New welcome screens (onboarding)

- Built the onboarding mock (commit 60c9af1f): `ui/onboarding/OnboardingScreen.kt` (8 pages), `WelcomeArt.kt` (logo draws from `ic_logo`'s paths, fills, beats with glow and rings; confetti; grain; taps), `WelcomeVideo.kt` (silent looping clips, own small player). The old two-page welcome and its `onboarding_*` strings (all languages) are gone; new strings in `kilex_strings.xml`.
- Clips in `res/raw/`: the six Mixkit clips cut, cropped and cross-faded into one 0.8 MB loop; the owner's Home, lyrics and story recordings squeezed (1.4 MB together). Mixkit credited in `THIRD_PARTY_NOTICES.md`. D36.
- Name page: empty box, live greeting, saved as the one name setting (Listen Together's). "I have a backup" uses `Backup.importFrom`. Extension page: file picker → `ExtensionHost.add`, then the Spotify sign-in already in MainActivity. All set lists only what got connected.
- Build and tests pass. APK `apk-test/meth-welcome.apk`. Extension unchanged. **Not seen running**: no phone here, emulator not used (owner's rule). To see it on a phone that already has METH: clear the app's data, or install on a fresh phone.
- Next: the compact menus (PLAN_MENUS_AND_ONBOARDING.md), after the owner's test.

---

## 2026-11-30 · Claude Opus 5.5 · Hand-over to the next AI

- Owner's standing rules (from Claude's memory) copied into `OWNER.md` → "Standing rules learned in sessions", so every AI has them. `PROMPT_FOR_NEW_AI.md` rewritten for M.E.T.H 0.0.2.
- Waiting on the owner: crash catcher yes/no; Quick tiles keep or delete; speed and battery audit; what the "live tool" is; onboarding as live screens or videos; "Show all" as a sheet or page; new player / nav bar from the mock or not (D35 says keep); YouTube Music Premium audio problem details; Chinese song matching fix (ask the reporter for version, Premium/Free, Copy log); a Sources tab in Search (idea); "Add Spotify" one-tap button (idea).
- Release 0.0.2 not yet tested on a phone by the owner.

## 2026-11-29 · Claude Opus 5.5 · METH 0.0.2 pre-release

- Version 0.0.2 (code 43) in `build.gradle.kts`. Built `:app:assembleProdRelease` (tests passed, `check_extension_release.py prod` OK), arm64 APK zipaligned and signed with this PC's debug key like 0.0.1, so it installs over it.
- Published https://github.com/Baraka-kileo/meth-releases/releases/tag/v0.0.2 (marked pre-release, like every METH release so far) with METH-0.0.2.apk and spotify.kxt (extension 1.21). Notes: `docs/release/METH-0.0.2-changelog.md`.
- Then (same day): the extension carries the app's number (Spotify extension 0.0.2); `AppUpdateChecker.isNewerExtension` lets 0.0.x replace the old 1.x (`ExtensionVersionTest`); `ExtensionUpdater` fetches the matching extension 5 s after the app itself was updated (no day wait). APK rebuilt and replaced on the release; the file is now `spotify-0.0.2.kxt` (old spotify.kxt removed). Release rule in AGENTS.md.
- Then: Home mood chips start at the first chip when the chip set changes (`HomeMoodChips`, a list keeps its first visible item in view); Library reloads once the extension's library is ready (`MainViewModel` init watcher) and goes back to the top when the switch/chips appear while near the top (`LibraryScreen`). APK replaced on the release again.
- Not tested on a phone after the release build.

## 2026-11-29 · Claude Opus 5.5 · More notes from the owner (no code)

- Added to `PLAN_MENUS_AND_ONBOARDING.md` ("Added by the owner"): mood chips order with YouTube Music first / Spotify first / Custom; Recommendations switch in the queue or player, faster; song story as the mock's cards; tablet layout.
- Added to ROADMAP Next: Library-opens-on-Playlists bug (switch missing, page scrolled); downloads revamp (albums in their own folder, "Mort's" engine for all downloads).
- Open questions for the owner: which app is "Mort"? What should be removed ("get rid of this... instead just this one")? No screenshot came with it.

## 2026-11-29 · Claude Opus 5.5 · Decision: keep the UI, build the new menus

- Owner reviewed the mocks: keep the current UI (liquid glass stays). Build only the compact menus and small pages (Speed & pitch etc.), replacing the old ones, plus the onboarding mock. Settings: refine what the app has. Share: keep, restyle. Save to playlist needs a search box.
- Wrote `docs/context/PLAN_MENUS_AND_ONBOARDING.md` (menu-by-menu table: mock → current file → notes; order of work; checks). D35 added.
- Mocks now in the repo: `docs/design/meth-app-mock.html`, `meth-home-mock.html`, `meth-onboarding-mock.html`; the owner's approved screenshots in `docs/design/approved-menus/`.
- No app code changed. Next AI: follow the plan; show the owner the plan in chat first. Ask: "Show all" as a sheet or keep the page? Onboarding: live screens or videos?

## 2026-11-29 · Claude Opus 5.5 · Whole-app redesign mock (design only, no app code)

- The owner picked looks from 15 apps per page (Apple Music player, lyrics with Sing, queue inside the player, Spotify song story, Suno/Apple/Spotify song menus, Apple+Spotify Library, Spotify playlist page, own artist page, YouTube Music+Shazam Search, SoundCloud/Apple/YouTube Explore and Radio, MD Vinyl+Shazam Settings, Spotify EQ, share and Jam, Suno+YouTube Music new playlist). Pick board: `apk-test/meth-app-references.html` (local).
- Built `apk-test/meth-app-mock.html` (local, not committed): every page and menu of today's app in the new look, clickable. "Open a page…" under the phone jumps anywhere; the extension switch shows the app without Spotify. Every page tested in headless Chrome, no script errors.
- Source of the mock is in the session scratchpad (app1–3.js, app.css, build_app.py); not kept in the repo.
- Next: owner reviews the mock. Once approved, plan the build page by page in chat, then the fix list: no Spotify UI without the extension, Spotify Premium source toggle, extension version name = app's, Last.fm offline scrobbles check, METH logo in Discord, app icon options, M.E.T.H naming, remove Find Your Mood cards.

## 2026-11-29 · Claude Opus 5.5 · Crash fixes (by reading the code)

- No phone or crash log was available; the owner asked not to use the emulator. Fixes are from reading.
- Duplicate list keys (a Compose crash when a list holds the same song/card twice, or two id-less items with one name): Library Show all and Downloads → Songs, Mixes, artist-page shelves, playlist suggestions, Search library cards, typeahead and recent terms, Explore rows and shelves, Spotify library, queue vibe chips, genre chips, Mix builder, Reorder playlist (`reorderKey`). Repeats show once, or carry their place in the key.
- Holding an item (`LongPressOrigin`): the lifted picture is skipped when it would be huge, and a failure to take it (Android 8 hardware images, low memory) no longer closes the app; the menu opens without it.
- `PlaybackService` media resolve: no `!!` on the song cache.
- Crash catcher (saved report + Copy report) was written and then removed: owner has not said yes. Ask.
- Step 2 (speed and battery audit) waits for the owner. APK `apk-test/meth-crash-fixes.apk`.

## 2026-11-29 · Claude Opus 5.5 · Where downloads go, Spotify liked songs, Library wording

- "Save downloads to" (Downloads and storage): Inside METH or Music folder as two tiles; same setting as the old "Also save to the Music folder" switch (`exportDownloads`). Under it a card offers to move older songs to the picked place, with Move and Not now (`ui/screens/DownloadPlaceSettings.kt`, `download/DownloadMover.kt`). Moving is only on tap, one song at a time: copy, re-point the record (`Downloads.moved`), delete the old file. HLS packages and WebM (into Music) stay put. Not now is kept per place (`meth_download_move_dismissed`).
- Download liked songs: Both / YouTube Music / Spotify (`downloadLikedFrom`, shown while on and Spotify is added). Spotify likes are read from the extension's "liked" card, matched with `SpotifyImporter.matchTrack` (saved matches), and kept as the record `spotify:liked` (`PlaylistSync.checkSpotifyLiked`).
- Customise Library: Opens-on tiles fill the second row (`TilePicker(fillLastRow)`), clearer words for "Choose what Library shows".
- Quick tiles can be turned off: Look → Settings page → Quick tiles (`quickPanelShown`). Owner may want them gone; to discuss.
- Not checked on a phone. APK `apk-test/meth-downloads-place.apk`. Extension unchanged.

## 2026-11-28 · Claude Opus 5.5 · Look page, Quick tiles, new Settings search

- Look: "Look and language" is now "Look"; the Speed and battery page is gone and its cards (Effects, Smoothness) sit on Look. Language has its own row on the main page (App group); on the Look page it only answers a search. Commit 69dd4853.
- Quick tiles (`ui/screens/SettingsQuick.kt`): four small tiles under the search; tap flips, hold opens the page and flashes the row. Edit sheet picks up to four of eight (Lossless on mobile data, Automix, Lyrics, Wi-Fi only downloads, Discord, Skip silence, Canvas, Best start). Each tile calls the setting's own setter. Saved as `meth_quick_tiles`; default in `AppSettings.DEFAULT_QUICK_TILES`.
- Search (`ui/screens/SettingsSearchTop.kt`): round pill with a changing "Try …" hint, accent outline while typing, recent (`meth_settings_recent`, five) and popular chips while tapped and empty, typed words lit in results (`SettingsRow.titleHighlight`). Not done: the title folding into a slim bar on scroll (the top bar lives in MainActivity).
- Not checked on a phone. APK `apk-test/meth-quick-settings.apk`. Extension unchanged.

## 2026-11-28 · Claude Opus 5.5 · Settings round 3 (fixes, Customise Library)

- Library search (later the same day): magnifier beside History on the Library tab (`LibrarySearchButton.kt` in app, `LibrarySearch.kt` in sharedUi). Searches every kind, library songs, downloads and folders from both services by name or creator; not songs inside playlists. APK `apk-test/meth-library-search.apk`.
- Plan and status: `docs/context/PLAN_ROUND_3.md`. Owner wants the plan shown in chat and approved before coding.
- Fixed: rows overlapping their tiles (round 2's search-flash wrapper was a Box; now a Column), even main-page squares, White default accent (first in the picker), switch knob uses `onAccent` (black on a white track), Lossless card redesigned (switch row, three rows with a Lossless | High slider, Manage servers row), Paste on every link/key box and always shown, lyrics meaning is a small quote mark at the line's end (`PlayerLyrics.kt`).
- Quality: with Direct Source Stream, an add-on "miss" remembered from the look-ahead skipped the upgrade for 30 min; now the song starts on YouTube and still gets the second look (`PlaybackService.resolveDirect`). DRM is only for the Spotify extension's locked audio.
- Customise Library: Settings → Your music → Library (`SettingsCategory.LIBRARY`, `CustomiseLibraryScreen.kt`): opens-on chip, opens-with service, show/hide Artists, Downloads row, Local music row, Song cache (same setting as Storage). Settings: `libraryStartKind`, `libraryStartSource`, `libraryHidden` via `AppUiHost`.
- Not done (owner's call): long-press crash in playlists (later), pinned settings panel (designed, not built), song menu redesign and hiding menu items (not now), player text overlap (needs screenshot), Mochi Discord preview (needs screenshot).

## 2026-11-28 · Claude Opus 5.5 · Settings round 2 (accent, sheets, jump search)

- Accent colour (Look page): Blue default, plus Green, Purple, Red, Amber, Pink, White and "Song" (the playing cover's colour). Only Settings pages use it (`ui/theme/MethAccent.kt`, `MethAccentTheme` around Settings routes in MainActivity, `AppRoute.isSettingsPage()`). Saved as `meth_accent_color`.
- Pop-ups are bottom sheets now: grab bar, rounded list tiles with the pick lit, main button filled in the accent (`ui/components/SheetFrame.kt`; `AlertScaffold`, language, translation, lyrics sources, channel, update dialogs).
- Search like Samsung: on the main page each result says which page it is on; a tap opens that page, scrolls the setting to the middle and flashes it three times with a tick (`ui/screens/SettingsJump.kt`). Customise Home options are results too.
- Who does what: Idea A, a sliding logo switch under every row (`KilexSourcesSettings.kt`). Main page: "Account and integrations" label on top, and two shortcut cards (Who does what, Sources) under Extensions.
- Fixes: cards no longer overlap (HeroCard gap); Discord, Last.fm, ListenBrainz icons in brand colours; Canvas and signature rows aligned like other rows; Sources lists Monochrome once, its switch is in the Lossless card and its choices show only while on.
- Equalizer Dynamic/Manual is a wide sliding icon switch (`ui/components/SlidingIconSwitch.kt`). Player style tiles are tiny Now Playing screens.
- Tap delay: no delay in the code (180 ms fade). Debug APKs run Compose slower than release; a Settings page also starts ~100 setting watchers. Fixed one small repeat (watch asset looked up on every page open).
- Pipeline redesign: owner said to ignore it. Mochi-style Discord preview: waiting for the owner's screenshot.
- Checklist compare: every setter still used. Not checked on a phone. APK `apk-test/meth-settings-round2.apk`. Extension unchanged.

## 2026-11-28 · Claude Opus 5.5 · Settings new look (every page)

- Shared look (0489572d): soft 24dp cards with the title inside in the accent, dashed dividers, every row icon in a round well, square "key" toggles, sliders with a square knob, tiles instead of segmented text (`SegmentedControl` in Settings draws `TilePicker`), step sliders with growing dots. Parts: `ui/screens/SettingsParts.kt`.
- Each page opens with a line and a live drawing (`ui/screens/SettingsHeroes.kt`): sound bars, overlapping covers for crossfade/automix, a mini player that lights what is on, sample lyrics (translated line when a language is set), both logos, a real storage bar (downloads, song cache, pictures, free), stacked covers for local music.
- Main page: big account card, Extensions card right under it (lit), Listening as 2x2 tiles with current values, storage row with its mini bar.
- f6412884: Wi-Fi, mobile data and download quality are step sliders on the page; swipe, player style, theme, font and speed presets are picture tiles. YouTube and Spotify page: each row has a logo pill (real logos, full names, no short forms) that opens a sheet with big option cards.
- 6474f267: Customise Home uses logo tiles and row icons; METH DJ and its place (Top / After row 1 / Bottom, drawn on a tiny Home) moved to Beta features.
- 3f1d09c2: Discord keeps every setting; looks, Shows as, status (Discord's dots), big and small pictures, smoothness and button targets (logos) are tiles; name ideas and "+ Song…" chips wrap.
- f9972cd8 Extensions: a big card per extension and a dashed "Add an extension" card. 9a1c5120 Accounts: YouTube Music card named; Spotify card with logo, connected dot and labels for what the sign-in gives. Backup: how-often tiles drawn as calendar pages; Watch install: "Step N of 4" bar. Listen together: big Start and Join tiles (the 6 code boxes were already there).
- Checklist compare: every setter from before is still used (only the known false positive `SourceRegistry.setModuleEnabled`).
- Not checked on a phone yet. APK: `apk-test/meth-settings-new-look.apk`. Extension unchanged.

## 2026-11-28 · Claude Opus 5.5 · Settings redesign (main page, 12 pages, inner pages)

- Main Settings page: your accounts card, then four groups (Listening, Your music, Sharing and your data, App) of rows that open 12 pages; each row says what is set now (`ui/screens/SettingsHome.kt`). Every row of the old page moved to a page, none removed (checked against the list of setters taken before: commit e47b5224).
- Pages: Sound, Playback and queue, Player screen, Lyrics, Music services, Downloads and storage, Music on this phone, Connected apps (Discord, Last.fm and ListenBrainz, Wear OS), Replay and backup, Look and language, Speed and battery, Beta. USB DAC rows fold under one row unless a DAC is plugged in or bit-perfect is on.
- Switches said the positive way (Volume bar, Clock and battery, Moving player background, Frosted glass, Artwork colours, Lyrics line, Song meanings): same saved values, new string keys (DECISIONS).
- Downloads to the phone's Music folder now go to Music/METH (`DownloadStore.FOLDER`). It was already "Meth" in code; the owner's "BitChord" folder is from an older version. Old files stay where they are.
- Link boxes: Paste button (`ui/components/LinkPaste.kt`, `PillTextField(trailing)`) on addon, WebDAV, SMB, party server, signature link, Spotify import, Monochrome servers and Discord button links. "example.com" now works where a web link is expected (Discord buttons used to vanish without https://; signature link; Monochrome).
- Discord: card preview pinned at the top once connected; Ready looks (METH / Simple / With album / Custom) fill only the name and four lines; "+ Song, + Artist…" chips replace the {code} list; Status and Activity are chips on the page.
- Spotify Canvas page rebuilt in the settings look: "Use Spotify Canvas" (positive, same saved value), "Using your Spotify sign-in" or one "Sign in to Spotify" button, cookie paste folded under "Other way". The Canvas row shows without the extension too (Canvas is the app's own feature).
- Accounts: Spotify footer fixed (one sign-in for library, extension, Canvas and listens).
- Speed and battery: one-tap Save battery / Balanced / Best looks (sets the existing switches; Custom otherwise). Automix shows a Beta badge instead of "[BETA]" in its English name. Clear song cache / image cache say how much they free.
- Rest of the plan (same day, owner: "finish everything"): swiping a song is a Play next / Add to end choice; the lyrics sources row lists them in the tried order (the drag-to-order pop-up stays: it also holds the API key and syllable sync); equalizer preset chips under the Preset row; Sources has one "Add a source" row (addon link, home server, file share); Drive's devices and restore fold under one row; watch install goes one step at a time; Listen Together's own-server box folds under "More" until one is set.
- Not checked on a phone yet.

## 2026-11-28 · Claude Opus 5.5 · Matching change reverted; settings respected

- The CrossMatch matching (commit abb7be6e) was reverted (49cd0075) at the owner's request: it used a fixed 45 s length allowance and a loose step, ignoring Sources → length tolerance. Matching is exactly as before. Rule (DECISIONS): never code around an existing setting.
- ListenMirror: songs played from Spotify on Premium (`loadsAhead`) now follow "Send listens" and "Only on Wi-Fi"; before, they were always sent. Free still always follows (the device must play it to hand over the audio). Not compiled yet (owner: no build for now).
- Bug (owner: Spotify → YouTube → Spotify showed "AAC 140", an "Upgrade" label, and Spotify could not be picked again): a Spotify stream opened outside the normal match path carried no source, so the swap was labelled "Upgrade" and Play from thought YouTube was playing; then a remembered mark made the next Spotify tap return early ("already Spotify"). Fixed: `ExtensionSource.stream` always sets `sourceConfigId`; `playFromSource` checks what the player really has (`playsFromSource`). Not compiled yet.
- Open questions for the owner: Spotify's audio ignores METH's Audio quality settings (always Spotify's best); playlist suggestions show the other service when the chosen one is slow or empty.

## 2026-11-28 · Claude Opus 5.5 · Fixes after the owner's phone test (extension 1.21)

- Owner: Spotify never showed in Play from although the account is Premium. Causes fixed: the extension asked only the Web API `/v1/me`, which often refuses this sign-in's token; it now falls back to the web player's `spclient.wg.spotify.com/melody/v1/product_state` and logs `account type: …` (KilexSpotify). The app treated "extension not loaded yet" as Free and, with a 5-minute wait, never asked again; now unknown stays unknown and is asked again (`ExtensionPlayback.refreshPremium`, log `Spotify account is …`, tag Kilex). The sheet asks again on open while not known to be Premium.
- Quality line (owner's words): Spotify → "High Quality" + small Spotify logo, no name; YouTube → only the quality, no logo or name; others keep their name (`LosslessLabel(spotifyMark)`, the words give way so the logo always fits).
- Owner: "Play songs YouTube doesn't have" is the default, no switch. The row is gone from Settings → Extensions; Spotify's audio source is always on (`SourceRegistry` seeds it on, `setEnabled` refuses to turn it off, no switch in Sources).
- Not checked on a phone (none connected). If Spotify is still missing, read the two log lines above.

## 2026-11-28 · Claude Opus 5.5 · Spotify as a source for Premium (app only, no APK yet)

- Play from sheet: Spotify is listed when the account is Premium (`ExtensionPlayback.premium`, asked of the extension at start, when extensions change, and when the sheet opens; at most every 5 min). Free accounts never see it. Rows show logos (`SourceLogo`: YouTube Music and Spotify marks; add-ons show their site's favicon over the initial).
- Picking Spotify is saved (`SourceSettings.playFrom = EXTENSION`, `ExtensionPlayback.playFromExtension`) and every next song is looked up on Spotify and swapped in (`PlaybackService.keepPlayingFromExtension` on each track change → `playFromSource(remember = false)`). Not on Spotify → stays on YouTube. Picking YouTube or another source turns it off. A Free answer turns it back to YouTube.
- `ExtensionSource` is searched only through `picked()` (used by `SourceResolver.streamFrom`), never by the automatic walk, so Free listeners and ordinary playback are unchanged.
- Player quality line: Spotify and YouTube Music show as a small logo at the end instead of the name (`LosslessLabel(mark = …)`).
- Look-ahead (same day): when a song starts, the next YouTube song is found on Spotify (`SourceResolver.findOn`, search only) and its file prepared; the queue item keeps its YouTube id but its URI gets `xs`/`xt` marks (`ExtensionPlayback.mark`). The resolver holds a marked read until it is heard, then opens Spotify's copy; any failure (or the pick turned off) throws and `PlaybackFallback` puts it back on YouTube. Cache key for marked songs is Spotify's (`AudioCache.phoneKey`). ListenMirror follows marked songs as Spotify's. Not with crossfade/smart fade on (those keep the swap after the start).
- Gapless (extension 1.20): new contract `drmFile(songId)` (ExtensionApi, SpotifyExtension, ExtensionCalls, proxy). On Premium it hands over the file with nothing played (`SpotifyMirror.file`, adds the id to `heardIds`); the device starts the song when ListenMirror says it is heard (`SpotifyMirror.apply`). App: `ExtensionPlayback.loadsAhead()` (Premium + extension >= 1.20) makes `ExtensionSource.stream` use drmFile and skips the "wait to be heard" hold (`awaitHeard`, `awaitHeardId`), so Spotify songs preload like any next song, crossfade included. Free and older extensions keep the held drmAudio path (ads first). A swap to Spotify marks the playing song (`markPlaying`, by file link) so it is followed on Spotify.
- The owner asked: no APK until all features of this batch are done. Only compile + tests were run.

## 2026-11-28 · Claude Opus 5.5 · Spotify songs start faster (extension 1.19)

- New contract: `drmPrepare(songId)` and `premium()` (ExtensionApi, SpotifyExtension, ExtensionCalls, ExtensionHost proxy).
- While a Spotify-backed song waits to be heard (`ExtensionPlayback.awaitHeard`, it is the next song), METH asks the extension to prepare it: `NativeEngine.prepare` looks the file up (manifest, storage-resolve, seektable: three small requests, no audio, nothing played or reported). Cached until the CDN link expires (Resolver cache is now a ConcurrentHashMap).
- Premium (Web API `me.product`, `SpotifyEdits.premium`): `SpotifyMirror.audio` hands the prepared file to METH at once and tells the device to play beside it. Free accounts keep the full load first so ads are never skipped (the cache still saves round trips).
- Log lines: `prepared <uri> in N ms`, `audio: ... at once (Premium)` (tag KilexSpotify).
- Next (agreed with the owner): Premium users get Spotify as a source in Play from, with logos on that line; picking it keeps every next song on Spotify until they pick YouTube again; songs Spotify lacks fall back to YouTube; a free account never sees it (and a saved choice goes back to YouTube). Free: Spotify only when YouTube lacks the song, as now.

## 2026-11-28 · Claude Opus 5.5 · Episodes play, artist pages tidied, suggestions fixed (extension 1.18)

- Your Episodes: the library card is now a SHOW (`SpotifyPodcasts.isSaved`), loaded from the Web API `me/episodes` (`SpotifyPodcasts.saved`), so episodes have art and show name and play in METH like a show's (`loadShowEpisodes`). Before, it was read as a playlist and episodes became unmatched song rows that sent you to Spotify. Spotify-only shows (locked audio, no publisher file) still can't play.
- Artist pages: Play is white again (`playColor` returns the fallback). No "Spotify" pill (`PageSourceChip` removed): a small white logo sits next to the counts (`CountsLine`, `SourceMark(mono = …)`), with the numbers in bold. YouTube Music artists get the same line with subscribers and monthly listeners under the name (`YouTubeArtistBadges`; no longer repeated in About). Profiles show the logo before their counts. The Liked songs card is a soft blue wash with a blue heart.
- The artist ⋯ menu uses METH's menu panel and rows (`iosMenuColors`, `IosMenuShape`, `IosMenuRow`).
- Account box: Settings is a full row at the top ("Sources, sound, extensions and more"); Add account is a small link next to Manage accounts at the foot.
- Search on the Spotify tab: chips in a scrolling row (All, Songs, Albums, Artists, Playlists, Profiles) instead of a squeezed pill.
- Send listens status is plain words; Spotify's reason goes to the log only. The app also hides any status that looks like a web address (older extensions).
- Playlist suggestions: when every song found was suggested before, the page starts over (it used to go empty); one service with no answer hands over to the other; Spotify's extender is asked again with a shorter skip list for big playlists. A song you add from the suggestions shows in the list at once and comes back out if the service refuses (`dropRow`).
- Later the same day: YouTube artist line shows monthly listeners only (subscribers only when there are none). Changing Sources → Recommendations now swaps the waiting AutoPlay songs at once (PlaybackService, collects `sourceSettings.upNext`); the listener's own queued songs stay; not in a party.
- Suggestions, round 2: each service is given 12 s at most; if the chosen one hasn't answered in 4 s the other starts too and fills in (the chip then shows who answered); switching chips shows a page's last suggestions at once for 10 min (`suggestKept`); seeds with a Spotify id skip the search; a log line `suggestions: N from X in ms` (tag Kilex).
- Settings → (lyrics rows): "Hide song meanings" switch, the same setting as Song story's Genius switch (`AppSettings.geniusMeanings`).
- Checked for the owner: no Spotify cookie is hard-coded; the Canvas field shows the listener's own sp_dc, saved at their Spotify sign-in. The kxt is not minified, so its code can be read with a decompiler; the signature stops changed copies loading.
- Open: Spotify code still in the app and shared modules (older work: KilexSpotify.kt, SpotifyLoginScreen, shared data/spotify, the suggestion code's spotify:track ids). Rule 2 says it belongs in extension-spotify; needs a move.
- Not done: the slow start of Spotify-only songs (the hidden device loads the song before METH can play it; to look at). The owner's "another big problem" is unknown: ask.

## 2026-11-27 · Claude Opus 5.5 · Play songs YouTube doesn't have, from Spotify (extension 1.17)

- New source kind `EXTENSION` (`data/sources/ExtensionSource.kt`), last in the walk (rank 4), seeded on, never searched. A Spotify row with no YouTube Music match is queued as `src:<config>::<spotify id>` (`ExtensionPlayback.queueable/playable`; MainActivity `playFrom`, `MainViewModel.playableExtensionSong` for search taps).
- At play: `ExtensionPlayback.awaitHeard` holds the resolver until the song is current (ListenMirror.current), then `drmAudio(id)`: the hidden "METH" Spotify device loads the song as Spotify's players do; `SilentPlayer.heard` relays the CDN links instead of fetching, and keeps the clock. METH's ExoPlayer plays the file; `ExtensionDrm` (lazy per item, no cost for other songs) unlocks it with `drmLicence` and privacy mode via `drmCertificate`.
- Ads: never skipped. If Spotify puts an ad first, `drmAudio` returns null and the song fails over (other sources, else skipped). Footer in Settings says so.
- ListenMirror always follows a heard song (pause/seek/end), whatever "Send listens" says.
- Settings → Extensions → Spotify: "Play songs YouTube doesn't have" (the source's enabled switch). Play from lists the extension only while it plays; "Play from" can swap to Monochrome. Never downloaded (`activeForDownload`). Plays on every quality rung (`permits`, test updated: `AudioQualityCeilingTest`).
- Contract: `ExtensionFeature.AUDIO`, `drmAudio`, `drmLicence`, `drmCertificate`, `ExtAudio` (all four places).
- **Not tested on a phone.** Unknowns: Media3's fMP4 + Widevine path in METH's player (worked in Myspoti's own player), start time (~2-3 s), cache replays (licence comes from the extension directly).

## 2026-11-27 · Claude Opus 5.5 · Spotify and YouTube artist pages, profiles, search (extension 1.16)

- Artist pages: a source chip under the name with the service's logo ("Spotify", "Spotify profile", "YouTube Music") on every artist page (`PageSourceChip` in `ServiceArtistExtras.kt`). Spotify pages: green Play (`DetailPage.playColor`), blue verified tick, a gold rank pill, Liked songs card moved under Play/Follow (`ServiceLikedCard`), and Spotify's latest release drawn as the top release card (shelf id `…/artist/latest`, no YouTube + on it).
- Profiles: Follow is a green pill; Block/Unblock (asks first) and Copy link are in the ⋯ menu; no "Don't play this artist" on a profile (`ArtistMoreButton` takes the profile). A Share button shows before the dots on every Spotify page. No empty "Top songs" heading.
- Search: profiles read "Profile", and Spotify's All now has up to 2 people after artists (extension `search(null)`).
- Settings → Extensions: three groups: added extensions + Add; Spotify (Send listens, "Send to Spotify only on Wi-Fi"); Updates.
- Play counts are short ("45M plays"): Song story chip next to YouTube views, Billions Club as a chip; Popular rows too.
- Tapping the artist in the player or Song story on a Spotify song opens the Spotify artist page (`openServiceArtistIfFrom`), with YouTube's page as fallback.
- Owner question answered: Spotify-only songs can't be heard in METH yet; the mirror engine could play them aloud (ads included on free). Proposed as the next project.
- Account box (Switch account) redesigned: Accounts title with a round Settings button, a YouTube Music card (profiles + Add account), a Spotify card (Your profile), Manage accounts as a small button at the foot (`AccountProfileSelector.kt`).
- Next asked by the owner: play Spotify-only songs in METH with Widevine (Settings switch, ads play on free).
- Still waiting: "also like this library page" (unclear, asked the owner), kxt upload to public meth-releases (owner's OK).

## 2026-11-27 · Claude Opus 5.5 · One METH app

- Test APKs are now `:app:assembleProdDebug` (`com.meth.music`, the public release's package and debug key), so they install over the owner's METH. The dev flavor (`com.meth.music.dev`) made a second METH icon. AGENTS.md build command and APK path updated.
- The dev flavor's icon label is METH too (was "METH Dev").

## 2026-11-27 · Claude Opus 5.5 · Send listens to Spotify (extension 1.15)

- Settings → Extensions → "Send listens to Spotify" (off by default) and "Only on Wi-Fi" (on). While on, a hidden Spotify Connect device called "METH" plays the song METH plays, silently, so it reaches Spotify history, Wrapped and top artists.
- Extension: Myspoti's native engine ported to `extension-spotify/.../mirror/` (credit kept). New `SilentPlayer` (MediaDrm licence + CDN fragments at play speed, nothing decoded) and `SpotifyMirror` (follows METH: song, pause, seek, speed; stops at the song's end; leaves Connect after 1 min idle; never takes playback from another playing device; never skips an ad, the song is just not sent; YouTube songs matched by title, artist and length within 3 s).
- App: `extension/ListenMirror.kt`, called from `PlaybackService.playbackListener.onEvents` and `adoptPlayer`. Contract: `listen(ListenState?)`, `listenStatus()`, feature `LISTENS` (all four places).
- Tests: the engine's 33 tests came along (fixtures in `extension-spotify/src/test/resources/fixtures`), plus `MethMirrorTest`. Fixed the old `SpotifyHomeTest` that still expected podcasts to be left out (since 1.11 they open).
- **Not tested on a phone** (no phone on USB). Unknowns: Spotify accepting the phone's Widevine licence, and the listen really showing in Recently played. If it doesn't work, turn the switch off; revert the commit if needed.
- Licence: the engine is Myspoti GPL-3.0; METH's source must be public before this APK goes to the public.

## 2026-11-27 · Claude Opus 5.5 · Extension auto-update

- `extension/ExtensionUpdater.kt`: once a day, 20 s after start, reads the newest release on `Baraka-kileo/meth-releases` (`data/MethReleases.kt`, pre-releases count), downloads any `.kxt` whose file changed, and `ExtensionHost.update` swaps it in only if it is signed for METH, already added, and newer. If the new copy won't start, the old one goes back. Toast "Updated: Spotify 1.15".
- Settings → Extensions: "Update automatically" switch (on by default, `AppSettings.extensionAutoUpdate`); tapping the row checks now.
- The app update dialog (`AppUpdateChecker`) now reads METH's releases too (asset `METH-<version>.apk`); it was off before. Android still asks before installing an app.
- **Release step:** upload the new `spotify.kxt` to the newest release (`gh release upload <tag> spotify.kxt --clobber -R Baraka-kileo/meth-releases`). The file on v0.0.1 is still the old extension.
- Not tested on a phone.

## 2026-11-27 · Claude Opus 5.5 · Spotify matched to the source (214d0444, extension 1.14)

- Artist page opened from Spotify is Spotify's (`MainViewModel.openExtensionArtist`, data from `SpotifyPeople.artist`): verified, monthly listeners, "Your #N artist of the past …" pill, Liked songs by them (from the saved Liked Songs copy), Latest release, Albums, Singles and EPs, Compilations, Appears on, Fans also like, About, Follow. Falls back to the YouTube artist page if Spotify doesn't answer. Badges drawn by `ui/screens/ServiceArtistExtras.kt`.
- Play counts: Popular rows show the full count; Song story shows "N plays on Spotify" and a Billions Club chip at 1B+ (`SpotifyPeople.plays`, cached 6 h). mystreamcount not needed.
- Source actions: a Spotify song's menu has Go to radio (Spotify radio playlist), Share / Copy link (open.spotify.com), Go to artist on Spotify. YouTube songs keep Start radio. Artist page ⋮ has the same for Spotify artists.
- Profiles: new Profiles search filter (Spotify only), profile pages (followers · following, Follow, Block with a confirm, public playlists, following, followers, top artists), Your profile in the account picker.
- New contract methods: artist, plays, profile, people, follow, block, radioCard, link (all four places done).
- Not tested on the phone yet. Block uses spclient socialgraph; if Spotify refuses, the button flips back.
- Next: extension auto-update (proposal given to owner), hidden Spotify web player (own project, later).

## 2026-11-27 · Claude Opus 5.5 · Tablet fixes (ba307be2)

- Speed dial (`KilexHomeMoods.kt` SpeedDialShelf): column count now follows the width (tiles at least 140dp, 3 to 8 columns); the lead page is the 2x2 tile, the small ones beside it, and one full row. Phones look the same as before.
- Sideways player (`LandscapePlayer.kt`, wired in `NowPlayingScreen.kt`): the title opens the Song story (with the arrow), the comments button sits at the end of the caption line, and the lyrics bar has Sing. These were portrait-only before.
- The Song story keeps a 640dp reading width on wide screens.
- Rule: a new player feature goes in both the portrait player and `LandscapePlayerLayout`.
- Not checked on a tablet yet: owner to test `apk-test/meth-tablet-fix.apk`. The Home title still scrolls over the page under the top bar's fade (same as on phones).


## 2026-11-27 · Claude Code (Opus) · Release build broke Spotify (fixed)
- **Owner report:** on the release APK the Library showed no Spotify playlists and no source switch, as if the extension wasn't added.
- **Cause:** R8 (release only) kept `TrackLog`'s name but reshaped its methods (`w$default` lost parameters). The extension calls `TrackLog` 32 times, so each Spotify call threw `NoSuchMethodError`; `ExtensionCalls` caught it and returned nothing. Debug builds don't shrink, so they worked.
- **Fix:** `-keep class com.meth.music.data.TrackLog { *; }` in `app/proguard-rules.pro`. Checked every app class the extension calls (`Http`, `TrackLog`, `SpotifyToken`, `extension.**`, `data.spotify.**`) against the R8 mapping: no other changes.
- **Rule:** any app class the extension starts using needs a keep rule, and a release build must be tested with the extension before handing it over (D31).
- Discord changelog rewritten in full (12 parts), download links still placeholders (repo is private).

## 2026-11-27 · Claude Code (Opus) · Release build of the night
- Library Edit order: the pick actions are one slim line that scrolls sideways; Delete is a normal pill with red text (it was squeezed into a tall red bar). Same Delete look on the Library pick bar (`KilexLibrary.kt`).
- Checked: Sing (Beta) and AI DJ (Beta) are off by default and only switched on in Settings → Beta features.
- Release APK: `:app:assembleDevRelease` comes out unsigned (no release keystore); it is zipaligned and signed with the debug key so it installs over the fast APK without losing data.
- Startup and repo checked: nothing new runs heavy at start (METH's inits only note file paths or load on IO); repo layout left as it is.
- **Open:** Spotify All top result skip (needs a Copy log).
- Name on screen is **METH** (all languages, dev flavor label, user-facing error text; tests updated: `MediaTaggerTest`, `SourceFormatsTest`). Folders stay `Music/Meth`, `Movies/Meth`, `Pictures/Meth` so nothing saved is lost.
- Public release = prod flavor (`com.meth.music`), signed with this PC's debug key (no release keystore yet). Owner's phone runs the dev flavor (`com.meth.music.dev`).
- Discord changelog for 0.0.1: `docs/release/METH-0.0.1-discord.md`.

## 2026-11-27 · Claude Code (Opus) · Search top result = row tap, Beta features page
- Search's Top result card now calls the same `onSongClick` as the song rows (`SearchScreen`), so the two can't differ.
- `resolveExtensionSong` logs which YouTube copy each Spotify song became (Copy log).
- **Still open:** owner says Spotify All's top result skips after "Upgrading quality" while the same song plays from Songs. No code difference found after the tap; the All list is parsed by `SpotifyGql.search.all`, Songs by `search.tracks`. Need a Copy log right after a skip.
- Settings has a **Beta features** page (`SettingsCategory.BETA`): Sing (Beta) and AI DJ (Beta) switches. Sing moved there from Playback.

## 2026-11-27 · Claude Code (Opus) · Genre chips, many artists per request
- `PlaylistGenres` now asks Wikidata (SPARQL, 60 artists a request, by English label + musician kinds) and MusicBrainz (OR search, 15 a request, once a second) side by side; Deezer only for artists both missed. Tested live: 60 artists in under 2 s from Wikidata.
- Each source's chips are kept apart (`Stored.mbChips/wdChips/dzChips`, old entries migrated); an artist shows 2 chips, local genres first (`SPECIFIC`), then MusicBrainz's votes.
- Chip rule like Spotify: about 15 songs a chip (1 in 20 in small playlists), up to 16 chips.
- Smooth: redraw once a batch (`publish`), chips on screen keep their places (`PlaylistGenreChips`), lookups finish for a minute after the page closes (`STOP_GRACE_MS`).
- Mood chips (Chill/Party/Workout per song) need a Last.fm key: later.

## 2026-11-27 · Claude Code (Opus) · Spotify top result, Sing switch, mix kind
- **Spotify search top result** plays: its play button now matches the song to YouTube Music first, like the rows under it (`MainActivity` onTopResultPlay). Before, Spotify's id went to the player, which loaded forever and skipped. The prefetch skips Spotify rows (`MainViewModel.prefetchTopResult`).
- **Sing (Beta) switch** in Settings, off by default (`AppSettings.singEnabled`, key `meth_sing_enabled`). Off hides the song-menu row and the lyrics mic (`AppSettings.singMicShown`) and puts the voice back.
- **Mix result page** says what Save makes: YouTube Music mix, or our daily playlist and why (songs/playlists/Liked in it, or an artist YouTube doesn't know).
- Checked: AI Sing work stops on the next song (`AiSing` collectLatest cancels when vocals go back to 1).
- **Asked, not built:** better vocal model (MDX-Net), more genre chips research, playing Spotify's own audio (answered: not possible inside METH).

## 2026-11-27 · Claude Code (Opus) · Copy log wider, BitChord → METH on screen
- **Copy log** now ends with "everything else in the last 3 minutes", every line from any song, each tagged with its id (`TrackLog.recentOthers`). Header reads "METH log".
- **Still open:** the first song from search plays, shows "Upgrading quality", then skips. The owner's log was copied 5 s in, before the upgrade. The suspects are the mid-song swap (`PlaybackService.swapIn`) and the recovery that ends in `skipPastUnplayable`. Next log should show which.
- **BitChord → METH** where people see it: lyrics share card, Replay poster and stories (word next to the logo), Settings "Music/Meth", share folders Movies/Meth and Pictures/Meth.
- **Kept as BitChord on purpose:** log tags inside code, User-Agents (the addon servers check for "BitChord"), ListenBrainz/Last.fm client name, the addon message "only works in the official BitChord app" (it names that other app), BitChord's server links, licence credits, Kotlin class names, the Wear watch id.

## 2026-11-27 · Claude Code (Opus) · Real YouTube Music mixes
- **Mix → YouTube's own mix** (`dj/YouTubeMix.kt`): when every pick is an artist, the id is `RDAT` + modifiers + artists + `E`. Artist part = the artist's Google Knowledge Graph id (Wikidata P2671 `/g/…` or P646 `/m/…`) without its prefix, `a` first, `I` for the rest; one `/m/` artist alone with no choices ends `Ez`. Modifiers in order: mood mY/mX/mb/mc/ma, popular pY / deep pX / new dX, familiar iY / discover iX, variety rX/rZ. Checked live against YouTube; test `YouTubeMixTest`. Preview = `watchQueue(id)`; save = `setSaved(id)` (like/like). Mixes with songs, playlists or Liked Songs stay `LivingMixes`.
- **Library** labels both kinds "Mix" (`MainViewModel.withMixLabels`).
- **Untested:** saving needs a signed-in phone test (like/like on an `RDAT` id). If it fails, the toast says so.
- Roadmap: MDX-Net vocal remover added as a Beta option (owner asked to be reminded).

## 2026-11-27 · Claude Code (Opus) · Release batch, part 4 (extension unchanged, 1.13)
- **Sing is Beta:** menu row "Sing (Beta)" with Apple's karaoke icon; lyrics mic hidden unless turned on in the Sing sheet (`AppSettings.singOnLyrics`); tap = on/off, hold = tall voice slider (`SingLyricsButton.kt`). Sing turns off on every new song (`AiSing.onSong`), so AI never keeps working. 2d310726
- **Genre chips:** two Deezer lanes beside MusicBrainz, chip bar 1 in 150 songs, up to 16 chips, more genres (Rumba, Afro House, Gengetone, Zouk, Funk, Folk). e3243741
- **Home chips** step down clear of the profile picture (`HomeScreen.CHIPS_UNDER_TITLE_GAP`). **Copy log** also carries the song before (`TrackLog.previousTrack`). e3243741
- **Spotify Explore** opens from a saved copy and from the moods Home already fetched (`ui/ExtensionExploreStore.kt`). e3b2d9c6
- **Not fixed (needs a log):** first Spotify song from search shows "Upgrading quality" then skips. Could not reproduce without the phone. Owner to play one, then Copy log on the next song.
- **Research, real YouTube mix:** YouTube Music's own radio builder works through Innertube: browse `FEmusic_radio_builder` (ANDROID_MUSIC client) gives artists with `RDATa…E` tokens; a radio is `RDAT<modifiers><tokens>E` (modifiers: variety rX/rZ, discovery iY/iX, filters pY/pX/dX, moods mY/mX/mb/mc/ma; see gist by toasterofbread). Tested: `next` on `RDATa11fqctt9w7E` returns songs. Not yet known: searching any artist's token (the builder's own search endpoint not found; tokens look like Knowledge Graph ids, /g/11fqctt9w7), and saving with `like/like` needs a signed-in test.
- **Research, better vocal remover:** MDX-Net (UVR) models, 30–67 MB, are what good apps use; they need ops our cut-down ONNX runtime lacks, so `native/onnxruntime/build.sh` must be rerun on Linux/WSL.

## 2026-11-27 · Claude Code (Opus) · Release batch, part 3 (extension 1.13)
- **Discord:** small picture is the METH logo by default, big one the cover; old default moved over once (`KEY_DISCORD_SMALL_V3`). 45df52fb
- **Mix stays a mix:** a Mix saved from New → Mix keeps its recipe (`dj/LivingMixes.kt`, `living_mixes.json`) and is rebuilt once a day, 30 s after the app opens: new songs added, old ones taken out, same playlist. YouTube lets no app make a real server mix. 45df52fb
- **Spotify shared playlists:** stacked faces of the owner and collaborators. New contract method `playlistFaces` (all four places), read from spclient `playlist-permission/v1/playlist/{id}/permission/members`, Web API profile for missing pictures. Untested on a real shared Spotify playlist: the answer's field names were guessed leniently. 381e56fe
- **AI vocal remover (Sing → Sound engine → AI):** reuses Automix's open-unmix vocals model (9 MB, MIT), downloaded only when asked (`AutomixModels.downloadVocals`, from BitChord's GitHub release). `playback/AiSing.kt` maps the playing song in 20 s pieces from the playhead (background thread, 2 cores, only while AI is picked and the voice is down) into 40 bands x 23 ms, kept for 40 songs in `cacheDir/sing_ai`. `VocalProcessor` Engine.AI applies it with a 2048-point FFT (45 ms late); unmapped parts use a left/right likeness fallback. The sink passes the song time (`PrecisionAudioSink` → `vocal.trackTimeUs`). Test: `VocalProcessorAiTest`. Needs a phone test: sound quality and battery.
- **Next:** owner's phone test of AI Sing and Spotify faces; battery report; open questions (which menu opens below the buttons, Discord Cooking, pin scope, bulk-like message, player looks).

## 2026-11-27 · Claude Code (Opus) · Release batch, part 2 (extension unchanged, 1.12)
- **Home chips:** picked chip goes first and back when cleared (`KilexHomeMoods.kt`). Spotify's moods no longer vanish: saved on the phone (`AppSettings.savedExtensionMoods`), not wiped on a short disconnect, asked up to 12 times with back-off, and again once Spotify's Home answers (`MainViewModel.loadExtensionMoods`). 9ef97b5b, a2195523
- **Settings:** "Start in best quality" (short). Discord default "Listening to {artist} on METH", moved over once for anyone still on the old default (`KEY_DISCORD_NAME_V2`). 9ef97b5b
- **Playlist page:** genre chips like Spotify's (`data/stats/PlaylistGenres.kt`, `ui/screens/PlaylistGenreChips.kt`): main artist looked up once on MusicBrainz (Deezer fallback), kept in `playlist_genres.json`, only while the page is open, 1 per second. Pick bar is a glass pill. Suggestions: small Radio switch with Both, a service mark on each, no repeats by name+artist, seeds asked in parallel. Stacked collaborator faces read from YouTube's header avatar stack (`InnertubeParser.parsePlaylistFaces`; untested on a real shared playlist). Buttons 8 dp apart. Spotify mark never "E". 2c6d814c, a9c6656c, e85f001c
- **Sing on lyrics:** mic between romanise and translate with a voice slider (`SingLyricsButton.kt`, `PlayerHost.singVocals`), uses the existing Sing engine. a2195523
- **Theme:** chips and the service switch use light Liquid Glass when it is on (`AppUiHost.controlSurface`). 6bce2b72
- **Not built:** AI vocal remover (owner OK: optional 20–40 MB download, off by default, nothing loaded or running until downloaded; needs an ONNX model + runtime and a cached instrumental per song); Mix saved as a real mix (needs research); "menu opens below the buttons" (unclear which menu); Spotify collaborators (needs the extension); battery report; Discord Cooking (Discord's own word always comes first).

## 2026-11-26 · Claude Code (Opus) · Release batch, part 1 built (extension unchanged, 1.12)
- **Library:** hold a playlist to pick several (Download, Add to Liked with a result toast, Delete, Select all); Downloads chip shows its own filters (Playlists, Podcasts, Songs, Albums); picked chip scrolls to the front; folder tiles in grid mode; Edit order has service marks, Download, Add to Liked. 9b00789b
- **Top bar:** tab titles and Home's skull logo sit in the bar, level with and as tall as the profile picture (`FrostedTopBar`, `AppUiHost.titlesInTopBar`). bba7b4ad
- **Switch row everywhere:** Explore has Both plus Customise (reorder, tap to hide; `AppSettings.exploreOrder/exploreHidden`); Radio Customise shows each section's service marks; Library has Customise (opens Edit order) beside its switch; Search uses the same `ServiceSwitch` with a Library side (new `library/onLibrary` params). bba7b4ad, 84889689
- **Settings:** Monochrome arrives off on new installs (`SourceRegistry.sourcesForInit`; existing installs keep their choice), Dolby Atmos off by default, "Play straight from the source (no mid-song upgrade)", Monochrome test lists the songs found (pick another) and has Play it. d6d675f5
- **Player:** Revert to original is now Switch source and opens Play from (`openPlayFromSheet()` in sharedUi `PlayerControls.kt`); songs by a Don't-play artist are greyed in lists (`AppUiHost.blockedArtists/byBlockedArtist`, used in `SongRowContent`). a1336210
- **Discord:** the METH logo picture is the in-app skull, white on black (`PresencePictures.drawLogo`, key `logo_meth`). 75a1b188
- **Not built yet (clear, next):** playlist page (collaborator faces, button gap, menu below, pick bar restyle with real Spotify logo, suggestions Both + icons + no duplicates + faster), Mix saved as real mix, Sing button like Apple Music, theme pass over the new pieces, battery report.
- **Waiting on the owner:** Discord Cooking (Discord's word always comes first), genre buttons place, missing Home chips, Discord default line, player looks, AI vocal model, pin scope, bulk-like message style.

## 2026-11-26 · Claude Code (Opus) · Release batch: started, nothing built yet (usage limit)
- The owner's call list is in ROADMAP Next ("release batch"). Their screenshots: when Downloads is picked, the other chips stay as its own filters; picking one leaves only X, Downloads and that chip.
- Only reading was done. Plan for the Library part:
  - **Bulk actions:** add `downloadLibraryItems` / `likeLibraryItems` to MainViewModel.
    - YouTube: songs from `collectSongs` / `YtMusicRepository.allSongs`, then `setLike`.
    - Spotify: `fetchWholeExtensionPage` + `ExtensionCalls.like`; match with `SpotifyImporter.matchTrack` for downloads.
    - Downloads go through MainActivity's `startDownload` lambda (permissions).
    - Pass `onDownloadItems` / `onLikeItems` to `LibraryScreen` (MainActivity is at its limit: one argument each).
  - **Hold a row to pick:** hold opens selection mode with a top bar; the three dots keep the menu.
  - **Downloads sub-chips** in `LibraryKindChips` (sharedUi `KilexLibrary.kt`).
  - **Grid tiles** for `LibraryLinkList`.
  - **Edit order:** service icons, Download, Add to Liked.
- Waiting on the owner: genre buttons place, missing Home chips (screenshot), Discord default line, player looks, AI vocal model OK, pin scope, bulk-like message style.

## 2026-11-26 · Claude Code (Opus) · Lossless: quicker Next, settings live, no false "not found"
- **Next never hangs:** a song starting now waits at most 1.5 s for an answer it wasn't given ahead (`DirectSourceGate.START_WAIT_MS`, used by `PlaybackService.resolveDirect`); then YouTube plays and the FLAC swaps in.
- **Look-ahead earlier and fuller:** the next 3 songs are checked at once (paused or right after a skip); the next song's opening is fetched once this one has played 12 s (`EARLY_OPEN_AFTER_MS`), 4 MB for FLAC (`AudioCache.DIRECT_PRELOAD_BYTES`).
- **No false "not found":** Monochrome rests a server only after 3 failures in a row, for 2 min (was 1 failure, 10 min). A lookup that hit a failure (`MonochromeSource.failures`) is not remembered as a miss. File head gets 8 s.
- **Settings without a restart:** raising quality, Start songs in lossless, or any source switch/server change calls `PlaybackService.onSoundSourcesChanged` (drops gate answers, YouTube pins in `StreamChoice`, read-ahead; the playing song looks for its FLAC now). Lowering also moves the playing song back to YouTube now (`leaveSourceNow`).
- **Seen working:** Monochrome page "Coming up" card from `DirectSourceGate.ahead` (checking / FLAC found / FLAC ready / YouTube / server slow).
- Downloads: a song Monochrome only has as AAC still downloads as M4A from YouTube (by design). Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Discord page like Mochy's
- Settings → Discord now works like Mochy's page: preview on top, Status, Activity, Lead with song, Clear when paused, then Name (type or pick an idea), Lines (first, second, third, small hover; placeholders {name} {artist} {album} {app} {quality} {status}; empty hides), Pictures (big: artwork / METH logo / your own; small: off / artwork / playing-paused badge / logo / rotating artwork with speed and smoothness / your own), Buttons (words + YouTube Music, Spotify, Apple Music, Tidal or your link; empty hides).
- Files: `data/discord/PresenceSettings.kt` (+ `PresenceText`), `PresencePictures.kt` (makes logo/badge/rotating GIF and puts them on catbox/uguu, kept until the host deletes them), `GifEncoder.kt`, `ui/screens/DiscordCustomize.kt`; `DiscordRPC.updateSong` takes the settings; stored as JSON in `AppSettings.discordPresence` (old name/first button carried over). Paused songs now show the paused card unless Clear when paused is on. 5617e8d5
- "Visit BitChord" button and BitChord project link are gone. The Dolby Atmos line no longer has a symbol.
- Not built from Mochy: artist artwork, Spotify Canvas / Apple animated cover, refresh interval. Still BitChord: the Discord application id (`DiscordApplication.ID`) — its icon shows if a song has no artwork; a METH app id needs the owner to make one at discord.com/developers.
- Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Batch 8 (extension unchanged, 1.12)
- **No start delay for add-ons:** the next 3 queue songs are looked up ahead (`DirectSourceGate.scout`, called from `PlaybackService.driveDirectWindow`); found and not-found answers kept (15 / 30 min). A known miss plays YouTube at once with no mid-song upgrade. Setting renamed "Start songs in lossless" with On/Off wording (wait vs. swap during the song). f8ff01cb
- **Quality line never empty:** YouTube's medium/low copies show "Standard" / "Data-Saver" (`LosslessOrStats`). f8ff01cb
- **Speed & pitch** is a bottom sheet with Reset (`SongSoundSheetHost`). f8ff01cb
- **Don't play this artist:** three dots beside Share on the artist page (`ArtistMoreButton.kt`), and "Don't play <artist>" under Open artist in every song menu (`Song.mainArtistName`). fda5c6ba
- **Play from:** tapping the quality line opens a sheet (`ui/components/PlayFromSheet.kt` via `PlayerHost.PlayFromSheet`): sources with status, tap one → looked up there for 8 s (`SourceResolver.streamFrom`), swapped in with the audition (`PlaybackService.playFromSource`, `playback/PlayFrom.kt`). YouTube = revert to original. Audio-now details under it + "Full audio pipeline". A hand-picked second swap is allowed (`handPicked` in `swapPointFor`). 78980ac2
- **Monochrome page:** Sources → Lossless card → Manage (`ui/screens/MonochromePage.kt`): status, switch, info, servers (stored one per line in the config's baseUrl; asked in order, a failing one rests 10 min and the next is used; Monochrome's own always last), Check servers, Test the module. ce6daaf8
- **Song menu:** Save cover art (`CoverArtSaver.kt`, Pictures/BitChord), Save queue as playlist (player menu, reuses `QueuePlaylistPicker`). a3231e49
- **Sing (karaoke):** player menu → Sing (`ui/components/SingSheet.kt`, `playback/SingMode.kt`, `playback/audio/VocalProcessor.kt` first in `DspChain`). Mid/side, 3 engines (Classic, Band, Smart), vocals 0–100 %, Karaoke/Duet/Original, instant glide. Not saved across app restarts on purpose. Tests: `VocalProcessorTest`. ead4e440
- Not done: YouTube quality chips in Play from (Mochy has them). Not tried on a phone. Sing doesn't apply in bit-perfect output (DSP is bypassed there).

## 2026-11-26 · Claude Code (Opus) · Batch 7 (extension 1.12)
- **Search menus:** Spotify search songs now get the song menu and swipe (`MainViewModel.menuSong` turns an ext:// row into the pending Spotify song). ba3153e4
- **Podcasts chip:** reads Spotify Home's Podcasts tab first, each part with its own time limit (`SpotifyExtension.podcastRows`). Extension 1.12. ba3153e4
- **Monochrome (built in):** `data/sources/MonochromeSource.kt`, `SourceKind.MONOCHROME` (rank 2, before YouTube), seeded for every install. Only real FLAC is taken (first 42 bytes read); AAC = miss, YouTube plays. Short timeouts, searches kept 30 min, the likely file checked during matching, size and length from one request (`SourceStream.knownBytes`). In `SourceResolver.directAddons`, so FLAC plays from the first note. Sources page: `LosslessCard.kt` (status + Lossless/High for Wi-Fi, mobile data, downloads). Downloads already walk it (download quality Lossless). 12feadee, 7958066b
- **Don't play this artist:** artist menu row (`BrowseActionsMenu.DontPlayArtistRow`), `AppSettings.blockedArtists`. Main artist only, like Spotify. Stepped over when the queue moves on or Next/Previous lands on it (`PlaybackService.skipBlockedArtist`), filtered out of AutoPlay/radio (`Autoplay.loadAutoplayTracks`) and the DJ. A song tapped on purpose, queued by you, or in a party still plays. 47ebf290
- **Lyric strip:** a long line slides along as it's sung (`Modifier.followLongLine` in `PlayerLyrics.kt`).
- **Speed & pitch:** player three dots → Speed & pitch (`SongSoundPanel.kt`, `playback/SongSound.kt`, `audio/ReverbProcessor.kt` in `DspChain`). Presets, dials, pitch follows speed, remember for this song. cfb39b9c
- **Researched, not built:** BitChord-X (Live now, DJ Sets, Sing/karaoke, account icons, Monochrome provider pool) and AI lyric translation. See ROADMAP Next.
- Not tried on a phone. Not checked: reverb sound on a real song; speed/pitch while crossfading.

## 2026-11-26 · Claude Code (Opus) · Batch 6 (extension 1.11)
- **Spotify typing list:** the Spotify tab now shows songs, the best artist, playlists and albums under the words while typing (`MainViewModel.startExtensionSuggestPipeline`; words and search asked at once). `MainActivity` used to hide that list on the Spotify tab.
- **Edit details:** on your own Spotify playlists, Rename + Change cover are one "Edit details" form (big cover to tap, name, one Save) — `EditDetailsForm` in `PlaylistPickerSheet.kt`, chosen in `BrowseActionsMenu`. YouTube playlists keep Rename (no cover change there).
- **Picked songs' heart:** full when every picked song is liked; a tap then unlikes them all (`PlaylistSelect.likedIds`, `MainViewModel.unlikeAll`). The playlist's three dots already had "Like all".
- **Customise Home:** a round Tune button ahead of Home's chips (`HomeMoodChips(onCustomise)`), as well as the one at the foot.
- **Podcasts:** Spotify rows now keep podcast cards (`SpotifyRows.card`, `MediaKind.SHOW`). The Podcasts chip shows your shows plus Spotify's own podcast category rows (`SpotifyExtension.podcastRows`). Before, it was empty for someone who follows no shows.
- **Playlist suggestions (Myspoti's way):** under your own playlists, "Suggested" with a YouTube Music / Spotify switch and Refresh; + adds the song (matched across services when needed). Spotify playlists use Spotify's playlist extender (`ExtensionService.playlistSuggestions`, all four places; `SpotifyEdits.suggestions`); otherwise a radio of 3 of the playlist's songs. One list: `DetailPage.suggestedSongs` (+ `suggestedFrom`, `suggestedLoading`). UI: `ui/screens/PlaylistSuggest.kt`.
- **Researched, not built:** hi-res sound. See the plan in ROADMAP Next (Monochrome lossless source from Mochy, add-ons easier to find, Myspoti `audio.source` extensions through the existing QuickJS module sandbox).
- Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Fun moments
- All in `sharedUi/…/ui/player/PlayerTalk.kt`. `NowTalk.active` = the moment whose bubble is up; the seek bar and the cover read it.
- The bubble rises from below (towards the seek bar) and grows from its tail. On the seek bar the active dot turns the accent colour and sends out two rings (`MomentMarks`).
- `MomentGlow` (placed over the cover in both NowPlayingScreen layouts, beside `SleeveTalk`): a short two-beat glow at the cover's edges when the moment's text has "drop" words (`DROP_WORDS`).
- Crowd: other moments within 3 s float up as small faces beside the bubble (`CrowdFloat`, up to 4).
- Double-tap a bubble: heart burst (`HeartBurst`), haptic, and a ❤️ with the count +1. The like stays on the phone only (`NowTalk.liked`, this run of the app); it is not sent to YouTube.
- 🔥 over the seek-bar dot of the 3 most-liked moments with 50+ likes.
- Reduce animation turns off the waves, the glow and the floating faces.
- Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Spotify podcasts (extension 1.10)
- **Contract:** `CardKind.SHOW` (a podcast) and `ExtensionService.audioUrl(songId)` (all four places). A show's page songs are episodes that play from the service's own audio, never a YouTube match.
- **Extension 1.10:** followed podcasts in `library()` (libraryV3 "Podcasts", `SpotifyLibrary.savedShows`), show pages (`queryPodcastEpisodes`, 50 per slice), episode audio = the publisher's own file from Spotify's soundfinder (`SpotifyPodcasts.kt`, adapted from Orpheon). A "Podcasts" mood (`kilex:podcasts`) gives a "Your podcasts" row; it merges with YouTube Music's Podcasts chip on Home.
- **App:** episodes are Songs with id `xaudio:<extension>|<episode uri>` (`shared/…/extension/ExtensionAudio.kt`). `Song.toMediaItem` makes `bitchord://extension?m=…`; the player's resolver asks the extension for a fresh link each open (`PlaybackService`, authority `extension`). `MainViewModel.loadShowEpisodes` fills a show page (up to 200 episodes). Library: shows go on the Podcasts shelf (`LibraryMerge`).
- **Limits:** Spotify-only shows have no free file, so they fail to play (handled like any song that fails). Episodes can't be downloaded yet (downloads go through YouTube). Lyrics, comments and likes don't apply to episodes.
- Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Batch 5: player, library and search fixes (extension 1.9)
- **Comments:** the corner button is clear now (80%, soft dark pill). The comments sheet has a third tab, **Moments**: the times people wrote about, in song order, on a timeline; a tap plays from there (`PlayerTalk.kt`, `MomentsList`).
- **Library:** grid is 3 across on phones (6 on wide screens), Radio's mix size. The **Downloads chip** lists everything downloaded whole from any service (Spotify playlists too: marked cards) plus copies of things no longer listed. **Edit order** sheet shows covers, tap to pick, Select all, Delete (with a confirm): own playlists deleted, saved ones unsaved (YouTube `VL…` or Spotify), downloads removed (`MainViewModel.removeLibraryItems`, `LibraryScreen(onRemoveItems)`, `DragList` got `leading` / `picked` / `onTap` / `rowHeight`).
- **Radio:** the Customise button sits level with the source switch.
- **Player:** tapping the quality line ("High quality · YouTube") opens the Audio Pipeline (`PlayerPopups.pipeline`).
- **YouTube Premium audio speed:** the Premium ask (slow signed-in clients) and the ordinary ask run together; Premium wins if it answers within 2 s, else the first good answer plays. After 4 Premium losses in a row it rests 10 minutes (`StreamResolver.fastestInnerTubeX`).
- **Spotify search:** while typing, Spotify's songs and artists show under the word suggestions (covers, tap plays/opens); the All tab shows a Top result card (`MainViewModel.extensionRows`).
- **Change cover** for your own Spotify playlists: menu → Change cover → pick a picture; cut square, ≤640 px, JPEG under 256 KB base64 (`ui/library/CoverImage.kt`). Contract: `ExtensionService.setPlaylistCover` (all four places), extension 1.9 `SpotifyEdits.cover` (Web API image upload).
- **Not done here:** Spotify podcasts (done in the entry above). Also left: Spotify song reorder, Ask Music rename and icon.
- Not tried on a phone.

## 2026-11-26 · Claude Code (Opus) · Library batch 4, part 2 (extension 1.8)
- **Source switch:** Library and the New sheet use Radio's `ServiceSwitch` (Both / YouTube / Spotify with logos). New sheet: Import rows sit under YouTube Music; the playlist form no longer asks YouTube or Spotify again when the sheet chose it (`PlaylistPickerSheet`, `startOnExtension`).
- **History button** only on the Library tab (MainActivity top bar).
- **Library chips** (YouTube Music's order): Downloads, Playlists, Mixes, Podcasts, Songs, Albums, Artists, Profiles, Device files; an X clears the chosen one (`KilexLibrary.kt`). Mixes = RD ids, "Mix" subtitles, Spotify's made-for-you lists (`isMix`). Profiles = `FEmusic_library_non_music_audio_channels_list`. Songs = YouTube liked + library songs, tap plays (`LibraryScreen(onPlaySongs)`). Device files / Downloads chips show the folder rows.
- **Library rows:** three dots (opens the same menu as a hold); green downloaded mark on playlists/albums downloaded whole and on downloaded songs (host `downloadedCollectionIds`); a downloaded copy of a listed playlist shows only under Downloads.
- **Edit order:** swap button by the grid switch opens `EditOrderSheet` (drag handles, `DragList`); saved in `AppSettings.libraryOrder`, sort "Your order" (`LibrarySort.CUSTOM`).
- **Auto-download:** a song added to a playlist downloaded whole downloads too (`MainViewModel.keepDownloadedPlaylistInStep`, called from `appendToOpenPlaylist`).
- **Playlist page:** hold a song to pick several; bar with Select all, Download, Add to Liked, Remove (own playlists) (`ui/screens/PlaylistSelect.kt`). The song menu stays on the ⋮. Reorder songs: menu → Reorder (YouTube playlists; Spotify not yet).
- **Invite collaborators** in the menu of your own playlists, YouTube and Spotify (`inviteToPlaylist`; contract `InviteKind.EXISTING_PLAYLIST`, extension 1.8 `SpotifyEdits.playlistInvite`). YouTube invite asked every second up to 30 s (it came after ~20 s for the owner).
- **Comments button:** faint (35%), top-right on the "Playing from" line, pops in with a bounce (`CommentsCornerButton`); the moment bubble stays on the cover.
- **Not interested (Dislike) on Spotify songs:** marked and skipped here; the same song found on YouTube Music is disliked there. Spotify has no such call.
- **Mix:** about 100 songs (`CustomMix` SIZE 100, more per pick, 8 radios).
- Not verified on a phone. Spotify playlist song reorder still missing.

## 2026-11-26 · Claude Code (Opus) · Library batch 4, part 1 (extension 1.7)
- Plan for the whole batch, with research on YouTube Music and Spotify library chips and sorts: `docs/context/PLAN_BATCH_4.md`.
- **Spotify albums and artists in Library** (extension **1.7**): `SpotifyLibrary.saved()` (libraryV3 "Albums" / "Artists" filters); `LibraryMerge` puts extension cards on the shelf of their kind, so the Albums and Artists chips now work for Spotify. Podcasts from Spotify are left out (they can't play here).
- **Source picker:** only Both / YouTube Music / Spotify; "On this phone" removed. The Downloaded chip (was "On Device") and the Downloads / Local music rows show under every source.
- **Sort:** new Recently opened (the app remembers what you open from Library, `AppSettings.libraryOpened`, host `noteLibraryOpened`) and Creator. Sort and list/grid row moved above the Downloads / Local music rows. Sort menu restyled (rounded, theme colours).
- **Connect Spotify card** at the top of Library when the add-on is in but no Spotify account is (`ui/library/ConnectSpotifyCard.kt`); opens the Spotify sign-in, where a new listener can sign up too.
- **YouTube collaborate:** asks for the invite up to 5 times over about 20 seconds (YouTube is slow to give it), then falls back to the playlist link.
- Tests: `LibraryEntriesTest` (two new sorts), `LibraryMergeTest` (albums/artists shelves).
- **Next in the Library group:** Edit (reorder playlists by dragging), Mixes / Songs / Podcasts / Device files chips, downloaded playlists with marks, a progress bar and auto-sync. Not verified on a phone.

## 2026-11-26 · Claude Code (Opus) · Spotify search text, Mix as a page
- Spotify tab's empty Search says "Search millions of songs on Spotify." (`search_empty_on`, all languages; `SearchScreen(searchingExtension=)`).
- Mix opens as a full page (a full-screen dialog), not a sheet, so scrolling can't pull it away (`MixBuilder.kt`).
- Home long-press menu: Home and Library use the same `longPressMenuClickable` and the same menus; no difference found in code. Asked the owner which Home card shows no animation.
- Mix grid: genres spread across all three columns (`CustomMix.mixedGrid`, test `CustomMixGridTest`).
- YouTube collaborate: our call matches ytmusicapi 1.12.4 exactly (`browse/edit_playlist`, `ACTION_CREATE_COLLABORATION_INVITE_LINK`). The owner says YouTube Music's own app fails too, so it is the account; when no link comes back the playlist link is shared and the notice says to use Invite collaborators in YouTube Music. RuralBrick/youtube_music_blend only mixes playlists (no invite), nothing to take from it.
- No APK built (owner asked); compile and tests checked only.

## 2026-11-26 · Claude Code (Opus) · Mix fixes, Radio reorder crash, comments corner, download notice
- **Mix** (`dj/CustomMix.kt`, `ui/library/MixBuilder.kt`): crash on tapping a searched artist fixed (two artists with one name gave the grid a repeated key). A searched artist, once tapped, is picked and the search closes. Suggestions now rank artists from the app's listening (imported history too), YouTube Music history and liked songs; a **Your Likes** tile builds from liked songs. Artists get their own photo and genres a cover of a YouTube Music playlist of that music (`CustomMix.picture`, 4 at a time). Names like Spotify's: "X Mix", "X & Y Mix", "X, Y & more", mood in front ("Chill X Mix"). A saved mix opens with its songs at once (`openDetail(knownSongs=)`), subtitle "N songs".
- **Radio reorder crash:** rows keyed by section, no reset mid-drag, guard on a missing row; the sheet refuses to close while a row is held (`RadioCustomise.kt`).
- **Comments:** chip and moment bubble moved to the cover's top-left corner (`SleeveTalk(modifier)`), Best Part alone at the foot.
- **Quality badge** shows where it plays from: "Lossless · Confih", "High quality · Confih", or the source name alone for a non-YouTube source (`LosslessOrStats`).
- **Downloads:** when an add-on is on but had no file to save, a toast says the song was saved from YouTube instead (`Downloads.tellYouTubeFallback`). Existing reasons an add-on is left out (allowDownloads 0, needs lossless output) still show as before.
- **Invites (research):** YouTube Music collaborative uses `ACTION_CREATE_COLLABORATION_INVITE_LINK`, same as ytmusicapi. Spotify has no public API for invite or Blend links; ours uses the clients' private spclient calls. The "Spotify gave no link" seen was most likely the old 1.4 extension not loading. Not verified on a phone.

## 2026-11-26 · Claude Code (Opus) · Extension would not add, instant links, Spotify suggestions
- **Extension would not add:** the old `spotify.kxt` (1.4) was built for the app's old names (`com.music.bitchord`), so after the rename the app can't start it. Only kxt 1.5 or newer works. `ExtensionFiles.load` now says "from an older version of the app" instead of "couldn't start" (`ExtensionHost.startError`).
- **Paste a link in Search:** opens at once, no Search press. Spotify links (playlist, album, artist, song) and YouTube / YouTube Music links (`MusicLink.openPasted`, `MainViewModel.openPastedLink`).
- **Spotify search suggestions:** contract `suggestions(query)` (all four places), extension **1.6** uses Myspoti's `searchSuggestions`; the Spotify tab shows them while typing (`startExtensionSuggestPipeline`); tapping one searches Spotify.
- **Not verified on a phone.**

## 2026-11-26 · Claude Code (Opus) · Meth name and package, smooth chips, Mix, Taste match, Radio, comments
- **Name and package:** app is **Meth** (all builds; dev label "Meth" too). Package `com.meth.music` (dev `com.meth.music.dev`, TV `.tv`, benchmark `.benchmark`). Source folders and Kotlin packages moved from `com.music.bitchord` (JNI names too). Strings say Meth, not METH or BitChord; download folder `Music/Meth`. Kept on purpose: add-on user agent "BitChord/..." (add-ons check it), copyright headers, Listen Together server, invite links, Discord "Visit BitChord" button. A new package installs as a new app: sign in again. Google Drive sync needs an OAuth client for the new package.
- **Mood chips:** reorder rewritten (`KilexHomeMoods.kt`, `ChipDrag`): the held chip is placed from the row's own layout, swaps with whatever it covers, and the row scrolls when held at an edge.
- **New sheet:** Playlist and Collaborative open the same form as Add to playlist (`PlaylistPickerSheet` + `startCollaborative`, `startOnExtension`, a Collaborate switch). Collaborative makes the playlist, gets the invite link (one retry) and opens the share sheet. **Taste match** page (YouTube Music's words) → collab playlist seeded with top 25 → share. **Mix** → `MixBuilderSheet` (Pick music grid of your artists + genres, search, Adjust: variety, discovery, filters) built by `dj/CustomMix.kt` from YouTube Music search + radio; Play or Save.
- **Radio:** Customise (tune button): which service it opens on (`AppSettings.radioStart`) and drag order of sections (`radioOrder`, `RadioCustomise.kt`, `MethRadioPrefs`).
- **Settings search:** multi-word search; Customise Home and Sources rows carry the names of the settings on their pages.
- **Downloads:** choosing an add-on's audio quality also sets download quality (`SourceRegistry.pickQuality`, test `AddonDownloadQualityTest`).
- **Comments and moments:** `data/comments/SongComments.kt` (ported from Myspoti), `ui/player/PlayerTalk.kt`: a small comments chip by Best Part, the comments sheet (Top/Newest, replies, tap a time to play from it), a bubble when a moment plays, dots on the seek bar. Setting "Comments and moments" in Playback.
- **Not verified on a phone.** YouTube Music's real Taste match and Mix have no public API; Meth builds its own (D22).
- **Next:** owner tests; collab invite may still fail if YouTube Music refuses the edit (the toast says so).

## 2026-11-26 · Claude Code (Opus) · METH batch 2: New sheet works, DJ button, Radio logos
- **Logo:** in-app `ic_logo` is the white shape again (`scripts/meth_logo.py` uses `mono_paths`); `meth_logo` deleted; Home logo 1.4× the heading (was 0.9×); onboarding uses the white logo.
- **Radio:** with Both, each section title has its services' logos (`SourceMarks`, `rowSources`; `LocalRowSource` is now a list); cards have none.
- **New sheet** (`MethNewButton.kt`): fixed 420 dp, app background, rows like the picker's. YouTube Music collab (unlisted + `Innertube.collaborationInvite`), Make a mix (`playDjMix`), Blend (collab seeded with top 25), Spotify collab + Blend (contract `invite`, extension **1.5**), CSV import (`CsvPlaylist`). Button offset by `BottomChrome.height` (the bars' measured height). Old Library + menu, `CreateRows`, `LibraryActionRow` removed.
- **Home:** mood chips drag to reorder (`AppSettings.homeMoodOrder`, `HomeMood.inOrder`); `HomeDjPlace` Top / After first row / Bottom (`DjMemory.place`, Customise Home); one DJ card; red DJ button (`KilexDjTopButton`). Defaults: Top picks and Find your mood off.
- **Settings:** in a category page only the first card drops its header, so Sources and Content Preferences no longer touch.
- **Clean-up:** JioSaavn comments, `enable_anyway`, tester backup excludes, `hasConflictingAlbums` / `uniquelyMostCreditedCloseMatch` + tests. All 50 missing translations added (19 languages), so LocaleStringsTest passes.
- **Not verified on a phone.** Spotify invite endpoints are ported from Myspoti's web-player calls; YouTube Music's from ytmusicapi.
- **Next:** full Make a mix screens; opening Blend / collab invite links inside METH; Radio rows reorder.

## 2026-11-26 · Claude Code (Opus) · METH logo, New button, owner's default fixes
- **Logo:** owner's skull SVG (`assets/meth/meth-logo.svg`) → `scripts/meth_logo.py` writes `ic_launcher_foreground/monochrome/background` (purple), `ic_notification_logo` (white shape), `ic_logo` (colour, 730x484 box so callers keep sizes; tints removed) and sharedUi `ic_logo`/`meth_logo`. All icon-picker aliases use it; old BitChord rasters deleted; `AppIcon` previews dropped. Dev label "METH Dev".
- **New button:** `app/…/ui/library/MethNewButton.kt`, passed to `LibraryScreen(newButton=)`; the toolbar + and Import are hidden when it is there.
- **Defaults (owner):** Direct source stream on, Home mood picture back on, Spotify name back in Library rows, Premium audio off, cached folder off (unchanged).
- **Next:** build the "Coming soon" rows (collab, Make a mix, Blend, SoundCloud, CSV), then §7 player menu.

## 2026-11-26 · Claude Code (Opus) · METH checklist batch 1
- **Removed (owner):** the who's-online ping (`data/presence/`), the add-on phone check (`AddonAuth`, tester code, `ADDON_AUTH_URL`), the "lossless output only" block (`SourceConfig.awaitsLosslessOutput` is always false), JioSaavn (source, service, strings, tests). An add-on that demands BitChord's verification now says "only works in the official BitChord app" (D20).
- **Added:** Spotify links in Search (`SpotifyLink`, `MainViewModel.openSpotifyLink`); SponsorBlock switch (`playback/SponsorBlock.kt`, video versions only, hashed lookup); "Like all songs" in the playlist/album menu (`MainViewModel.likeAll`); Radio **Both** (default) in `ServiceSwitch` + `MainViewModel.bothMixes`, logos on mixed cards; History button on every main tab; Beta badge on the DJ card.
- **Defaults:** DJ hidden until turned on, Home picture off, music videos play as audio and Home hides videos, SponsorBlock on. Spotify Canvas sign-in only shows with an extension. Profile photo frame removed. Library list rows no longer repeat "Spotify" next to its logo.
- **Kept on purpose:** Listen Together, invite links, Google Drive sync (owner said keep). Old Import Spotify button stays until the New sheet exists.
- **Waiting on owner:** cached songs (merge or switch), Direct source stream default, New button (floating too?), premium-audio default (can't tell Premium accounts apart), logo.
- **Next:** New sheet (§4), player ⋮ menu as a smaller sheet and Best part/Moments in it (§7), Switch source (§2), full DJ page + AI button (§6).
- **Not verified on a phone.** Extension unchanged.

## 2026-11-26 · Claude Code (Opus) · The app is now METH (0.0.1 pre-release)
- **Owner decided:** the app is **METH — Music Experience That Hooks**, version 0.0.1, pre-release. "METH" in caps everywhere on screen; BitChord only in the code.
- **Done:** every visible string in all languages (app res + sharedUi composeResources) says METH instead of BitChord / Kilex Music / Kilex DJ ("METH DJ"); visible error messages in the addon, backup and extension code too. Settings footer is "METH 0.0.1 · pre-release" + the full name, no links. `bitchordVersionName` = 0.0.1 (versionCode 42 kept so it installs over). `AppUpdateChecker.check` is off (`METH_RELEASES = false`): it asked BitChord's GitHub and would have offered BitChord as an update.
- **Kept on purpose:** package id, class names, log tags, `X-BitChord-*` headers and the `BitChord/v…` user agent (addons and servers expect them), "Saved to Music/BitChord" (the real folder name), the Discord presence button.
- **New:** `docs/context/METH_CHECKLIST.md`, every feature from the owner's long talk, sorted by priority. Work from it and tick items.
- **Next:** the logo (owner sends it) → icons everywhere. Then checklist §2 (remove JioSaavn, the import screen, upgrade-quality → switch source).

## 2026-11-26 · Claude Code (Opus) · Queue and Spotify speed fixes, DJ card reworked
- **Slow Spotify (Radio, Explore, AutoPlay, minutes):** `SpotifyToken` retried a failed token harvest (20 s) for every waiting request in turn; now a failure is remembered for 30 s and everyone gets "no token" at once. `ExtensionCalls.call` ran the extension inside the caller, so its time limit waited for a blocking network read; now it runs apart and the caller moves on at the limit.
- **Logo flipping to YouTube:** Spotify radio now carries on down one station (`KilexSpotify.radio`: one Spotify request per station, matches a few at a time and stops at the limit). Songs keep `externalId` and `origin` through Media3 (`PlayerConnection` extras), so a Spotify radio song is still Spotify's in the queue and needs no new Spotify search. The AutoPlay heading's logo follows the next AutoPlay song's origin.
- **Queue chips from Spotify:** with Recommendations = Spotify, the chips are All / Familiar / Discover made from the Spotify station (`SpotifyVibes` in `Autoplay.kt`; Familiar = artists this phone played). Deep cuts and decades stay YouTube Music only.
- **Queue:** opening it tucks the player controls away (scroll up brings them back); the header has a play/pause while they are tucked.
- **Radio tab (Spotify):** saved mixes show at once, fresh ones replace them.
- **DJ card (owner: looked AI-made, Swahili-only, always night songs):** calm card in the app's colours over the last mix's softened cover; an Ask box (type any request, its search leads the mix); chips in English from strings (For you, Forgotten favourites, Something new, time of day, Workout, Focus, Party); Play = For you, not the time chip; the AI answers in the phone's language.
- **Not verified on a phone.** Extension unchanged (keep 1.4).

## 2026-11-25 · Claude Code (Opus) · Kilex DJ inside the app, steps 0 and 1
- **Owner asked:** build the AI DJ inside the app (not an extension) from the research (`docs/reports/Kilex AI DJ design.md`, `RESEARCH_AI_DJ.md`). No talking yet; Search unchanged.
- **Done:** a "Kilex DJ" card at the top of Home (under the mood chips): moving colour card, last mix's name and words, covers, big Play, chips (time of day, Nyimbo nilizosahau, Something new, Bongo Flava, Amapiano, Workout, Focus, plus the DJ's own ideas), Familiar · Mix · New control, menu (AI key, clear memory, hide). Customise Home has a Kilex DJ switch.
- **How a mix is made** (`app/…/dj/KilexDj.kt`): code collects songs (this month's top, loved-then-forgotten from all time, YouTube radio of 3 seeds, Spotify radio when the extension has it, YouTube search for mood chips), `DjPicker.shortlist` filters (no live/remix, no doubles, 7-day repeats, skipped songs and artists), one Gemini Flash-Lite call picks 8–10 by number and names the mix, `DjPicker.check` fixes the answer (2 per artist, no same artist twice in a row, familiar song first). The queue gets 12 more from the same list. No key, AI resting or slow (9 s) → the same list picked by code; too few songs → YouTube radio.
- **Key:** listener's own free key from aistudio.google.com, tested with a free call, stored with Android Keystore (`DjKey.kt`), excluded from backups, sent only in a header. Budget 300 calls a Pacific day (`Gemini.kt`).
- **Skips** (`DjMemory.kt`, fed by `ListeningRecorder`): under 30 s on a DJ song = skip (song out 1 day, twice 30 days; artist skipped twice out for the session; two skips move it towards Familiar).
- **Small changes:** `KilexChip` is public (used by the card); `HomeScreen` has a `djCard` slot; MainActivity passes `KilexDjSlot` (a value, so no new lambda in `BitChordApp`).
- **Not verified on a phone.** Chip names are in code (they are also the mix's request), not in strings.
- **Next:** owner tests. Then DJ step 2 (Ask sheet / requests, talking with TTS) from the design report.

## 2026-11-25 · Claude Code (Opus) · Spotify edits fixed: web player route, notification heart, old Spotify pages
- **Owner report:** likes still went to YouTube Music with "Liked songs go to: Spotify"; the add-to-library button on Spotify playlists was grey; "nothing syncs".
- **Done (extension 1.4):** `SpotifyEdits` now sends each change first the way Spotify's Web Player does with this same token, as Myspoti does: GraphQL `addToLibrary`/`removeFromLibrary` (likes, albums, artists, playlists), `addToPlaylist`, `removeFromPlaylist` (row uids read with `fetchPlaylistContents`). Melo's spclient way and the Web API stay as the 2nd and 3rd routes. Liked ids fall back to the Web Player's Liked list. Every success and refusal now goes to `TrackLog`, so the player's **Copy log** shows "Spotify like (web player): done" or Spotify's answer.
- **App:** the notification/lock-screen/widget heart (`PlaybackService.toggleFavoriteFromNotification`) always rated on YouTube; now it follows Sources like the player's heart. Spotify playlists opened from the Library's old "Spotify" card (`SPOTIFY_PAGE_PREFIX`) now open as the extension's page (save button, edit menus) when the extension is there. A song not found on Spotify says "Not on Spotify, so it's liked on YouTube Music"; the Spotify search tries the bare title second.
- **Why Rename/Remove/Delete never showed:** "your playlists" was guessed as the owner name most Library playlists share, which is "Spotify" for anyone who follows Spotify's mixes. Now `ExtCard.mine` (new field, default false) is set by the extension from the account's username (`SpotifyPlaylist.ownerId`); the app uses it (`KilexSpotify.mine`), the old guess only for an older extension. Ownership is also learned when a playlist page opens, not only from the Library tab. Changing a Spotify playlist's cover is **not** built.
- **Owner tested 1.3 and it works** (their earlier failures were an old kxt). So in 1.4 Melo's spclient way stays **first**; the Web Player GraphQL calls are second, Web API third. Nothing that worked gets slower.
- **Queue:** the AutoPlay heading shows the logo of who filled it (`QueueVibe.source`, set in `Autoplay.kt`: Spotify radio or YouTube Music; no logo without an extension). Copy log says "Up next from Spotify radio: N songs".
- **Melo checked:** it does not send plays to Spotify; it keeps history on the phone and reads Spotify's `recently-played/v3`. Its queue is its own. Only Myspoti's hidden Web Player sends real plays and matches the queue.
- **Not verified on a phone** (no phone on adb). If something still fails, ask the owner for the player's Copy log right after the action.
- **Next asked by owner:** a switch to send listening history to Spotify (YouTube history always on). Plan: Myspoti's ListenSync (hidden Web Player playing the same track muted at lowest quality) — big, costs data and battery; explain to the owner before building.

## 2026-11-25 · Claude Code (Opus) · Spotify sync the Melo way, steps 1–3 + radio fix
- **Done:** commit `706ae34e` and the follow-up. Extension 1.3 (`SpotifyEdits.kt`, replaces `SpotifyWrites.kt`): likes, saves, playlist add/remove/rename/create/delete sent like Spotify's apps (collection/v2, Playlist4, 409 retry), Web API second, every refusal logged under `KilexSpotify`. Contract got removeFromPlaylist, renamePlaylist, createPlaylist, deletePlaylist, likedSongIds (all four places). App: `ExtensionLikes.kt` (heart first, newest tap wins, undo on refusal, offline queue); saved pages edited in place (no more `forgetPage` after an add/like); one heart for Spotify likes; own Spotify playlists get Rename/Delete/Remove in the existing menus (reorder hidden); New playlist form has YouTube Music / Spotify pills. Recommendations: "All" chip and autoplay use Spotify radio when chosen; vibe chips still published; fallbacks logged. Removed the hidden `copyLikes` setting (MusicHubTest's copy-likes test removed with it).
- **Not verified on a phone.** The big unknown: whether the web-player token (sp_dc sign-in) is accepted by `spclient` `collection/v2/write` and `playlist/v2/.../changes`. If not, the Web API route answers; `adb logcat -s KilexSpotify` shows which route failed and why.
- **Known limits:** a Spotify-liked song shows a full heart only once its YouTube match is saved on the phone. Reorder of Spotify playlists not built. Album "new playlist on Spotify" adds the album's songs; others add the one song or the picked songs.
- **Next:** owner tests APK + kxt 1.3. Then PLAN_MELO_WAY.md step 4 (cheap refresh on return after 10 min) and step 5 (live dealer updates).

## 2026-11-25 · Claude Code (Opus) · decision: Spotify likes and playlists the Melo way
- **Done:** D16 and PLAN_MELO_WAY.md (corrected by the owner: only the Spotify likes/playlists side comes from Melo; playback and sign-in stay as they are). PROMPT_FOR_NEW_AI.md added.
- **Next:** PLAN_MELO_WAY.md step 1. SpotifyWrites.kt (b2267f5d) is a stopgap to replace. Open question for the owner: how no-match songs play from Spotify.

## 2026-11-25 · Claude Code (Opus) · Spotify writes fixed, Melo studied
- **Done:** likes, saves and add-to-playlist now go to Spotify's Web API first (`extension-spotify/.../SpotifyWrites.kt`), GraphQL second; failures are logged under tag `KilexSpotify` (adb logcat). Extension 1.2. After a change, the playlist's open page updates at once and its saved copy is dropped (`ExtensionCalls.forgetPage`, `MainViewModel.syncExtensionLikedSongs`). Removed BitChord's donation links and contributor bots. Melo vs Myspoti playback compared (see DECISIONS D15).
- **Not verified on a phone.** If Spotify still refuses, read `adb logcat -s KilexSpotify` for the HTTP code.
- **Next:** owner tests APK + kxt 1.2; then decide on D15.

## 2026-11-25 · Claude Code (Opus) · repo + context handbook
- **Done:** private repo https://github.com/Baraka-kileo/kilex-music; local `kilex/main` tracks `origin/main`.
  Wrote `AGENTS.md`, `CLAUDE.md`, `GEMINI.md` and `docs/context/` (this system), plus
  `archive/USER_REQUESTS.md` (every past request, word for word). Removed rule warnings from
  `docs/KILEX_DESIGN.md`. Added small `AGENTS.md` guides in `app/`, `shared/`, `sharedUi/`, `extension-spotify/`.
- **Half-done:** repo clean-up — the list of files to remove was shown to the owner; nothing is
  deleted until they say yes.
- **Next:** the owner tests the APK from commit `bdc42dea` (`apk-test/kilex-spotify-sources.apk`) with `apk-test/spotify.kxt` (extension 1.1). Then `ROADMAP.md` → Next.

## 2026-11-25 · Claude Code (Opus) · no match, vibe chips, Spotify actions, Sources
- **Done:** commits `ae38e0fc`, `422c424c`, `bdc42dea`. No-match songs play (search again incl. videos,
  else open in Spotify). Queue vibe chips rebuild what's after the song (about 40 songs), also in
  mixes. Spotify like/save/add-to-playlist/radio through the extension (VERSION 1.1). Settings →
  Sources. Spotify playlists draw the first page first and Library playlists are read ahead. Home keeps
  its rows while refreshing. New sliding Explore/Radio switch.
- **Not verified on a phone.** `areEntitiesInLibrary` reply parsing (is a playlist saved?) is a best guess.
- **Known limits:** Spotify audio inside Kilex needs Myspoti's hidden web player (not ported). Editing
  Spotify playlists (rename, reorder, remove) not built.

## 2026-11-24 → 25 · Claude Code (Opus) · Kilex on BitChord, steps 1–n
- See `HISTORY.md` Part 3 and `git log` (about 40 Kilex commits from `810865bd`). Built the match cache,
  Myspoti readers, MusicHub, merged library, Home both/customise, the extension system, moods, song
  story, search tabs, logos, Explore/Radio switch.
