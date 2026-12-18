# How BitChord works

This explains BitChord's code (version 1.10, commit 2135620) in plain words: what
each part does, where it lives, and how the parts fit together. Paths are from the
repo root. `…/bitchord/` is short for `com/meth/music/`.

BitChord is by kushagrasinghx and contributors, GPL-3.0
(https://github.com/kushagrasinghx/BitChord).

---

## 1. The big picture

BitChord is a **YouTube Music player** written in **Kotlin** with **Jetpack Compose**
for the screens and **Media3 / ExoPlayer** for the sound.

Think of it as four layers, top to bottom:

```
 Screens (Compose)            Home, Search, Library, Player, Settings…
      │  shows state, sends taps
 MainViewModel                holds what's on screen, asks for data
      │
 Data layer                   YtMusicRepository → Innertube (YouTube Music's own API)
      │                       lyrics, canvas, Spotify, sources, downloads…
 Playback service             PlaybackService (ExoPlayer) → SourceResolver → the audio URL
```

There is **no dependency-injection library** (no Hilt/Koin). Shared things are plain
Kotlin `object`s (singletons) such as `YtMusicRepository`, `SpotifyLibrary`,
`AppSettings`, `Http`. Settings are kept in Android `SharedPreferences`, mostly as
JSON. Logins are kept encrypted (`auth/AuthStore.kt`, `auth/EncryptedPrefs.kt`).

---

## 2. The modules (folders)

| Folder | What it is | Size |
|---|---|---|
| `shared/` | Logic that doesn't need Android: YouTube Music API, lyrics, song matching, queue rules, Automix maths, data models | ~140 files |
| `sharedUi/` | Compose screens used by phone and desktop: Home, Search, Library, Explore, the whole **Now Playing** player | ~110 files |
| `app/` | The Android phone app: activity, view model, playback service, downloads, settings, sign-in, widgets | ~1,280 files |
| `tv/` | Android TV version, reusing the above | ~40 files |
| `wearos/` | Watch app (remote control / speaker) | ~16 files |
| `native/` | C++ audio analysis (beats, key, loudness) for Automix, plus FFmpeg pieces | — |
| `backend/` | Go server for **Listen Together** parties | — |
| `web/` | A separate web player + browser extension (React/TypeScript) | — |

Inside `shared/src/` there are source sets:
- `commonMain` — pure Kotlin (models like `Song`, Automix planning)
- `jvmSharedMain` — Kotlin that needs the JVM (network calls with OkHttp)
- `commonTest` / `jvmTest` — unit tests

---

## 3. How the app starts

1. **`app/…/bitchord/BitChordApplication.kt`** runs first. It sets up the shared
   singletons: stream hooks, the shared UI host (`AppUi.install`), the player platform.
2. **`MainActivity.kt`** (big, ~6,700 lines) is the only activity. It draws the whole
   app in Compose: the tab bar, the pages, the mini player and the full player.
3. **`ui/MainViewModel.kt`** (~3,800 lines) holds the state the screens show (Home
   feed, search results, the stack of open pages) and loads it from the data layer.
4. **`playback/PlaybackService.kt`** (~10,900 lines) is a Media3 service that keeps
   playing in the background and shows the media notification.
   `playback/PlayerConnection.kt` is how the screens talk to it.

---

## 4. Screens and navigation

**Tabs** (bottom floating glass bar, `ui/components/floatingtabbar/`):
Home · Explore · Library · Search.

| Screen | File | What it shows |
|---|---|---|
| Home | `sharedUi/…/ui/screens/HomeScreen.kt` | YouTube Music's Home rows ("shelves"), Top Picks, Mixes, Replay button |
| Explore | `sharedUi/…/ui/screens/ExploreScreen.kt` | Moods & genres as tinted cards |
| Library | `sharedUi/…/ui/screens/LibraryScreen.kt` + `app/…/ui/screens/LibraryPhoneParts.kt` | Saved playlists/albums/artists, Downloads, Local Music, file servers |
| Search | `sharedUi/…/ui/screens/SearchScreen.kt` | Results by type (songs, videos, albums, artists, playlists) |
| Album / playlist / artist page | `app/…/ui/screens/DetailScreen.kt` | One page type for all releases |
| History | `app/…/ui/screens/HistoryScreen.kt` | The account's listening history |
| Settings | `app/…/ui/screens/SettingsSheet.kt` | All settings, in grouped cards |
| Spotify library | `app/…/ui/screens/SpotifyLibraryScreen.kt` | Your Spotify playlists (entry point only) |

**Pages over tabs** (Settings, sub-pages) go through `ui/navigation/AppNavigator.kt`.
**Album/playlist/artist pages** are a stack (`_detailStack` in `MainViewModel`): opening
one pushes a `DetailPage`, going back pops it.

**The data that screens draw** is defined in
`shared/src/commonMain/…/data/model/Models.kt`:
- `Song` — one track (videoId, title, artist, cover, duration, album…)
- `HomeShelf` / `HomeFeed` — a Home row and the whole Home
- `DetailPage` — an album/playlist page
- `ArtistPage`, `LibraryPage`, `BrowseItem`, `SearchResult`…

This matters for Kilex: **if you can turn data into these models, the existing
screens draw it for free.**

---

## 5. Getting data from YouTube Music

- **`shared/…/data/innertube/Innertube.kt`** — a small client for *Innertube*, the
  private API YouTube Music's own website uses (`browse`, `search`, `next`, `player`).
- **`InnertubeParser.kt`** — turns its deeply nested JSON into the models above.
- **`shared/…/data/YtMusicRepository.kt`** — the friendly API the app calls:
  `home()`, `search()`, `radio(videoId)`, album/artist/playlist pages, like/dislike,
  library edits. Every call returns a `Result`, so screens can show real errors.
- **Signing in** with Google: `app/…/auth/YtMusicLoginScreen.kt` (in-app WebView),
  `AccountSessions.kt`, `SignedIn.kt`. Signed in, Home and Library are personal.

---

## 6. From a tap to sound

1. You tap a song. `MainViewModel` builds the queue and hands it to
   `PlayerConnection`, which sends it to `PlaybackService`.
2. Each queue item is a Media3 `MediaItem` whose address just names the song.
   The real audio URL is found **only when ExoPlayer is about to read it**: a
   `ResolvingDataSource.Resolver` in `PlaybackService.kt` asks for it then. This is
   why queues start fast — nothing is fetched until it's needed.
3. **`app/…/data/sources/SourceResolver.kt`** decides **where the audio comes from**:
   - YouTube (`YouTubeSource.kt`, using `shared/…/innertube/StreamResolver.kt`,
     `InnerTubeXResolver.kt`, `potoken/`)
   - or a higher-quality *source* the user added: an addon server (`AddonSource.kt`),
     a JS module (`ModuleSource.kt`), JioSaavn (`JioSaavnSource.kt`)
   - with a **fallback ladder**: if one fails, the next is tried
     (`PlaybackFallback.kt`, `youtubeFallback`).
4. To find the same song on another source it uses
   **`shared/…/data/sources/TrackMatcher.kt`** — the song matcher (see §8).
5. Audio is cached on disk (`playback/AudioCache.kt`) and read in chunks
   (`ChunkedDataSource.kt`). Quality limits differ for Wi-Fi and mobile data
   (`AppSettings`).

---

## 7. Queue, autoplay and history

- **Queue rules**: `shared/…/playback/QueueWindow.kt`, `QueueBuilder.kt`,
  `QueueSections.kt`; on the phone `playback/QueueCoordinator.kt`,
  `QueueShuffle.kt` (shuffle is an edit, not a mode), `QueueHistory.kt`.
- **Big playlists** are handled as a "bounded context": only a window of tracks is
  loaded at once (`BoundedContext*.kt`, `BoundedQueuePlanner.kt`).
- **Autoplay** (`playback/Autoplay.kt`): when the queue runs out, more songs come from
  YouTube Music's radio for the current song (`YtMusicRepository.radio`).
- **YouTube history**: each play is reported to YouTube Music the way its website
  does (`Innertube.playbackTracking`), so your YouTube history and recommendations
  learn.
- **Restore after restart**: `LastPlayed.kt`.

---

## 8. The song matcher (`TrackMatcher.kt`)

Decides whether a track on one service is **the same recording** on another.
It splits a title into three parts:
- **words** — the real title; must agree
- **versions** — remix, live, acoustic, sped up…; must agree **both ways**, so
  "Song (Live)" never matches "Song"
- **context** — "(From the film…)", "Official Audio"…; ignored except as a tie-break

Then artist and length are checked. It scores all candidates and picks the best.
It also builds the search queries (without the packaging words).

---

## 9. Spotify in BitChord today

BitChord already reads (only reads) Spotify:
- **Sign-in**: `app/…/auth/SpotifyLoginScreen.kt` stores the `sp_dc` session cookie;
  `data/canvas/SpotifyToken.kt` turns it into a web-player token.
- **Library**: `shared/…/data/spotify/SpotifyLibrary.kt` reads your playlists and
  Liked Songs through Spotify's web GraphQL API.
- **Import**: `SpotifyImporter.kt` reads a playlist link and matches each track to
  YouTube Music (`matchTrack`).
- **Opening a Spotify playlist** (`MainViewModel.openSpotifyPage`): rows appear
  straight away marked "matching…" (`sp:` prefix, `data/model/SpotifyMatch.kt`), then
  up to a few matches run in parallel and swap rows in place. No match → `sp-miss:`.
- **Canvas**: Spotify's looping cover videos (`data/canvas/SpotifyCanvas.kt`).

What it does **not** do yet: save matches, write to Spotify (like, playlist edit),
Spotify Home, Spotify artist pages, Spotify playback. Those are Kilex's steps.

---

## 10. The Now Playing player (`sharedUi/…/ui/player/`)

About 40 files, ~22,000 lines — the most polished part of the app.
- `NowPlayingScreen.kt`, `PlayerChrome.kt`, `PlayerControls.kt`, `PlayerDock.kt` —
  layout and buttons; `PlayerSheetMotion.kt` — the spring the sheet opens with
- `ArtworkMeshBackdrop.kt`, `MeshGradient.kt`, `PlayerFrost.kt` — colour and blur
  from the cover (`ui/theme/ArtworkPalette.kt`)
- `PlayerLyrics.kt`, `SyncedLyricsPanel.kt`, `LyricClock.kt` — word-synced lyrics
- `PlayerQueue.kt`, `QueueSwipeRow.kt` — the queue
- `AutoMix*.kt`, `MixViewPopup.kt` — Automix visuals
- `LandscapePlayer.kt`, `MusicVideoLayout.kt` — landscape and music videos
- `PlayerHost.kt` — what the player needs from the platform; the phone answers in
  `app/…/ui/player/AndroidPlayerHost.kt`

---

## 11. Features, one by one

| Feature | How it works | Where |
|---|---|---|
| **Lyrics** | Asks many providers (LRCLIB, Musixmatch, KuGou, BetterLyrics, Apple-style TTML…), picks the best timed one; word/syllable sync; translation | `shared/…/data/lyrics/` (29 files), `docs/LYRICS_TRANSLATION.md` |
| **Canvas** (moving covers) | Looks for a looping video for the track: Spotify Canvas, Apple motion art, Tidal, a community index; cached on disk | `app/…/data/canvas/`, `ui/player/CanvasArtworkPlayer.kt` |
| **Crossfade** | Two players play at once, one fading out, one in | `playback/CrossfadeController.kt` |
| **Automix** | Analyses beats, key and loudness (C++ in `native/analyzer`, an ONNX beat model) and plans DJ-style transitions | `shared/…/playback/smart/`, `app/…/playback/smart/` |
| **Audio effects** | Equaliser, loudness normalising, "spatial" widening, skip silence | `playback/EqualizerProcessor.kt`, `LoudnessProcessor.kt`, `SpatialAudioProcessor.kt` |
| **Bit-perfect / USB DAC** | Sends lossless audio to a USB DAC unchanged | `playback/audio/bitperfect/` |
| **Downloads** | Saves tracks with tags and cover; keeps downloaded playlists and Liked in sync | `app/…/download/` |
| **Local music & file servers** | Phone files, SMB and WebDAV shares | `data/LocalMediaRepository.kt`, `data/smb/`, `data/webdav/`, `data/remote/` |
| **Local playlists** | Playlists that stay on the phone | `data/OfflinePlaylists.kt`, `data/spotify/LocalPlaylistStore.kt` |
| **Stats & Replay** | Counts your listening on the phone; a yearly "Replay" story you can share | `data/stats/`, `ui/replay/` |
| **Backup** | Everything to one JSON file, optional Google Drive sync | `data/stats/Backup.kt`, `data/backup/` |
| **Listen Together** | A 6-letter code, up to 5 devices play in sync through the Go server | `data/listentogether/`, `playback/PartySync.kt`, `backend/` |
| **Discord & scrobbling** | Shows what you play on Discord; scrobbles to Last.fm/ListenBrainz | `data/discord/`, `data/presence/`, `data/scrobbling/` |
| **Cast** | Chromecast / the watch as a speaker | `playback/cast/` |
| **Widgets & tile** | Home-screen widgets and a Quick Settings tile | `app/…/widget/` |
| **Watch** | The watch app rides inside the phone APK | `app/…/wear/`, `wearos/` |
| **Updates** | Checks GitHub Releases on launch | `data/AppUpdateChecker.kt` |
| **App icons** | Choose a launcher icon | `AppIcon.kt` |

---

## 12. Building and testing

- Fast APK: `./gradlew.bat :app:assembleDevDebug -Pbitchord.bundleWear=false`
  (the `dev` flavour installs as "Meth" next to the real app; the flag skips
  the watch build). Output: `app/build/outputs/apk/dev/debug/`.
- Tests: `./gradlew.bat :shared:jvmTest` (shared logic) and
  `:app:testDevDebugUnitTest` (phone app).
- Version numbers come from the root `build.gradle.kts` (`bitchordVersionName`).

---

## 13. Where Kilex plugs in

| Kilex step | Hooks into |
|---|---|
| 1. Song identity + saved matches | `TrackMatcher`, `SpotifyImporter.matchTrack`, `openSpotifyPage` |
| 2. Spotify sign-in and data from Kilex | `SpotifyLoginScreen`, `SpotifyToken`, `SpotifyLibrary` |
| 3. Shared library | `LibraryScreen` / `LibraryPhoneParts`, `LibraryPage` model |
| 4. Spotify Home, Both, Customise Home | `HomeScreen`, `HomeShelf` / `HomeFeed` models |
| 5. Search, artist pages | `SearchScreen`, `DetailScreen`, `ArtistPage` |
| 6. Up next + Spotify playback fallback | `Autoplay`, `SourceResolver` (a new `MusicSource`) |
| 7. Like / playlist / not interested | `LikeState`, `YtMusicRepository`, song menu |
| 8. History | `ListeningStats`, `Innertube.playbackTracking`, Kilex `ListenSync` |

See `docs/KILEX_DESIGN.md` for the plan.
