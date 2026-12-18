# M.E.T.H 0.0.1 — Changelog

**Music Experience That Hooks.** One app for **YouTube Music and Spotify**: one Home, one Library, one Search, one queue.

M.E.T.H started from the open-source **BitChord** player (GPL-3.0). This release brings 123 changes and about 36,000 new lines of code. The full list follows.

## Install
1. Download **METH-0.0.1.apk** below and install it.
2. For Spotify, download **spotify.kxt**, then in M.E.T.H open **Settings → Extensions → Add** and select it.
3. Sign in to YouTube Music, Spotify, or both.

## YouTube Music + Spotify in one app
- Sign in to both. Home, Library, Search, Radio and Explore each have a **Both · YouTube Music · Spotify** switch
- Spotify is an **extension file** (`spotify.kxt`) you add in **Settings → Extensions**. Without it, M.E.T.H still works fully as a YouTube Music player
- An old extension file gets a clear message to add the new one
- Spotify songs play through their **YouTube Music match**. Strict matching by title, artist and length (live, remix and sped-up versions kept apart), cached on your phone so it's instant next time
- **No match?** A tap searches again, music videos too. If there's still nothing, it opens in the Spotify app. Songs without a match are dimmed, not hidden
- **One Liked Songs** list from both accounts, never two
- Spotify-only listeners get a full Home and Library too
- Real **YouTube Music and Spotify logos** on rows, cards and the queue (Spotify green, YouTube red)
- **Paste a link, it opens:** copy a playlist, album, song or artist link from Spotify or YouTube Music, paste it in Search, and it opens right away. No need to press search


## Source settings
**Settings → Sources:**
- **Where your likes go:** YouTube Music, Spotify, or both
- **Where recommendations come from:** YouTube Music, Spotify radio, or your main account. This drives Up next, AutoPlay and the queue chips
- If Spotify can't answer, recommendations quietly fall back to YouTube Music, so music never stops
- **Which Home opens:** Both, YouTube Music or Spotify
- **Which Search tab opens first**
- **Whether Explore and Radio start on Spotify**
- **Lossless:** separately for Wi-Fi, mobile data and downloads

## Spotify integration
- **Likes are instant.** The heart changes right away, the newest tap wins, and if Spotify refuses it flips back and tells you
- **Offline likes** wait on the phone and go through when you're back online
- Every change has **3 routes** to Spotify (the app's way, the Web Player's GraphQL, the Web API), so it goes through
- Save and remove **albums, playlists and artists**
- **Your playlists:** create, rename, delete, add and remove songs. Rename and Delete appear only on playlists that are really yours
- **Edit details:** cover picture and name together
- **Invite collaborators**, collaborative playlists and **Spotify Blend**
- Spotify Liked Songs shows in the "Add to playlist" picker
- **Not interested** on Spotify songs
- The **notification and lock-screen heart** follow your Sources too
- "Not on Spotify" says so plainly when a song isn't there



## Home
- **Both, YouTube Music or Spotify** Home, each row marked with its service
- **Customise Home:** rearrange rows and hide what you don't want (Top picks, Find your mood, music videos, the mood picture, recents and more). Also in Content preferences
- A round **Customise** button sits right before the chips
- **Mood chips with pictures** from both services. A mood both have opens both
- **Hold and drag mood chips** into your own order. The row scrolls at the edges, smoothly
- The chip you pick comes first and goes back to its place when you clear it
- Picking a mood keeps **Speed dial and Quick picks**, filtered to that mood
- Spotify moods are cached on your phone, so a short disconnect doesn't wipe them. Fresh ones load quietly every 6 hours
- **Opens at once** from the Home cached on your phone, then refreshes in place. No rows vanishing, no jumping Speed dial
- Spotify's "Your mixes" as a grid of covers
- **Music videos play as audio** by default (a switch if you want videos)
- **Podcasts chip:** your Spotify shows plus Spotify's podcast rows
- Rows take sideways swipes easily without fighting the page scroll
- Chips sit clear of your profile picture
- **AI DJ card (Beta):** choose where it sits (Top, After first row, Bottom), plus a red DJ button in the top bar



## Radio and Explore
- **Radio: Both** (default), YouTube Music or Spotify. With Both, each section title carries its service logo
- **Customise Radio:** pick which service it opens on, and drag sections into your order
- A tidy button row on Radio
- **Explore: Both**, plus **Customise:** reorder and hide sections, each marked with its service
- **Spotify Explore opens at once:** kept on your phone, filled from the moods Home already fetched, refreshed when Spotify answers
- Saved Spotify mixes show straight away, then fresh ones replace them

## Search
- One switch: **YouTube Music · Spotify · Library**, the same switch as the other tabs
- **Spotify while you type:** suggested words, songs, the best artist, playlists and albums, with covers. A tap plays or opens it
- **Top result card** for Spotify like YouTube Music's, and its Play uses the same YouTube match as the rows
- Spotify search songs get the **full song menu** and **swipe-to-queue**
- **Paste a link:** copy any Spotify or YouTube Music link (playlist, album, song, artist), paste it in Search, and it opens straight away



## Library
- **One Library for both services**, with a Both / YouTube Music / Spotify switch. Changing Home never hides a service's playlists
- **Chips** like YouTube Music: Downloads, Playlists, **Mixes**, Podcasts, Songs, Albums, Artists, Profiles, Device files. An X clears, and the picked chip moves to the front
- Spotify **saved albums, followed artists and podcasts** show up too
- **Sort:** Recents, A–Z, Z–A, **Recently opened, Creator, Your order**
- **List or 3-wide grid.** Folders and Downloads become tiles in grid view
- **Edit order:** drag your playlists into place, with covers and service marks. Pick several to Download, Add to Liked or Delete
- **Hold a playlist to pick many:** Download, Add to Liked, Delete, Select all. It tells you what was added, what was already there and what failed
- **Three dots on every row**, and a green mark on downloaded playlists and songs
- **Downloads chip** shows downloads from both services, with its own filters (Playlists, Podcasts, Songs, Albums)
- **Auto-download:** songs added to a downloaded playlist download by themselves
- Mixes are labelled **Mix**, not playlist
- **Connect Spotify** card when the extension is in but no account is signed in
- **History** button on the Library tab, History and Replay at the top. New playlist and Import sit behind the New button
- Spotify playlists are kept on your phone and read ahead, so they open at once. Big playlists draw the first page first and saved matches fill in instantly



## The New button
A floating **New** button in Library:
- **YouTube Music:** New playlist · **Collaborative playlist** (with an invite link, or the playlist link if YouTube gives no invite) · **Mix** · **Blend** (your top songs, a friend adds theirs) · **Taste match**
- **Spotify:** New playlist · Collaborative playlist · **Blend** (Spotify's own invite)
- **Import:** paste a **Spotify link**, or pick a **CSV file** (from Exportify, TuneMyMusic or any spreadsheet). Every song is matched on YouTube Music

## Mix (like YouTube Music's "New → Mix")
- A full page. Pick **artists, genres, songs, playlists, your history or your likes**, with real pictures and proper names. Genres are spread across the grid
- **Adjust:** mood (Pump up, Chill, Upbeat, Downbeat, Focus), Popular / Deep cuts / New releases, Familiar / Discover, variety
- About **100 songs**. Play it or save it
- **A mix of only artists is saved as a real YouTube Music mix**, which YouTube keeps fresh
- Any other mix **stays a mix:** M.E.T.H keeps your recipe and rebuilds it every day from your picks and your latest likes
- Before you save, the Mix page tells you which kind you'll get, and why
- A saved mix opens in full

## Taste match
M.E.T.H starts a shared playlist with your top songs and gives you a link. Friends who open it add theirs, so it becomes a mix of all your tastes



## Playlist pages
- **Genre chips like Spotify's:** each playlist shows the genres inside it. Tap one and only those songs play. The picked chip comes first with an X. They fill in within seconds (up to 16), are kept on your phone, and are only looked up while the playlist is open
- **Suggested songs** for your playlists from YouTube Music, Spotify or **Both**, like each app's own suggestions. Each is marked, with no repeats and nothing already in the playlist, plus Refresh and a **+** to add
- **Shared playlists show their people** as stacked faces (YouTube and Spotify)
- **Hold a song to pick several:** Select all, Download, Add to Liked, Remove, on a glass pick bar
- The heart unlikes them all when every picked song is already liked
- **Like all songs** from a playlist or album menu
- **Reorder songs** in your YouTube playlists
- **Invite collaborators** to your own playlists
- Shuffle, Play and + sit closer together



## Queue and recommendations
- **Vibe chips** at the top: All, Familiar, Discover, Deep cuts, decades and more. Pick one and everything after the current song becomes a fresh station of about 40 songs, even inside a mix
- If a station is almost all videos, the chips keep its videos
- With Spotify recommendations: **Spotify vibe chips** from Spotify's own radio (Familiar = artists you already play)
- A logo shows **who is recommending** (Spotify radio or YouTube Music)
- Spotify radio stays on one station like Spotify's own app, and its songs keep their Spotify mark in the queue
- Opening the queue tucks the controls away, with play/pause kept in the header

## Player
- **Speed & pitch** sheet: Slowed + reverb, Sped up, Nightcore, or your own speed, pitch and reverb dials. Reset any time, and it can remember your setting for one song
- **Play from:** tap the quality line to pick the source and switch with no break. It shows what's playing now (source, format, bit depth, bitrate), with the full **audio pipeline** one tap away
- **Switch source** in the song menu (replaces "Revert to original")
- The quality label says where the sound comes from (e.g. "Lossless · Monochrome")
- Half-height sheets over the player
- Long lyric lines slide along as they're sung instead of ending in "…"
- **Song story:** tap the title for plays, cast-style credits, Genius meanings, related songs and playlists, and the artist's story, in swipeable columns



## Lossless and sound quality
- **Lossless FLAC** (CD quality, 16-bit) from Monochrome when it has the song, YouTube for the rest. Off by default, switch it on in Sources
- FLAC from the first second (direct stream, no mid-song upgrade), and Next waits 1.5 s at most because the next song's file is opened early
- **Songs start without a wait:** the next 3 are looked up ahead, and found and not-found results are remembered
- Servers are asked in order and a failing one rests after 3 errors, so no false "not found"
- **Monochrome page:** status, switch, servers (add or remove your own), Check servers, a step-by-step test with a song, and a Coming up card. Changes apply without a restart
- Settings apply right away, no restart needed
- **Play straight from the source** (no mid-song swap) or **Start in best quality**, your choice
- **YouTube Premium audio (256 kbps):** Premium and normal streams are requested together, and the faster one plays
- Dolby Atmos off by default
- If a lossless download falls back to normal quality, it tells you
- **Download quality** follows the add-on quality you pick

## Playback control
- **Don't play this artist:** from the artist page (three dots beside Share) or any song menu. Their songs are skipped in playlists, radio, AutoPlay and the DJ, and greyed out in lists
- **SponsorBlock:** skips the intros, talking and non-music parts of video versions
- **Save cover art** (largest size) and **Save queue as playlist**



## Comments and Moments
- YouTube Music **comments** right in the player (button in the cover's corner): Top / Newest, replies, tap a time to jump there
- **Moments:** comments that name a time pop up as bubbles at that second, with the writer's picture
- A **Moments tab** with a timeline of the song, and dots on the seek bar
- **Animations:** the bubble rises with waves on its seek-bar dot, the cover glows on a "drop", busy moments float up as faces, double-tap for a heart burst, and a flame on the most-loved moments

## Podcasts
- Your followed **Spotify podcasts** on Home and in Library
- Episodes play the publisher's own audio

## Discord
- Your own **Discord Rich Presence page:** your own lines with placeholders like {artist} and {title}, big and small pictures (song cover, play/pause badge, rotating artwork or your own picture)
- **Two buttons** with your own words, pointing to YouTube Music, Spotify, Apple Music, Tidal or your own link
- Clears when paused, with a live preview
- Default: *Listening to {artist} on M.E.T.H*



## Beta features (off until switched on in Settings → Beta features)
**AI DJ**
- A mix made for you, on a card on Home, plus a DJ button in the top bar
- Type any request in the **Ask** box, or tap a chip: For you, Forgotten favourites, Something new, time of day, Workout, Focus, Party
- **Familiar · Mix · New** dial
- Picks from your real listening (this month's top, old favourites, radio from your songs, Spotify radio), with no doubles, no live or remix versions and no repeats from the last 7 days
- **Learns from skips:** skip a song and it rests, skip an artist twice and it's out for the session
- Uses your own **free Gemini key** (kept locked on your phone, never in backups) and works without one too. It answers in your phone's language

**Sing (karaoke)**
- Turn the singer down and sing along: **Karaoke / Duet / Original**, with Classic, Band and Smart engines
- An optional **AI voice model** (9 MB download) for cleaner results
- A mic on the lyrics screen: tap for on/off, hold for a tall voice slider
- It turns itself off on every new song, so nothing runs in the background



## Settings and performance
- **Liquid Glass** chips and service switch when that look is on
- **Settings search** finds settings inside every page, several words at once
- A **Beta features** page
- **Faster Spotify:** every extension call runs off the main thread with a time limit, and a failed token is remembered for 30 s instead of retried by every screen
- Home, Library, Explore and Spotify playlists open from your phone first, then refresh
- **Copy log** in the song menu: the last 3 minutes, including which YouTube match a Spotify song played. Send it with bug reports

## Privacy and clean-up
- No "who's online" ping, no device check for add-ons
- JioSaavn removed. BitChord's update check, donation links and bots are gone

## Bug reports
Song menu → **Copy log**, then open an issue or post it in the M.E.T.H Discord with a short description.



## Credits
M.E.T.H is free software under the GNU General Public License v3.0. It would not exist without these projects and their authors:

**Code**
- **BitChord** by Kushagra Singh and contributors (GPL-3.0): the base of M.E.T.H, including its player, YouTube Music client, design and Liquid Glass look. <https://github.com/kushagrasinghx/BitChord>
- **Myspoti / Orpheon** by kota-zo (GPL-3.0): the Spotify readers (search, catalogue, Home, library), podcasts, playlist suggestions and the Genius lookup. <https://github.com/kota-zo/Orpheon>
- **Melo** by aarush-io (GPL-3.0): how Spotify likes, saves and playlist changes are sent. <https://github.com/aarush-io/melo>
- **Mochy Music** by realidkroo (GPL-3.0): the Monochrome lossless module and the Discord status page (settings, picture hosting, rotating artwork, GIF encoder). <https://github.com/realidkroo/Mochy-Music>
- **Open-Unmix** by sigsep (MIT): the vocals model behind Sing. <https://github.com/sigsep/open-unmix-pytorch>
- **Freeverb** by Jezar at Dreampoint (public domain): the reverb in Speed & pitch
- **BitChord-X** by AnGorRoc (GPL-3.0): ideas for Sing and the Monochrome server list. <https://github.com/AnGorRoc/BitChord-X>

**Services and data**
- **Monochrome** (monochrome.st): lossless streams
- **Genius**: song stories and lyric meanings
- **SponsorBlock** by Ajay Ramachandran and contributors: segments skipped in music videos
- **MusicBrainz**, **Wikidata** and **Deezer**: artist genres for the genre chips; Wikidata also links artists for YouTube Music mixes
- **Google Gemini**: the AI DJ, using each listener's own key
- **Exportify** and **TuneMyMusic**: the CSV formats M.E.T.H imports

M.E.T.H is not affiliated with, endorsed by, or connected to Spotify, YouTube, Google, Genius or Discord.
