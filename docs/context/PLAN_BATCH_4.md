# Batch 4 plan (owner notes, 2026-11-26)

The owner's words are in archive/USER_REQUESTS.md (2026-11-26, batch 4). This is the list of
features and how each will be built. Nothing here is built yet. The owner will send screenshots
and deeper details per item; ask for them before building the items marked **(needs screenshot)**.

## A. Library

1. **One source picker everywhere.** The Both / YouTube Music / Spotify picker from Radio becomes
   one shared component, used in Library, Explore, Radio and the New (+) sheet. Same look, same
   icons. Build: lift the Radio picker into a sharedUi composable, swap the others to it.
2. **Drop the "On this phone" source.** Phone songs already show under Downloads / Device files,
   so the picker shows only the three choices above.
3. **Filter chips stay for every source.** Today Playlists, Artists and Podcasts vanish when
   Spotify is picked. They stay, filled from the chosen service. More chips: Albums, Mixes,
   Artists, Podcasts, Downloads, Device files. A chip with nothing in it is hidden.
   **(needs screenshot of YouTube Music's chips)**
4. **Sorting.** Extend `LibrarySort` (shared LibraryEnums.kt): Recently played (last accessed),
   Recently added, Recently edited, A–Z, Z–A, Custom order. Dates come from the services where
   they give them, and from our own play history otherwise. Choice is saved per tab.
5. **Reorder (Edit button).** Next to the list/grid switch, an Edit button turns on hold-and-drag
   reordering of playlists. Reuse the `DragList` from RadioCustomise.kt. The order is kept on the
   phone and picked as "Custom order".
6. **Move the Recent sort and list/grid switch** up to the top row, above Downloads and Local
   music.
7. **Dropdowns in the Meth style.** Sort and filter menus use the app's own theme (rounded, our
   colours, the same animation as the long-press menu).
8. **Downloads section.** Downloads shows downloaded playlists too, not just songs, and keeps the
   folder view. Downloaded playlists show a download mark. A download progress bar shows at the
   top of Library while something downloads. The separate download button goes if Downloads
   already covers it.
9. **Auto-sync downloaded playlists.** When a song is added to a downloaded playlist, it
   downloads by itself. Build: remember which playlists are "kept offline"; on any playlist
   change (both services), queue the new songs in Downloads.kt.

### Library research (2026-11-26)

**Why Spotify (and YouTube) chips vanish today.** Two causes:
- LibraryScreen.kt keeps only the Playlists shelf when a source is picked (`page.only(filter, PLAYLISTS)`).
- The Spotify extension's `library()` asks libraryV3 for `filters = ["Playlists"]` only, so no albums,
  artists or podcasts ever come from Spotify.

**What each service offers** (what we can fill each chip from):

| Chip | YouTube Music (browse id) | Spotify (libraryV3 filter) |
|---|---|---|
| Playlists | FEmusic_liked_playlists (in use) | Playlists (in use) |
| Songs | FEmusic_liked_videos (used for Liked) | Liked Songs entry |
| Albums | FEmusic_liked_albums (in use) | Albums |
| Artists | FEmusic_library_corpus_track_artists + subscriptions (in use) | Artists |
| Podcasts | FEmusic_library_non_music_audio_list (in use) | Podcasts & Shows |
| Mixes | from Home "Mixed for you" (not in Library feed) | Made For You / Daylist from Home |
| Downloads | ours (Downloads.kt) | ours, plus Spotify's own Downloaded filter means nothing here |
| Device files | ours (phone songs) | — |

Extra chips from the apps: Spotify has "By you" / "By Spotify" under Playlists; YouTube Music
is testing genre and mood chips inside playlists. Both: plan a second chip row only after the first
chip is picked (Playlists → By you, By others, Collaborative, Downloaded).

**Sorting each service offers:**
- YouTube Music: Recently added (default), A–Z, Z–A; Recent activity list can be sorted by recently
  added or recently played. Request param `order` (ytmusicapi: a_to_z, z_to_a, recently_added).
  Inside a playlist it is testing sort by title, artist, album.
- Spotify: Recents, Recently added, Alphabetical, Creator, Custom order (drag, set on desktop,
  shown everywhere). libraryV3 takes an `order` variable (currently sent as null). Exact values to
  check against the web player before use.
- Ours to add on top: Last played (from our own history, works for both), Last edited (when the
  service gives it), Custom order (kept on the phone, works across both services in Both view).

**Build order for the Library group:**
1. Fix the vanish bug: when a source is picked, keep all its shelves, not just Playlists.
2. Extension 1.7: `library()` also returns Spotify albums, artists and podcasts (libraryV3 filters),
   with `addedAt` / `lastPlayed` times when Spotify sends them. Contract unchanged (ExtCard kinds
   exist); bump VERSION.
3. New chip list: All, Playlists, Songs (Liked), Albums, Artists, Podcasts, Mixes, Downloads,
   Device files. Empty chips hidden. One chip row style for every source.
4. Sort sheet in the Meth style with the options above; saved per chip.
5. Edit (reorder) button and the top row move.
6. Downloads: downloaded playlists, marks, progress bar, auto-sync.

Sources: Android Central (YouTube Music library chips and sorting), Android Authority and
PiunikaWeb (2026 playlist sort test), Spotify support "Sort and filter", Spotify Community
"New Your Library view", ytmusicapi 1.12.4 library.py.

## B. Playlists

10. **Multi-select.** Hold a song in a playlist to start selecting; tap more. Bar with Delete
    (remove from playlist), Add to Liked, Download. Works for YouTube Music, Spotify and phone
    playlists through the existing MusicHub write routes.
11. **Hold to reorder songs** in your own playlists (YouTube Music has a move API; Spotify through
    the extension's existing playlist editor — this also finishes "Reorder Spotify playlists").
12. **Invite people.** YouTube Music: Invite collaborators (already in, but YouTube refuses the
    link for this account). Spotify: check the Myspoti fork for a collaborator / invite call
    before building.

## C. Search and Explore

13. **Spotify search like YouTube Music's.** Top result, then songs, artists, albums, and "from
    this artist" rows, drawn by BitChord's existing search layout. **(owner will show the
    Myspoti version to compare)**
14. **Explore with the same picker** (item 1): Both / YouTube Music / Spotify, and the same
    chips look.

## D. Player and small things

15. **Comment chip almost invisible.** Very top-left corner of the cover, lowest opacity that is
    still tappable; works the same when tapped. (Assumed "it" = the comment chip; confirm.)
16. **Not interested on Spotify songs.** Today it is greyed out. Turn it on: always hide the song
    on the phone; tell Spotify when the extension can (MusicHub.notInterestedTargets already
    routes it; the Spotify side needs DISLIKE).
17. **Radio picker row.** The source button on Radio lines up with the chip row and the filter
    button, same height and spacing.

## E. AI

18. **Rename the DJ to "Ask Music" (AI)** and use the AI icon the owner showed instead of the DJ
    icon. **(needs the icon)**
19. **Use YouTube Music's own Ask Music?** Research: whether its request can be called with the
    signed-in (Premium) account like other InnerTube calls. If yes, Ask Music can use it first and
    Gemini as the fallback.

## Questions for the owner

- "Move it to the top left": is "it" the comment chip on the cover?
- "Take the reference from Discord": which Discord, and what should we look at there?
- Which AI icon? Please send it.
- Screenshots: YouTube Music Library chips and sort menu; Myspoti search.
