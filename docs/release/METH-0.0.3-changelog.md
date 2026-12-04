**Music Experience That Hooks.** One app for **YouTube Music and Spotify**: one Home, one Library, one Search, one queue.

M.E.T.H 0.0.3 is a pre-release. It brings new welcome screens, new menus everywhere, Edit song, Mix this playlist with a transition editor, Spotify songs that play straight from Spotify (Free accounts too), shuffle and repeat on the player, new app icons, better battery use, and many crash and safety fixes.

## Install
1. Download **METH-0.0.3.apk** below and install it over M.E.T.H 0.0.2. Your data stays.
2. For Spotify, download **spotify-0.0.3.kxt** (the Spotify extension 0.0.3), then in M.E.T.H open **Settings → Extensions → Add** and select it. Already have the Spotify extension? Nothing to do: a few seconds after M.E.T.H 0.0.3 first opens, it updates the extension by itself.
3. Sign in to YouTube Music, Spotify, or both.

## New welcome screens
- A new first-start setup: lighter and faster
- Your YouTube Music sign-in is saved by itself

## New menus, everywhere
- **New song, playlist, artist and Save to playlist menus**, as floating sheets
- The hold pop-up, drop-down menus, Library sort menus, player sheets, the account sheet and Share all have the same new look
- **New playlist** keeps the keyboard open, with "who can see it" right there
- **Save to playlist:** New playlist on top and a pinned Add button. Rename stays above the keyboard. Delete and Block ask first
- **Reorder:** hold anywhere on a row, a bigger handle, and the list scrolls by itself near the edge
- **Remove from Home:** hold an item on Home to remove it, with Undo
- The profile button opens your account sheet even when you only use Spotify, or no account at all

## Edit song
- **Edit any song in your library** (liked, downloaded or on your phone): name, artists, album, year and cover
- **Covers:** swipe between the current cover, Apple Music and YouTube Music covers, or pick a picture from your phone
- **Custom lyrics:** add your own .lrc or .txt file
- **Select audio:** wrong song playing? Pick the right one. **Preview** lets you hear each result first
- **Select video:** pick the music video that shows on the player, with **Preview**, or choose None
- Your edits show everywhere: lists, player, lock screen, Discord and downloads. A downloaded song downloads again with your changes

## Mix this playlist and AutoMix (Beta)
- **Mix this playlist:** put a playlist in DJ order and shape every transition. Turn it on in **Settings → Beta features**
- **Transition editor:** set where a song ends, how long the mix is, where the next song starts, and the effect, with curves, Fx, DJ presets and six new effects. Saved for each pair of songs
- **AutoMix page:** shape the change into the next song while you listen
- Waveforms are kept on your phone, so the editor opens fast and uses less data the next time
- AutoMix can be set to **Wi-Fi only**

## Spotify
- **Spotify songs play straight from Spotify**, with no YouTube matching. **Free accounts too** (ads play in full)
- New setting: Spotify songs play from **Spotify or YouTube Music**, your choice
- With the extension added, Spotify songs are never greyed out
- **Liking a Spotify song saves it to Spotify.** Liked songs show as liked even when YouTube Music is signed out
- **Spotify albums and discography** pages
- **Sent to Spotify list:** see which listens were sent. The Send listens line says plainly On or Off
- **Local files:** match a song on Spotify by hand (for listens, Canvas and lyrics). The automatic match now handles other scripts and other artist spellings
- **Song story** works for Spotify songs
- Downloads of Spotify songs find the YouTube Music copy again when an earlier search missed

## Player
- **Shuffle and repeat** beside the skip buttons (switch in Settings and in Show on player)
- **Heart on the mini player** that shows the real liked state
- New **player menu** order, one icon per row, and a **Show on player** page with the player's switches
- **Don't play this song** in the hold menu
- **Song story** rebuilt: tiles, people orbit, artist bubbles and a share card
- Where it plays: a switch for the This phone line

## Settings
- **Nav bar:** show, hide and reorder the bottom tabs
- **Artist pages:** choose which artist page opens: the song's own service, YouTube Music or Spotify
- **Stream best quality when online:** downloaded songs stream in the best quality while you are online, and the download plays when you are offline (Settings → Downloads)
- **Customise Home** is back whole: a page in Settings, and Home's button opens the same screen as a sheet
- **Artist signatures** are on by default: a handwritten signature on artist pages when there is no logo
- A meter slider that follows your finger and snaps to each level, on every Settings page
- **Mix this playlist** is a Beta switch

## Library and downloads
- Library **keeps grid or list** when you change tabs
- Downloads: **add to queue**, **download lyrics** with the song
- Downloads waiting in line now survive the app closing, and restart by themselves
- Downloads stop early when the phone is out of space, and say so plainly

## Look
- **New app icon:** the black skull is the default, with six more skull colours. The blue skull stays as **Classic**. Glass and Neon icons are retired
- Home: a plain person icon when there is no profile photo
- Backups are named **METH-backup** (not BitChord)
- The Discord preview shows the M.E.T.H logo

## Battery and speed
- A paused player no longer wakes the phone twice a second
- The transition editor stops redrawing while music is paused
- Faster start: download records load off the main screen
- Lighter AutoMix: waveforms are only made while you look at them

## Sound
- Lossless is only shown when it really is: Bluetooth codecs like LDAC are never called lossless or bit-perfect
- Better USB DAC support: volume remembered per DAC, safer start and stop, no exclusive output on the phone speaker
- Crossfades no longer clip, and repeat-all no longer crossfades a song into itself

## Safety and privacy
- Updates are checked (digest, size and app identity) before they install
- Add-on passwords are encrypted and left out of backups
- Copy log hides signed links and passwords
- Discord and Spotify sign-in only work on their own sites
- Listen Together: safer rejoin and private party names
- Switching accounts is safe even if the app closes halfway

## Fixes
- **Opening Settings no longer crashes** (the "Song" accent colour was the cause and is removed)
- If the app does crash, it shows the crash next time with **Copy** and **Share**, so you can send it to us
- No sign-in banner on Radio
- One Discord card when Spotify plays along
- Shuffle and repeat stay on after a restart
- Android Auto, widgets, sleep timer and the queue: many small fixes

## Bug reports
If the app crashes, open it again and tap **Copy** in the crash note. Or Song menu → **Copy log**. Then post it in the M.E.T.H Discord with a short description.

## Credits
M.E.T.H is free software under the GNU General Public License v3.0. It builds on **BitChord**, **Myspoti / Orpheon**, **Melo**, **Mochy Music**, **Open-Unmix**, **Freeverb** and **BitChord-X**, and uses **Monochrome**, **Genius**, **SponsorBlock**, **MusicBrainz**, **Wikidata**, **Deezer**, **Google Gemini**, **Exportify**, **TuneMyMusic** and **artist-signature**. Full credits with links are in the 0.0.1 notes and in THIRD_PARTY_NOTICES.md.

M.E.T.H is not affiliated with, endorsed by, or connected to Spotify, YouTube, Google, Apple, Genius or Discord.

Get M.E.T.H, the newest builds and updates on Discord: https://discord.com/invite/FNmBAjxTM
