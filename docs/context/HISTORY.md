# History — the whole story, in order

Dates are 2026. Session ids (8 characters) point to the owner's exact words in
`archive/USER_REQUESTS.md`. This file is the detailed account; `DECISIONS.md` has the conclusions.

---

## Part 1 — Kilex Movies (Nov 9–15) · sessions 99f4e458, db679deb

The owner's first product with Claude: a movie website (Next.js 16, React 19, Supabase, Vercel;
"deploy" means a Vercel production deploy). Built: premium share cards (movie look, Playfair Display
+ Bebas Neue), mood and discovery picks ("Pick for me", swipe cards with trailer backgrounds and a
fly-to-bucket animation), "Spin your watchlist", Compare titles, Match with someone ("choose
together"), **Wrap** (a Spotify-Wrapped-style recap, renamed from "Reel"; picking 5 movies at
onboarding gives a first Wrap), Kids Mode (picture-first, profiles, PIN parent tools), Library and nav
redesign (4 tabs + search), sign-in redesign (small guest button), caching so Home doesn't refetch,
glass back buttons. Last ask (Nov 15): find a better video source than the ad-heavy one and build an
own player. Habits seen here and ever since: wants a preview before building, a commit before a big
change, a premium non-"AI" look, simple English, phone view first; hates lag.

## Part 2 — Myspoti / Orpheon fork (Nov 16–24) · session 8acef5a7 (the long "top" session), 557380d3, ebffca79

### Nov 16–17: the start
- Goal: "a Spotify clone with every feature: sign in with your account, free downloads, synced lyrics,
  a perfect modern UI." The owner pointed at Myspoti/Orpheon (kota-zo) and forked it into
  `C:\Users\Student\Documents\music-app` (code in `base/`). Kotlin + Compose + Media3; Spotify plays
  through a hidden Spotify Web Player page (`WebPlayerHost`, Widevine).
- Two looks: **Classic** = exactly like Spotify ("copy its look, don't overthink"); **Immersive** =
  Apple-Music-like, the app's own design: glass / liquid glass everywhere, one accent colour per
  section, modern consistent icons, haptics.
- Work: glass UI; onboarding redesign (owner hated "babyish", "vibe coded" gradients); settings and
  profile design system; custom in-app notifications (like Spotify's "Added to Liked Songs"); queue
  (swipe left to remove, right to play next; shuffle/repeat/timer in the header; video label); share
  cards (cover-colour themes, tap lyric lines, own wordmark); a Clips video feed; a switch-to-video
  button in a fixed place like Spotify; line-by-line lyrics under the player (small, song colour, can
  be turned off); verification badges.
- Nov 16: Spotify started blocking the in-app WebView sign-in ("Oops! Something went wrong" after the
  e-mail step) in Myspoti-type apps. A plain sign-in page plus a pasted sp_dc cookie worked.
- Nov 17: the owner removed every "this will break Spotify's rules" text from their repo and asked
  that docs never contain such warnings again.

### Nov 17–19: YouTube Music inside Myspoti
- YouTube audio through extensions was slow (2–3 s skips). The owner studied Music You, Flow and
  **Melo** (Spotify catalogue + YouTube Music audio, matched by title/artist/duration, fast) and asked
  to copy Melo's approach exactly. The first attempt mixed two players, gave scratchy audio and several
  "YouTube Music" sources; the owner was angry and reverted it. Lesson: one clear source, no duplicate
  players, read the whole flow before building, finish what you start.
- A YouTube Music **account mode** was added (the app was Spotify-only). It broke Home and other pages
  at first; both looks had to work in both modes.
- Another AI (Codex) worked in worktrees (`music-app-login-clean`, branch `codex/before-login-revera`;
  `codex/melo-from-clip`): queue History, artist info, artwork, lyrics identity for YouTube Music
  tracks, Home per account, "Playing from", YouTube Music subscribe and save-playlist (via InnerTube,
  like ytmusicapi), a local Recap for YouTube Music, music-video identity.
- Nov 19 complaints: slow playlist opening compared with BitChord, dead player buttons, some YouTube
  videos with no sound, podcasts starting in the background player instead of their own player,
  confusing account syncing (Spotify vs YouTube Music mode), search tabs must follow the account
  (YouTube Music: All, Songs, Videos, Albums, Artists, Playlists — Videos tab was empty), a new YouTube
  Music playlist showed songs that weren't there, rename/edit options gone, the APK was 170 MB.
  The owner then said: always give the fast-compiling APK even if it's big.

### Nov 19–20: architecture review and the Home plan
- Read Orpheon issue #331 (unified Spotify + YouTube Music). Reviewed the architecture: keep both looks
  ("some people still love the Spotify UI") but share state and logic so both are easy to keep; document
  how each page works.
- Queue redesign: a bottom sheet, keep the provider chips.
- **Home plan** for two accounts: "For you / Spotify / YouTube Music" tabs; a Continue listening card;
  Quick access (pins); Quick picks; Made for you; New from your artists; videos; Downloaded and ready.
  The audio source is a playback setting, not part of Home. Home must refresh each provider separately,
  not jump while you browse, and never show the previous account's data.

### Nov 23: stop patching, pick a stable base
- The Myspoti app was slow and missing features. The owner found **Mochi** (liked its UI) and
  **BitChord** (fast, stable) and asked whether to rebuild on one of them. First they pulled the stable
  `main` and kept fixing: onboarding as a pro designer (choose Immersive — recommended — or Classic,
  Spotify and YouTube Music logos, previews of both looks), no-account playback (go to the free YouTube
  Music Home, not Spotify's), one shared Settings with 6 groups, an Account page, a shorter profile
  menu, new wording. A settings redesign was reverted at the owner's request. Downloads limited to 3 at
  a time were questioned. Search, playlist loading and caching "like Mochi". YouTube Music Home with
  personal rows like the real app (mood chips with backgrounds, Speed dial). Shared-element "image grows"
  transition into playlists. Bugs: Browse playlists "not found", crash when removing running downloads,
  downloads restarting after an update or account change.
- Player redesign: three styles (exact Spotify, Apple-Music-like, exact BitChord); a lyrics line above
  the progress bar with letter-by-letter sync; Canvas; video side; **Best Part** (BitChord's newest:
  jump to the best part); lyric share cards with video; the three dots next to the like button;
  artist pictures; chip choices that change the queue (e.g. Amapiano, Chill).

### Nov 24: the Kilex name
- Settings search that scrolls to and highlights the item (like Samsung); blurry small cover on first
  open; Genius vs share-lyrics confusion; special preview cards on Home ("too big, make it unique");
  coloured icons in settings and sheets; the account switch button shows the logo of where it goes;
  remove the Extensions button. Song comments and "moments" (tap a timestamped comment to jump there).
- Sign-in broke again; fixed with the BitChord-style token field (paste sp_dc). Idea left open: sign in
  in the phone's browser and pick up the token automatically.
- "Make YouTube the main source even when Spotify is the default." Player "exactly like BitChord".
- **The app was renamed Kilex Music, with a new logo**, in `music-app-stable` (branch `claude/stable-main`).
- The owner pasted the full Orpheon issue #331 and asked to engineer the rules: where likes go, where
  "not interested" goes, where playlists are saved.
- A friend's Samsung (Android 12) showed search suggestions but no results ("search connection failed").
- 23:25: "How can I start another chat where we build this on BitChord as the base?"

## Part 3 — Kilex Music on BitChord (Nov 24 → now) · sessions c2a2d2ec, 4cd3c14b

### Nov 24–25 night: the base and the design
- BitChord was copied to `C:\Users\Student\Documents\kilex-bitchord` and moved to BitChord's latest
  commit (the app was offering an update, so the first copy wasn't the newest).
- The brief: one song identity (Spotify ↔ YouTube match cache, versions kept apart); like → main
  account; add to playlist → the playlist's service; not interested → the suggesting service + a local
  hide list; Home from both, labelled; YouTube plays, Spotify is the fallback; history local + synced.
- Owner's principle (Nov 25 00:02): don't redesign; reuse BitChord's pages, theme and speed; wire
  Spotify underneath; only Spotify-only things get new UI (e.g. "liked songs from this artist");
  full Home control (rearrange, hide); shared library; podcasts in search.
- Built first: `docs/HOW_BITCHORD_WORKS.md`, `docs/KILEX_DESIGN.md`, Song.spotifyId + saved match cache,
  strict matching, Myspoti's Spotify readers (GPL-3.0, credited), source tag and capabilities,
  MusicHub, Sources settings, merged library, one Liked Songs, Spotify Home rows + Both + Customise Home.

### Nov 25 ~02:00: Spotify becomes an extension
- The owner was angry about duplicates (two Liked Songs, Spotify playlists in a long vertical list, a
  second way to open Spotify playlists that BitChord already had). Then the key decision: **Spotify
  must be an add-on.** No Spotify code in the app; install the add-on and the features appear; without
  it the app works perfectly; it must not slow the app; it is a file added inside the app (like a zip),
  not a separate app.
- Built: the extension contract, `extension-spotify` module, signed `.kxt` files, Settings → Extensions,
  `Provider.EXTENSION`. Library as one list with kind chips, source pill, sort, grid switch.

### Nov 25 morning: Home, moods, song story, search
- Customise Home (also in Content preferences). YouTube Music moods with pictures that keep Speed dial
  and Quick picks. Spotify Home with Spotify's structure in BitChord's style.
- **Song story**: tapping the player title opens related music, playlists, the artist, credits and
  Genius lyric meanings ("be creative, surprise me"). Then fixes: squeezed images and poor padding,
  credits redesigned like a cast list, half-height sheets, rows that don't fight vertical scrolling.
- Search tabs YouTube Music · Spotify · Library (Add-ons tab removed). Spotify search and moods fixed
  (they were coming back empty). Queue chip choices. Mood chips from both services.
- Owner: library must never hide one service's playlists when the Home choice changes; Spotify
  playlists must open fast (keep them on the phone).

### Nov 25 afternoon: logos, speed, no match
- Logos instead of letters (Spotify green). Library tidy-up (History/Replay at the top; New playlist and
  Import behind +; folders and downloads look like playlists). Explore and Radio get a YouTube Music /
  Spotify switch. "Your mixes" as a grid. Home lag fixed: Home opens from the phone at start.
  Rows take sideways swipes more easily. Question raised: how does an old extension get updated?
- Then (16:48), "top priority": **no match must play** (from Spotify). Queue chips must rebuild the queue
  like YouTube Music, even in a mix. Recommendations from Spotify or YouTube Music (look at how Myspoti
  did it, but faster). Like to a chosen service; add songs/playlists to Spotify; edit Spotify
  playlists; a Sources defaults page; Liked Songs with 1000+ songs took 5–6 minutes the first time;
  Home rebuilt itself and Speed dial jumped; the Explore switch looked poor; the add-to-library icon was dim.
- Built (commits `ae38e0fc`, `422c424c`, `bdc42dea`): all of the above except editing Spotify playlists
  and playing Spotify audio inside Kilex (it opens the Spotify app instead).

### Nov 25 evening: the repo and this handbook
- Private GitHub repo https://github.com/Baraka-kileo/kilex-music created and pushed.
- This `docs/context` system was written so any AI can continue with the same context.
