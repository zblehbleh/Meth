# Kilex Music on BitChord — design

Kilex Music is BitChord (GPL-3.0, https://github.com/kushagrasinghx/BitChord) with
the Spotify side of Kilex Music / Myspoti (GPL-3.0, https://github.com/kota-zo/myspoti)
wired in underneath. The whole app stays GPL-3.0.

## Rule number one: reuse, don't redesign

- BitChord's screens, theme, player (Canvas, lyrics, automix), YouTube Music Home,
  artist/album pages and APIs stay as they are. We wire Spotify data **into** them.
- Spotify data is turned into BitChord's own models (`Song`, `HomeShelf`,
  `DetailPage`, `ArtistPage`), so the existing screens draw it with no new screen.
- New UI only where Spotify needs a look BitChord has no shelf for (for example
  Spotify's Home tiles), built from BitChord's existing components and theme,
  following how Kilex lays out its Spotify Home.
- Spotify logic comes from Kilex (`api-spotify`): sign-in with a pasted sp_dc,
  Home feed, artist, library, likes, follow, radio, podcasts, listen sync.

## Architecture

> **Update: Spotify is an extension file.** The app has no Spotify code of its own. Spotify
> lives in one signed file, `spotify.kxt` (built by `:extension-spotify:packageExtension`),
> that the listener adds in **Settings → Extensions**. The app checks its signature against
> the key in `extension-signing.key` (gitignored; the app carries the public half) and loads
> its code beside its own (`ExtensionFiles`, `ExtensionHost`). The extension reuses the
> Spotify sign-in already in Settings → Accounts. Contract: `ExtensionApi.kt`. Without an
> extension the app is plain BitChord-plus.
>
> **Speed rules:** remembered extensions + their last Home rows show instantly; every call
> runs off the main thread with a time limit (`ExtensionCalls`); long playlists come in
> slices of 300. YouTube Music never waits for an extension.
>
> The diagram below is the original plan; the "Spotify side" box is now the extension.


```
 Screens        BitChord's screens, unchanged
                + "Spotify-only" sections that appear only on Spotify pages
      │
 MainViewModel  asks the hub, never a service directly
      │
 MusicHub       (new) reads the Sources settings and picks who answers:
      ├── YouTube side  = BitChord's YtMusicRepository, as it is
      └── Spotify side  = Kilex's `api` + `api-spotify` modules, copied in whole,
                          plus a small mapper: Kilex models → BitChord models
      │
 Song identity  (new) one song = Spotify id + YouTube id + ISRC + version,
 + match cache  saved on the phone
      │
 Playback       BitChord's PlaybackService + SourceResolver
                + SpotifySource (new MusicSource) for songs YouTube lacks
```

Three ideas keep this simple:

1. **Every item knows its source.** `Song`, `HomeShelf`, `DetailPage`, `ArtistPage`
   get a `source` field (Spotify / YouTube Music / phone). Screens use it to show the
   small source badge, and actions use it to know where to write.
2. **Each source says what it can do** (capabilities): can like, can dislike, has
   Blend, has friend activity, has podcasts… A button or section shows only when its
   source can do it. No `if (spotify)` scattered through the screens.
3. **Spotify-only content is extra sections, not new screens.** A page model carries
   a list of `extras`; the Spotify mapper fills it; the existing page draws the normal
   parts as today and each extra with a small new section composable in BitChord's
   style.

### Spotify-only things to wire in (from Kilex)

| Where | Spotify-only content |
|---|---|
| Artist page | Popular songs **including ones not on YouTube Music**, monthly listeners, bio, popular releases, "Appears on", "Fans also like", artist's banner, Canvas |
| Song menu | Credits, Spotify radio, "Exclude from your taste profile", "Don't play this artist" |
| Home | Made for you / daylists / mixes, Recently played, What's new, the top tile grid |
| Library | Folders, pinned items, Blends, collaborative playlists |
| Social | Friend activity, profiles, follow people |
| Together | Spotify Jam (next to BitChord's Listen Together) |
| Podcasts | Shows, episodes, audiobooks, saved episodes |
| Devices | Spotify Connect: play on / take over from other Spotify devices |

**A Spotify song that isn't on YouTube Music** is still shown everywhere, marked
"Spotify". It plays through `SpotifySource`; until that exists (step 6) it is
marked "not playable yet" instead of being hidden.

## What already exists and gets reused

| Need | Already in BitChord | Already in Kilex |
|---|---|---|
| Spotify → YouTube song matching | `TrackMatcher` (strong, keeps live/remix apart) | `MatchStore` (saves matches on the phone) |
| Reading Spotify playlists, liked songs | `SpotifyLibrary` (fast, rows appear first, matches fill in) | `SpotifyLibrary` (more: write, follow) |
| Playing audio | YouTube player, `SourceResolver` + `MusicSource` plug-ins with fallback | Spotify web player host |
| YouTube Music history | Sent on every play (`playbackTracking`) | — |
| Spotify history | — | `ListenSync` |
| Not interested | YouTube Music dislike | `HiddenSongs` (local list) |
| Spotify Home look | — | Classic Home (header, tiles, cards) |
| Podcasts | Some YouTube Music podcast support | Spotify shows, episodes |

## The settings (Settings → Sources)

> The live list and today's defaults are in `docs/context/ARCHITECTURE.md` §5. This table is the first plan.

Defaults in **bold**.

| Setting | Choices | What it controls |
|---|---|---|
| Main account | **Spotify** / YouTube Music | Where likes, follows and "not interested" go; which artist page opens first |
| Copy likes to the other account | On / **Off** | Also like/follow there when the song exists there |
| Home | Spotify / YouTube Music / **Both** | Which Home you see |
| Up next (autoplay) | Spotify / YouTube Music / **Main account** | Who picks songs when the queue runs out |
| Play from | **YouTube (BitChord's player)** / Spotify | The sound source. YouTube is the default; Spotify is used anyway when YouTube has no match or fails |
| Send listens to Spotify | **On** / Off | Spotify history and recommendations learn from what you play |

The library is always shared, whatever the main account is.

## How each part works

### Song identity + match cache (step 1)
- A song can carry both a Spotify id and a YouTube video id.
- BitChord's `TrackMatcher` decides a match. Its "just take the first search
  result" fallback is removed for Spotify matches, so a live version, a cover or a
  remix never plays in place of the original.
- Matches are saved on the phone (like Kilex's `MatchStore`): a playlist opened a
  second time fills in at once with no searching. "No match" is saved too, and is
  tried again after a few days.
- The Spotify playlist page keeps BitChord's flow (rows first, matches fill in);
  cached rows just arrive already filled.

### Library
- BitChord's library screen, with Spotify playlists, Spotify liked songs, YouTube
  Music and local playlists side by side, each with a small source badge.
- **One list**, not rows: every playlist, album, artist and download down the page,
  with kind chips (Playlists · Albums · Artists · …), a source pill (All · Spotify ·
  YouTube Music · On this phone, only when there are two), sort (Recents / A–Z / Z–A)
  and a list/grid switch. No "Show all" pages. (`KilexLibrary.kt`)
- Each account keeps its own Liked Songs; the merged card was dropped (it confused).
- BitChord's own "Spotify" folder row hides while an extension fills the Library,
  so Spotify playlists show once.

### Home
- **YouTube Music Home**: BitChord's, unchanged.
- **Spotify Home**: Spotify's sections (Made for you, Recently played, mixes, the
  top tiles), drawn with BitChord's shelves and theme. Where Spotify has a layout
  BitChord lacks (the tile grid), it is added as a new shelf layout.
- **Both**: the two shown as one Home, each section labelled with its source.
- **Customise Home** (new, works on every Home): drag rows to reorder, hide rows
  you don't want, show them again. Saved on the phone.

### Search
- One search box. Songs, artists, albums, playlists **and podcasts** from both
  services, each with a badge. The main account's results come first.

### Artist / album pages
- BitChord's pages. A Spotify artist is mapped into `ArtistPage` (banner, monthly
  listeners, popular songs, releases). A **Spotify | YouTube Music** switch at the
  top flips to the other service's page.

### Playing
1. YouTube match → BitChord's player, as today (Canvas, lyrics, automix all stay).
2. No match or YouTube fails → Spotify plays it, through Kilex's Spotify player
   added as one more `MusicSource` fallback.
3. "Play from: Spotify" in Settings makes Spotify first and YouTube the fallback.

### Up next
- The chosen source's radio for the current song. Spotify picks go through the
  match cache to YouTube audio. Hidden songs are skipped.

### Actions
| Action | Goes to |
|---|---|
| Like / follow | Main account (+ the other if "copy likes" is on) |
| Add to playlist | The playlist's own service. A Spotify playlist needs the song's Spotify id; if there is none: "This song isn't on Spotify" |
| Not interested | Hidden everywhere (local list) + a dislike on YouTube Music when YouTube Music suggested it |
| New playlist | Asks: Spotify, YouTube Music or this phone |

### History
- One local history for the whole app.
- YouTube Music: as BitChord does now.
- Spotify, the low-battery way: Kilex's `ListenSync` plays the track along in
  Spotify's player at the lowest quality, muted. To keep battery use low:
  - one hidden player for the whole app, started only when needed and closed
    when playback stops;
  - it plays along only until Spotify has counted the listen (around 30 seconds),
    then stops, instead of the whole song;
  - songs you skip quickly are not sent;
  - it is not run at all when the song already played through Spotify.
  Spotify can see these as plays from a web player; if it ever treats them as
  unusual, the switch turns it off.

### Mood Home

- **Mood chips** come from YouTube Music's own Home (`chipCloudRenderer`). Choosing one asks `FEmusic_home` again with its params; the whole page becomes that mood, with its picture (`background`) behind the top. A mood's Home is kept 10 minutes; "all" is instant because the main Home is never let go. `HomeMood.provider` is generic so an extension can offer moods later.
- **Speed dial** (`HomeExtras.speedDial`): pinned playlists first, then the Library of every service, as a tile grid. YouTube's own Speed dial (a stacked carousel) wins when the feed has one.
- **Quick picks** (`HomeExtras.quickPicks`): one radio request from the newest play, without Recents' songs, made after Home is on screen. Skipped when YouTube sends its own.
- **Customise Home → On Home**: switches for mood chips, mood pictures, Top Picks, Find your mood and videos (the same settings Settings has). Speed dial and Quick picks are rows, so they move and hide like any other.

### Song story

- Tapping the player's title (it now has an arrow) opens the song's story over the player: song, plays, likes, Start radio / Album / Artist; Genius's "What it's about" and its explained lines as swipeable cards; YouTube Music's Related page (`YtMusicRepository.related`: watch-next → Related tab → browse, parsed with Home's shelf parser); credits (`SongInfoRepository`); and the artist's story.
- Genius (`GeniusMeaning`, adapted from Myspoti, no key) is asked once per song when it starts. Explained lyric lines sit on faint glass with a quote mark; the line being sung says "Meaning". Tapping the mark opens the note over the player. The arrow's small light breathes when Genius has the song.
- Loaded only when opened (two requests), kept for the last 16 songs.

## Rules we keep
- Sign-in uses the sp_dc cookie the owner pastes in Settings → Accounts.
- Credit BitChord and Myspoti in THIRD_PARTY_NOTICES.md; keep their headers.
- Current rules for AIs: `/AGENTS.md`.

## Build order
**Foundation (nothing new on screen yet)**
1. Song identity + saved match cache; stop the "first search result" fallback
2. Copy Kilex's `api` + `api-spotify` in as modules; sp_dc sign-in through them;
   `source` field, capabilities and `MusicHub`

**Visible, one at a time**
3. Shared library (badges, filter chips, merged Liked Songs) + Sources settings
4. Spotify Home + Both + Customise Home (reorder / hide rows)
5. Artist and album pages: Spotify mapped into BitChord's pages + Spotify-only
   sections + the Spotify | YouTube Music switch; search incl. podcasts
6. Playback: `SpotifySource` fallback, Up next source
7. Action rules: like, add to playlist, not interested, copy likes
8. History: local + low-battery Spotify listen sync
9. Extras: friend activity, Blends, Jam, Spotify Connect, credits

Each step ends with a debug APK, passing tests and small commits, and is tested
on the phone before the next one starts.
