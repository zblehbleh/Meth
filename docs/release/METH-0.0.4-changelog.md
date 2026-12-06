**Music Experience That Hooks.** One app for **YouTube Music and Spotify**: one Home, one Library, one Search, one queue.

M.E.T.H 0.0.4 is a pre-release that fixes audio sources. Your own sources (Qobuz, Tidal, add-ons) now work for every song, Spotify songs too, in the order you choose. Spotify songs no longer stop after a few seconds, and songs no longer change source in the middle.

## Install
1. Download **METH-0.0.4.apk** below and install it over M.E.T.H 0.0.3. Your data stays.
2. For Spotify, download **spotify-0.0.4.kxt** (the Spotify extension 0.0.4), then in M.E.T.H open **Settings → Extensions → Add** and select it. Already have the Spotify extension? Nothing to do: a few seconds after M.E.T.H 0.0.4 first opens, it updates the extension by itself.
3. Sign in to YouTube Music, Spotify, or both.

## Your sources, in your order
- **Try in this order:** drag your sources into the order you like, in **Play from** (tap the quality line under the player) or in **Settings → Sources**
- Every song tries the top source first, then the next. This works for **Spotify songs and YouTube songs**
- **The song's own service** is one row in the list: YouTube Music for YouTube songs, Spotify for Spotify songs. Sources above it are tried first; sources below it only when it fails
- Nothing changes until you want it to: each song plays from its own service until you add a source or move one. A new source goes just above the song's own service, so it is used at once
- **Picking a source in Play from keeps it:** it moves to the top, so the next songs play from it too
- Next songs are looked up on your sources ahead of time, so they start at once in the best quality

## Play from
- **Play from a source works on Spotify songs.** Before, picking Qobuz or Tidal on a Spotify song always failed
- Play from finds the song more easily: if there is no exact copy, it tries a copy a few seconds longer or shorter by the same artist, then a match on title and version
- A source you pick by hand is always asked, whatever your audio quality setting
- More time for slow sources (25 seconds) before "Not found"
- **Play from Spotify** after **Play from YouTube** brings the same Spotify song back

## Spotify playback
- **Spotify songs no longer stop after a few seconds.** The audio now comes in small pieces, with Spotify's backup links tried at once when one is slow or fails
- A Spotify song that can't play goes to its YouTube Music copy instead of being skipped

## Steadier playback
- **No more source changes in the middle of a song.** Spotify songs and songs you picked stay on their source; an automatic quality upgrade can only happen in the first minute
- Fewer skipped songs: a song moves on only when no source can play it

## Other fixes
- **Home keeps its place** when you go back to it
- **Tap the artist on an album** to open the artist's page, Spotify albums too
- The profile button shows your **Spotify photo** when you only use Spotify

## Bug reports
If the app crashes, open it again and tap **Copy** in the crash note. Or Song menu → **Copy log**. Then post it in the M.E.T.H Discord with a short description.

## Credits
M.E.T.H is free software under the GNU General Public License v3.0. It builds on **BitChord**, **Myspoti / Orpheon**, **Melo**, **Mochy Music**, **Open-Unmix**, **Freeverb** and **BitChord-X**, and uses **Monochrome**, **Genius**, **SponsorBlock**, **MusicBrainz**, **Wikidata**, **Deezer**, **Google Gemini**, **Exportify**, **TuneMyMusic** and **artist-signature**. The idea of reading Spotify audio in small pieces comes from **Revera / Myspoti**. Full credits with links are in the 0.0.1 notes and in THIRD_PARTY_NOTICES.md.

M.E.T.H is not affiliated with, endorsed by, or connected to Spotify, YouTube, Google, Apple, Genius or Discord.

Get M.E.T.H, the newest builds and updates on Discord: https://discord.com/invite/FNmBAjxTM
