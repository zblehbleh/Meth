# Architecture — how Kilex Music is built

Paths are from the repo root. `…/bitchord/` means `com/meth/music/`. For BitChord's own code
explained in depth (start-up, navigation, Innertube, playback, matcher, player), read
`docs/HOW_BITCHORD_WORKS.md`. This file covers the whole repo and everything Kilex added.

## 1. The stack

- Kotlin, Jetpack Compose (Material 3), Kotlin Multiplatform for `shared` and `sharedUi`.
- Media3 / ExoPlayer for sound. YouTube audio comes from BitChord's own source resolver.
- No dependency-injection library. Shared things are Kotlin `object`s (`YtMusicRepository`,
  `AppSettings`, `ExtensionHost`, `Hub`…). Settings are in `SharedPreferences`. Logins are kept encrypted.
- Package name in code is still `com.meth.music`. The `dev` flavour (what we build) installs as
  `com.meth.music.dev` and is still labelled "Meth" on the phone; renaming it to Kilex Music
  with its own logo is on the roadmap. `prod` is `com.meth.music`. ABI splits: the phone APK is `arm64-v8a`.

## 2. Modules

| Folder | What it is | Kilex touches it? |
|---|---|---|
| `shared/` | Logic without Android: YouTube Music API (`YtMusicRepository`, `innertube/`), lyrics, matcher, queue rules, Automix, models. Source sets: `commonMain`, `jvmSharedMain`, `androidMain`, tests in `commonTest`/`jvmTest` | Yes: `extension/`, `data/hub/`, `data/model/Provider.kt`, `data/settings/SourceSettings.kt`, `data/spotify/`, `data/genius/`, `playback/QueueVibe.kt` |
| `sharedUi/` | Compose screens shared by phone, TV and desktop: Home, Search, Library, Explore, Mixes, the Now Playing player | Yes: Kilex screens and components (see §6) |
| `app/` | The Android phone app: `MainActivity`, `MainViewModel`, `PlaybackService`, downloads, settings, sign-in, widgets | Yes: extension host, Sources settings, Spotify actions |
| `extension-spotify/` | **The Spotify extension.** Builds `spotify.kxt`. Has all the Spotify code | Kilex only |
| `tv/` | Android TV app reusing `shared` + `sharedUi`. Keep it | No |
| `wearos/` | Watch app (remote / speaker). Keep it. Built with `-Pbitchord.bundleWear=false` to skip bundling | No |
| `native/` | C++ audio analysis (beats, key, loudness) for Automix, FFmpeg, ONNX runtime | No |
| `backend/` | Go server for Listen Together parties (deployed by `.github/workflows/deploy-backend.yml`) | No |
| `web/` | BitChord's web player + browser extension (React/TypeScript, pnpm) | No |
| `.github/` | BitChord's CI workflows | No |

## 3. How the layers fit

```
 Screens (sharedUi + app)       BitChord's screens; Kilex adds rows, chips, badges, switches
      │ state + taps
 MainViewModel (app)            what is on screen; asks the hub and the repositories
      │
 MusicHub (shared) via Hub      reads SourceSettings and decides who answers / where an action goes
      ├── YouTube Music side    YtMusicRepository (BitChord, unchanged in spirit)
      └── Extension side        ExtensionHost → ExtensionCalls → ExtensionService (from spotify.kxt)
      │
 Song identity + match cache    SpotifyImporter + SpotifyMatchCache: Spotify track → YouTube video
      │
 Playback (app)                 PlaybackService (ExoPlayer) + SourceResolver; Autoplay for "up next"
```

Three ideas keep this simple:
1. **Every item knows its source.** `Provider` = `YOUTUBE_MUSIC`, `EXTENSION`, `DEVICE`. It is on
   `Song`, `HomeShelf`, `ShelfItem`, pages. Badges show it. Actions use it to know where to write.
   The app never says "Spotify" in code. The extension's own name is carried as `sourceName`.
2. **Each source says what it can do** (`Capability`: LIKE, DISLIKE, EDIT_PLAYLISTS, RADIO,
   HOME_FEED…). A button shows only when its source can do it. No `if (spotify)` in screens.
3. **Extension content is drawn by existing screens.** The extension returns simple cards, rows,
   songs and pages (`ExtCard`, `ExtRow`, `ExtSong`, `ExtPage`). `ExtensionContent.kt` turns them
   into BitChord's models.

## 4. The extension system

| Piece | File | Job |
|---|---|---|
| Contract | `shared/src/commonMain/kotlin/…/bitchord/extension/ExtensionApi.kt` | `ExtensionService` interface, `ExtensionFeature` (HOME, LIBRARY, PAGES, MOODS, SEARCH, EDIT, RADIO), data classes. `EXTENSION_API_VERSION` |
| Mapping | `shared/…/extension/ExtensionContent.kt`, `ExtRef.kt` | Ext types → BitChord models; refs that point back to an extension item |
| File format | `app/…/extension/ExtensionFiles.kt` | `.kxt` = zip of `extension.json` + `classes*.dex` + `signature`. Refused unless signed by our key |
| Host | `app/…/extension/ExtensionHost.kt` | Loads installed extensions at start, `serving(feature)`, add/remove, status. `waiting()` proxy lets calls wait for start-up — **must forward every method** |
| Calls | `app/…/extension/ExtensionCalls.kt` | Every call off the main thread with a time limit. `editor()`, `like`, `liked`, `likedSongIds`, `save`, `addToPlaylist`, `removeFromPlaylist`, `renamePlaylist`, `createPlaylist`, `deletePlaylist`, `radio`. Edits use `EDIT_TIMEOUT_MS` |
| Spotify helpers | `app/…/extension/KilexSpotify.kt` | Find a song's Spotify id, like, playlist add/remove/rename/create/delete, which playlists you own, radio, playlists for the picker |
| Extension likes | `app/…/extension/ExtensionLikes.kt` | Liked ids kept on the phone; heart first, newest tap wins, undo on refusal, offline queue sent on reconnect |
| Spotify edits | `extension-spotify/…/SpotifyEdits.kt` | collection/v2 and Playlist4 requests (Melo's), Web API second, logs under `KilexSpotify` |
| Spotify people | `extension-spotify/…/SpotifyPeople.kt` | artist page data, play counts, profiles, followers/following, follow, block, radio, links |
| Releases and updates | `app/…/data/MethReleases.kt`, `app/…/extension/ExtensionUpdater.kt`, `app/…/data/AppUpdateChecker.kt` | newest METH release; daily extension auto-update; app update dialog |
| Listen mirror | `extension-spotify/…/mirror/` (Myspoti engine, `SilentPlayer`, `SpotifyMirror`), `app/…/extension/ListenMirror.kt` | sends METH's listens to Spotify history through a silent Connect device |
| Service artist extras | `app/…/ui/screens/ServiceArtistExtras.kt` | Spotify badges, Liked songs card, play count line, profile Follow/Block |
| Screen | `app/…/ui/screens/ExtensionsScreen.kt` | Settings → Extensions: add a .kxt, see status, remove |
| The extension | `extension-spotify/src/main/kotlin/app/kilex/extension/spotify/` | `SpotifyExtension.kt` (implements the contract, `VERSION`), `SpotifyGql.kt` (GraphQL with BitChord's sp_dc token), `SpotifyRows.kt` |
| Myspoti code inside it | `extension-spotify/src/main/kotlin/app/myspoti/` | Spotify readers from Myspoti (GPL-3.0): `api/`, `spotify/`, `spotify/gql/BundledGqlOps.kt`, `api/sync/ListenSync.kt` |

**Signing.** `build.gradle.kts` makes `extension-signing.key` once per machine (gitignored). The app
gets the public half as `BuildConfig.EXTENSION_PUBLIC_KEY`. The extension build signs with the
private half. If the key file is lost, a new one is made: then the app and the kxt must both be
rebuilt, and old kxt files stop loading.

**Sign-in.** The extension uses the Spotify session (sp_dc cookie) that BitChord's Settings →
Accounts already keeps. The owner pastes it. The extension adds no sign-in of its own.

**Adding a feature to the extension:** add the method (with a default) to `ExtensionService`;
implement it in `SpotifyExtension`; add it to `ExtensionCalls`; forward it in the `waiting()` proxy;
add an `ExtensionFeature` if screens need to know; bump `VERSION` + `extensionVersion`; rebuild both.

## 5. Sources and routing

- `shared/…/data/settings/SourceSettings.kt`: `mainAccount`, `copyLikes`, `home` (EXTENSIONS /
  YOUTUBE_MUSIC / **BOTH**), `upNext` (EXTENSION / **YOUTUBE_MUSIC** / MAIN_ACCOUNT), `likesTo`
  (**YOUTUBE_MUSIC** / EXTENSION / BOTH), `searchStart` (**YOUTUBE_MUSIC** / EXTENSION / LIBRARY),
  `browseOnExtension` (Explore/Radio start on Spotify), `playFrom` (**YOUTUBE** / EXTENSION), `sendListens`.
- Stored by `app/…/data/settings/AppSettings.kt` under keys `kilex_sources_*`
  (`kilex_sources_likes_to`, `kilex_sources_search_start`, `kilex_sources_browse_extension`,
  `kilex_sources_up_next_2`…).
- Shown in `app/…/ui/screens/KilexSourcesSettings.kt` (Settings → Sources), inside `SettingsSheet.kt`.
- Settings main page: `ui/screens/SettingsHome.kt` (groups and live summaries); pages are `SettingsCategory` in `SettingsSheet.kt`. Paste button and link clean-up: `ui/components/LinkPaste.kt`.
- Settings look: shared parts (cards, wells, `TilePicker`, `StepSlider`, dashed divider) in `ui/screens/SettingsParts.kt`; page drawings, main page cards and tile art in `ui/screens/SettingsHeroes.kt`. The key toggle is `ui/components/IosSwitch.kt`.
- Settings accent: `ui/theme/MethAccent.kt` (choices, `MethAccentTheme`, `NowPlayingArt` set by PlaybackService). Bottom-sheet frame and list tiles: `ui/components/SheetFrame.kt`. Search jump and flash: `ui/screens/SettingsJump.kt`. Sliding icon switch: `ui/components/SlidingIconSwitch.kt`.
- METH (2026-11-26): `shared/…/data/spotify/SpotifyLink.kt` reads a Spotify link typed in Search (opened by `MainViewModel.openSpotifyLink`). `app/…/playback/SponsorBlock.kt` skips sponsor parts of video versions (called from `PlaybackService.onMediaItemTransition`). Removed: `AddonAuth.kt` (add-on phone check), `data/presence/` (who's-online ping), `JioSaavnSource.kt` and `data/jiosaavn/`.
- METH batch 2: `app/…/ui/library/MethNewButton.kt` (New sheet), `app/…/ui/components/BottomChrome.kt` (bars' height for floating buttons), `app/…/ui/dj/KilexDjTopButton.kt` (red DJ button, `kilexDjPlace`), `playDjMix` in `KilexDjCard.kt` (the one way to start a DJ mix), `shared/…/data/spotify/CsvPlaylist.kt` (CSV import), `HomeMood.inOrder` (chip order), `Innertube.collaborationInvite`, extension contract `invite(InviteKind, name)` (extension 1.5, `SpotifyEdits.sharedPlaylistInvite` / `blendInvite`), `SourceMarks`/`rowSources` in `SourceBadge.kt` (logos by row titles).
- Meth batch 3: package `com.meth.music` (was `com.music.bitchord`). `app/…/dj/CustomMix.kt` + `app/…/ui/library/MixBuilder.kt` (Mix builder), `TasteMatchPage` and `shareInviteLink` in `MethNewButton.kt`, `sharedUi/…/ui/screens/RadioCustomise.kt` (+ `app/…/ui/radio/MethRadioPrefs.kt`), `app/…/data/comments/SongComments.kt` + `sharedUi/…/ui/player/PlayerTalk.kt` and `SongTalkModels.kt` (comments and moments, via `PlayerHost.songTalk/talkPage`), `SourceRegistry.pickQuality`.
- Meth batch 5: `app/…/ui/library/CoverImage.kt` (picture → Spotify cover), contract `setPlaylistCover` (extension 1.9), `MainViewModel.removeLibraryItems` / `coverSetter` / `extensionRows`, `PlayerPopups` in `PlayerControls.kt`, `MomentsList` in `PlayerTalk.kt`, `EditOrderSheet` in `KilexLibrary.kt`.
- Lossless: `data/sources/MonochromeSource.kt` (`SourceKind.MONOCHROME`), `ui/screens/LosslessCard.kt`.
- Speed & pitch: `playback/SongSound.kt`, `playback/audio/ReverbProcessor.kt` (in `DspChain`), `ui/components/SongSoundPanel.kt`.
- Look-ahead for add-on copies: `playback/DirectSourceGate.kt` (`scout`, answers cache).
- Play from: `playback/PlayFrom.kt`, `ui/components/PlayFromSheet.kt`, `PlaybackService.playFromSource`, `SourceResolver.streamFrom`.
- Monochrome page: `ui/screens/MonochromePage.kt` (opened from `LosslessCard.kt`).
- Sing: `playback/SingMode.kt`, `playback/audio/VocalProcessor.kt` (first stage of `DspChain`), `ui/components/SingSheet.kt` (hosted by `SongSoundSheetHost`).
- Song menu extras: `ui/components/CoverArtSaver.kt`, `ui/components/ArtistMoreButton.kt`.
- Menus: `ui/components/MethSheet.kt` (shared sheet parts, `MethSheetOverlay` in place, `MethSheetDialog` in a window), `SongActionsMenu.kt` (QUICK popup and FULL sheet), `BrowseActionsMenu.kt`, `ArtistMoreButton.kt`, `PlaylistPickerSheet.kt`. Hosts in MainActivity: `songMenuBody(song, quick)` and `browseMenuBody(target, quick)`. `ui/player/SongStoryRequest.kt` opens the story from a menu. Shared sheet parts in sharedUi `ui/components`: `MethSheetColors.kt`, `MethModalSheet.kt`, `MethAlertDialog.kt`, `MethDropdownMenu.kt`. Customise Home sheet: `CustomiseHomeSheetHost` in `ui/screens/CustomiseHomeScreen.kt`. Blocks-app plan (not built): `docs/blocks-app/ARCHITECTURE.md`.
- Discord card: `data/discord/PresenceSettings.kt`, `PresencePictures.kt`, `GifEncoder.kt`, `DiscordRPC.kt`; page `ui/screens/DiscordScreen.kt` + `DiscordCustomize.kt`.
- Don't play this artist: `AppSettings.blockedArtists`, `PlaybackService.skipBlockedArtist`, `Song.byBlockedArtist` in `Autoplay.kt`.
- Playlist suggestions: `ui/screens/PlaylistSuggest.kt`, `MainViewModel.loadSuggestions`, `ExtensionService.playlistSuggestions` (Spotify `SpotifyEdits.suggestions`). Edit details: `EditDetailsForm` in `PlaylistPickerSheet.kt`.
- Podcasts: `CardKind.SHOW` + `ExtensionService.audioUrl`; `shared/…/extension/ExtensionAudio.kt` (episode song ids); `bitchord://extension?m=` resolved in `PlaybackService`; `extension-spotify/…/SpotifyPodcasts.kt`.
- Welcome (first start): `app/…/ui/onboarding/OnboardingScreen.kt` (the 8 pages, shown while `AppSettings.onboardingComplete` is false, hosted at the "Welcome" spot in `MainActivity`), `WelcomeArt.kt` (logo drawn from `ic_logo`'s own paths, beat, rings, confetti, grain, taps), `WelcomeVideo.kt` (silent looping clips, own small ExoPlayer, never the music player). Clips: `res/raw/meth_welcome_bg.mp4` (six Mixkit clips cross-faded, 3.2 s each), `meth_welcome_home/lyrics/story.mp4` (the owner's screen recordings). The name is `ListenTogether` nickname (one name setting).
- `shared/…/data/hub/MusicHub.kt` answers: `homeProviders()`, `upNextProvider()`,
  `playbackOrder(song)`, `likeTargets`, `followTargets`, `notInterestedTargets`,
  `canAddToPlaylist`, `historyTargets`, `shows(provider, capability)`. `app/…/data/hub/Hub.kt` holds the live instance.
- Tests: `shared/src/commonTest/…/data/hub/MusicHubTest.kt`.

## 6. Kilex features by layer (where the code is)

| Area | Files |
|---|---|
| Home: Both / YouTube / Spotify, customise rows | `shared/…/data/hub/HomeLayout.kt` (`HomeLayout`, `HomeMix`), `HomeExtras.kt`, `app/…/ui/screens/CustomiseHomeScreen.kt`, `sharedUi/…/ui/screens/HomeScreen.kt`, `KilexShelves.kt` |
| Home opens instantly | `app/…/ui/HomeDisk.kt` (last Home saved per account), `MainViewModel` keeps the old rows on screen while refreshing (`homeShownIdentity`) |
| Moods (chips with pictures, Speed dial kept) | `shared/…/data/hub/MoodMerge.kt`, `sharedUi/…/ui/screens/KilexHomeMoods.kt` |
| Library: one list, kind chips, source pill, grid switch | `shared/…/data/hub/LibraryMerge.kt`, `sharedUi/…/ui/screens/KilexLibrary.kt`, `LibraryScreen.kt`, `app/…/ui/screens/LibraryPhoneParts.kt` |
| Spotify playlists from cache, read ahead | `shared/…/data/spotify/SpotifyLibrary.kt` (parallel pages), `MainViewModel.prefetchExtensionPages` |
| Spotify → YouTube matching | `shared/…/data/spotify/SpotifyImporter.kt` (search incl. videos, `looseMatch`), `SpotifyMatchCache.kt` (saved matches; misses retried after 1 day, `MISS_VERSION`) |
| No match → Spotify app | `MainActivity.kt` (`playFrom`, `kilexMatchNow`, `kilexOpenInSpotify`), dimmed rows in `sharedUi/…/components/Common.kt` |
| Search tabs (YouTube Music · Spotify · Library) | `sharedUi/…/ui/screens/SearchScreen.kt` |
| Explore / Radio service switch | `sharedUi/…/ui/components/ServiceSwitch.kt`, `ExploreScreen.kt`, `MixesScreen.kt` |
| Source logos | `sharedUi/…/ui/components/SourceBadge.kt` (`SourceMark`) |
| Queue vibe chips (Familiar, Discover…) | `shared/…/playback/QueueVibe.kt`, `sharedUi/…/ui/player/QueueVibeChips.kt`, `app/…/playback/Autoplay.kt` (`loadVibeStation`, `VIBE_STATION_SIZE`), `PlaybackService.kt` (`applyQueueVibe`) |
| Spotify like / save / add to playlist / radio | `KilexSpotify.kt`, `ExtensionCalls.kt`, `MainViewModel` (`toggleLike`, `toggleLibrary`, `addToExtensionPlaylists`), `app/…/ui/components/PlaylistPickerSheet.kt` |
| Song story (title opens related, credits, Genius) | `sharedUi/…/ui/player/SongStory.kt`, `shared/…/data/genius/GeniusMeaning.kt`, `YtMusicRepository.related` |
| Half-height player sheets | `sharedUi/…/ui/player/PlayerSheet.kt` |
| Canvas user agent | `shared/src/androidMain/…/data/canvas/CanvasUserAgent.kt` |
| Kilex DJ (Home card, mixes, Gemini key, skip memory) | `shared/…/data/dj/DjPicker.kt` (rules, prompt, answer check; tested), `app/…/dj/KilexDj.kt` (collects and makes a mix), `Gemini.kt`, `DjKey.kt`, `DjMemory.kt`, `app/…/ui/dj/KilexDjCard.kt`; skips fed from `ListeningRecorder` |
| Strings | `app/src/main/res/values/kilex_strings.xml`, `sharedUi/src/commonMain/composeResources/values/strings.xml` |

## 7. Things that bite

- `MainActivity.kt` `BitChordApp` is at the 64 KB method limit. New code goes in separate composables.
- The `waiting()` proxy in `ExtensionHost` must forward every `ExtensionService` method.
- `MusicHub` defaults are tested. Change the test with the default.
- Android XML needs `\'` for apostrophes.
- Files have CRLF line endings in places. Scripted edits must keep them.
- The extension is `compileOnly` against the app. It runs on the app's copy of shared code and
  Kotlin, so a change to shared models the extension uses means rebuilding the kxt.
- `apk-test/` is local only (gitignored) and can grow to gigabytes. Only the latest APK matters.

## 8. Tests

- `./gradlew.bat :shared:jvmTest :sharedUi:jvmTest` (fast, part of the normal build).
- `:extension-spotify:testDebugUnitTest` for the extension's parsers (tests in `extension-spotify/src/test/`).
- App unit tests: `app/src/test/…` (for example `QueueBuilderTest`).
- METH (2026-11-27): `app/…/playback/AiSing.kt` (AI Sing voice maps, fed by `PlaybackService.onMediaItemTransition`), AI engine in `playback/audio/VocalProcessor.kt`; `app/…/dj/LivingMixes.kt` (daily rebuild of saved Mixes, started from `MainViewModel` init).
- METH (2026-11-27): `app/…/dj/YouTubeMix.kt` builds and saves YouTube Music radio-builder mixes; `app/…/ui/ExtensionExploreStore.kt` keeps Spotify's Explore on the phone.

- `app/.../playback/UserTransitions.kt` — Edit AutoMix: the listener's transition per song pair (curves, effects, DJ presets); applied in `CrossfadeController.considerSmartTransition`.
- `app/.../playback/TransitionFx.kt` — the six Mix It effects, inside each sink's `TransitionFilterProcessor`.
- `app/.../ui/automix/AutoMixPages.kt` — AutoMix page (coming mixes) and Transition editor, opened from the player menu.
- `app/.../playback/PlayerConnection.kt` `UpNext` — the queue for screens not handed the player state.
- `app/.../ui/screens/SettingsParts.kt` `MeterSlider` — the one slider of every Settings page.
- `app/.../extension/LocalSpotifyMatch.kt` — a local file's Spotify song picked by hand; read by `ListenMirror`, `CanvasRepository`, the lyrics lookup.
- `app/.../ui/components/SavedIn.kt` — which playlists hold a song (Save to playlist's "Saved in").
- `app/.../ui/automix/MixPlaylist.kt` — Mix this playlist page and `MixOrders` (mix order per playlist).
- `app/.../playback/UserTransitions.kt` `waveWanted`/`waves` — whole-song waves for the editor, decoded in `PlaybackService` by `TrackAnalyzer.songWaveform`.
- `app/.../ui/HomeSignIn.kt` — the Home sign-in card's ✕.
