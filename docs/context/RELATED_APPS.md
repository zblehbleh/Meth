# Related apps and folders

## Folders on the owner's computer

| Folder | What it is | Rule |
|---|---|---|
| `C:\Users\Student\Documents\kilex-bitchord` | **This repo.** Kilex Music on BitChord. Branch `kilex/main` → `origin/main` | Work here |
| `C:\Users\Student\Documents\bitchord-reference` | Clean copy of BitChord (commit `acf219a7` at first) for comparing; this repo was then moved to BitChord's latest commit | Read only |
| `C:\Users\Student\Documents\music-app` | The Myspoti fork (repo in `base/`), branches like `glass/full-player`, `codex/melo-from-clip`. Has other tools' uncommitted work | Read only |
| `C:\Users\Student\Documents\music-app-stable` | The stable Myspoti-based Kilex Music, branch `claude/stable-main`: sp_dc sign-in (`PlainSpotifyLogin.kt`), Melo-style YouTube playback, BitChord-style player, the Kilex rename and logo | Read only. Source for porting Spotify features |
| `C:\Users\Student\Documents\music-app-login-clean`, `music-app-home-redesign`, `music-app-video` | Worktrees from the Myspoti days (another AI's login work, the Home redesign, video work) | Read only |
| `C:\Users\Student\Documents\ChatGPT\kilex movies` | Kilex Movies, a separate movie website | Not this project |

## The apps

### BitChord — the base
- https://github.com/kushagrasinghx/BitChord, GPL-3.0, by kushagrasinghx and contributors.
- A fast, stable YouTube Music player: Kotlin/Compose, Media3, Canvas videos, word-by-word lyrics,
  Automix, Best Part, Listen Together, TV, Wear OS, web player. Has its own Spotify playlist import
  using a pasted sp_dc token (read only).
- Explained in `docs/HOW_BITCHORD_WORKS.md`.

### Myspoti / Orpheon — where the Spotify code comes from
- https://github.com/kota-zo/myspoti (later renamed Orpheon: https://github.com/kota-zo/Orpheon), GPL-3.0.
- A Spotify client that plays Spotify through a hidden Spotify Web Player page (Widevine), with
  extensions for other audio sources. Two looks: Classic (Spotify) and Immersive (glass).
- The owner forked it on 2026-11-16 (`music-app`) and worked on it until 2026-11-24. Its Spotify
  readers (GraphQL ops, Home, library, recents, listen sync, mappers) were copied into
  `extension-spotify/src/main/kotlin/app/myspoti/`.
- Orpheon issue #331 is a long feature request for a unified Spotify + YouTube Music player; the
  owner adopted many of its ideas (see `FEATURES.md`).

### Melo — the model for Spotify likes and playlists
- https://github.com/aarush-io/melo, GPL-3.0. Spotify + YouTube Music + phone files in one player on Media3 ExoPlayer.
  Its likes and playlist edits on Spotify are instant and reliable; we copy that part (PLAN_MELO_WAY.md).
  Its public code plays Spotify songs from YouTube Music, with an own YouTube data source.

### Mochi
- A music player app whose UI the owner likes (search results, playlist pages, fast loading and
  caching). On 2026-11-23 they considered it and BitChord as bases and picked BitChord. Not in a
  local folder; ask the owner if you need it.

### Music You and Flow
- https://github.com/DanielSevillano/music-you and https://github.com/Flow-Tube/Flow. YouTube Music
  players the owner studied for playback speed during the Myspoti days.

### Kilex Movies
- The owner's earlier product: a Next.js 16 / React 19 movie website with Supabase, deployed on
  Vercel. Share cards, mood picks, swipe cards, Wrap recap, Kids Mode. Same owner style: previews
  first, commit before big changes, premium look, phone first.
