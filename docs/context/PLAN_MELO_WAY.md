# Spotify actions the Melo way — the plan

Decided 2026-11-25 by the owner (`DECISIONS.md` D16). Melo: https://github.com/aarush-io/melo
(GPL-3.0, by aarush-io). Paths below are Melo's, under `app/src/main/java/in/melo/`. Port with its
headers and credit it in `THIRD_PARTY_NOTICES.md`.

## What stays as it is
- **Playback.** BitChord's YouTube side is perfect. Spotify songs keep playing the way they play now
  (matched to YouTube Music). Don't change the player.
- **Sign-in.** The app already has Spotify sign-in in Settings → Accounts: with password, and with a
  cookie. Don't add another sign-in. Use the one that is there.

## What we take from Melo: the Spotify side, when likes/playlists go to Spotify
Only when Settings → Sources says likes go to Spotify (or both), and for Spotify playlists:

1. **The calls.** Likes and saves with `collection/v2/write`; playlist add/remove/rename/create with
   Playlist4 `playlist/v2/playlist/{id}/changes` deltas, retried on a revision conflict
   (`data/SpotifyLibrary.kt` `setSaved`, `data/SpotifyPlaylists.kt`, `data/Proto.kt`,
   `data/SpotifyTransport.kt`). Send them with the token from the app's existing Spotify sign-in.
   Check first which token that sign-in gives; Melo's calls are made with the Spotify Android app's
   token (`data/SpotifySession.kt`).
2. **Seamless, like Melo** (`MeloModel.kt`: `toggleFavorite`, `changeFavorite`, `sendFavorite`,
   `savePendingFavorites`, `addSpotifyPlaylistTracks`):
   - the screen and the saved copy change at once; the request goes after;
   - one request per item at a time (no double sends);
   - Spotify refuses → undo and say why; no network → keep it and send it on the next connection;
   - after a playlist add, the playlist's saved copy gets the songs appended and its count updated —
     no refresh, no refetch.
3. Replace the stopgap `extension-spotify/.../SpotifyWrites.kt` and the GraphQL write path with this.

## When a Spotify song has no YouTube match
The owner wants it played from Spotify, not by opening the Spotify app. **Fact to check:** Melo's
public code plays Spotify songs from YouTube Music; it still has leftovers of a Spotify audio engine
(`SpotifySession.nativeInput`, `maximumAudioBandwidth`, "key service refused") but no code that
calls them. So the Melo repo alone may not show how to play Spotify audio. The way that is known to
work is Myspoti's hidden Web Player (`music-app-stable`, `WebPlayerHost`). Decide with the owner.
Downloading Spotify audio is not possible; this is for playing only.

## Sync both ways (added 2026-11-25, after the owner read a report on Melo)
Melo's sync is "write at once + read again later": its edits go straight to Spotify, and changes made
in the Spotify app show after a refresh (sign-in, pull to refresh, or the saved library older than
10 minutes). It has no live connection. Kilex should do that and one thing better.

**What Kilex has today (checked in the code):**
- Token: the sign-in (password or sp_dc cookie) gives the **web player's** token, minted in a hidden
  WebView (`shared/.../canvas/SpotifyToken.kt`), with a client token (`SpotifyLibrary.authHeaders`).
  Melo uses the Spotify Android app's token. Spotify's web player itself calls `spclient`
  `collection/v2` and `playlist/v2`, so the web token should work; test it first (step 1).
- Writes: `SpotifyWrites.kt` (Web API) then GraphQL. No pending store: a failed or offline change is lost.
- After a change the playlist's saved copy is **deleted** (`ExtensionCalls.forgetPage`), so the next
  open waits on the network. Melo updates it in place.
- The heart only knows YouTube likes (`MainViewModel.likeStatuses`). A song liked on Spotify shows an
  empty heart. `ExtensionService.liked()` exists but nothing calls it.
- A playlist page re-reads Spotify each time it opens (good). The Library list and Liked Songs are
  re-read only when the Library loads; nothing checks "is my copy old?" on return to the app.
- Myspoti already has the parts we need: `PendingLibraryWrites` (newest change wins, undo only if the
  newest one fails; `music-app-stable/base/app/.../di/PendingLibraryWrites.kt`) and a connection to
  Spotify's **dealer** (the live channel Spotify's own apps use; `music-app-stable/base/engine/.../NativeEngine.kt`).
- `ListenSync.kt` (send listens to Spotify) is only the outline in the extension; its engine (the
  hidden web player) is not ported.

**The Kilex way:**
1. **Kilex → Spotify, at once.** Melo's calls, one request per item, newest wins (Myspoti's
   PendingLibraryWrites), kept on disk when offline and sent on reconnect. Saved copies of Liked Songs
   and the playlist updated in place, never deleted.
2. **One heart.** Keep a set of Spotify liked track ids (from Liked Songs, read with
   `collection/v2/paging`, the cheap list of ids). A Spotify song in it shows a full heart anywhere.
3. **Spotify → Kilex, cheap check.** On app start, on return to the app after 10 minutes, and on pull
   to refresh: ask for the playlist list's revision and the liked list's ids. Only what changed is read
   again. Rows don't jump (D10).
4. **Spotify → Kilex, live (better than Melo).** While the app is open, listen on the dealer. Spotify
   sends a short note when Liked Songs or a playlist changes on any device; Kilex then re-reads only
   that one list. Closed when the app is in the background, so no battery cost. If the dealer refuses
   the web token, step 3 still covers it.

## Order of work
Status 2026-11-25: steps 2 and 3 built (extension 1.3), step 1 waits for the phone test.
1. Check on the phone that the web token works with `collection/v2/write` and `playlist/v2/.../changes`
   (a small test call, logged under `KilexSpotify`).
2. Likes the Melo way: instant, pending store on disk, Liked Songs copy updated in place, one heart.
3. Playlist add/remove/rename/create the Melo way, saved copy updated in place. Remove `SpotifyWrites.kt`.
4. Cheap refresh: revision checks on start, on return after 10 minutes, and on pull to refresh.
5. Live updates through the dealer while the app is open.
6. No-match songs play from Spotify (after the owner picks the way above). Remove "open in Spotify".
7. Test on the phone: like, unlike, add, remove, offline like then reconnect, and a change made in
   the Spotify app showing in Kilex.
