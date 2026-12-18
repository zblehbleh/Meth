# Plan: new compact menus and onboarding (owner decision, 2026-11-29)

Read this before you touch any menu, sheet or the welcome screens. Nothing here is built yet.

## What the owner decided

- **Keep the app's current UI.** Screens, Home, Library, Search, Explore, Radio, player, nav bar and
  the liquid-glass look all stay as they are. Do **not** use the page designs from the whole-app mock
  (Library, Search, Explore, artist page and so on). The owner first said "remove liquid glass", then
  took it back: keep it.
- **Take only the compact menus (bottom sheets and small popups) and small pages such as Speed & pitch**
  from the mocks. The owner called them "top notch".
- **Replace, don't add.** Each new menu takes the place of the old one in the code. The old composable
  is deleted, and every caller uses the new one. There must never be two versions of one menu.
- **Same menu everywhere.** If a menu opens from Home, Library, Search, the player or a playlist page, it
  is the same composable with the same look. Find every caller before you change one.
- **Every feature stays.** A new menu must keep every action the old one had, and the same rules (for
  example, Spotify rows only when the extension is on; account actions hidden when signed out).
  Settings keep their meaning (see `memory`/DECISIONS).
- **Settings:** keep the in-app Settings (the 2026-11-28 redesign) and refine it. Do not copy the mock's
  Settings pages.
- **Share:** keep what Share does today. Restyle its sheet to match the new menus.
- **Save to playlist:** the owner liked it but asked "where can I filter it?" Add a search box at the
  top that filters the list as you type.
- **Faster:** menus must open instantly. Load lists (playlists, accounts) from what is saved on the
  phone first, then refresh.
- **Next build:** onboarding (the welcome screens mock) plus these compact menus. One APK for both.

## Where the designs are

- `docs/design/meth-app-mock.html`: the whole-app mock. Open it in a browser. Use **"Open a page…"**
  under the phone to jump to a menu. Hold a song for the small popup, tap "…" for the full song menu.
  The "Spotify extension" switch shows each menu without Spotify.
- `docs/design/meth-home-mock.html`: the Home mock. Customise Home (Rows / Moods / Look), account
  sheet and "Show all" list sheets are here (tap the avatar, the Customise button, a shelf title).
- `docs/design/meth-onboarding-mock.html`: the welcome screens.
- `docs/design/approved-menus/*.png`: screenshots the owner sent of the menus they approved (light
  theme). These are the target look; the dark theme is the same shapes on dark cards.

## The look (shared by every menu)

Build these parts once (one Kotlin file in `ui/components/`, for example `MethSheet.kt`) and use them
in every menu. Check the existing `IosMenuRow`, `ActionRow` and `CompactTrackRow` first; extend them
instead of making copies.

- **Sheet:** floats 8 dp in from the screen edges and the bottom, corners 34 dp, background the card
  colour (dark `#1A1A1C`, light white), grab handle 38×5 dp on top, max 86% of the screen height.
- **Header row:** round grey button on the left (X to close, or ‹ back when it is a second step), title
  centred and bold 17 sp, round button on the right (X, or a black ✓ to save). A song/playlist/artist
  menu has the item on top instead: cover 52 dp, name, subtitle, X.
- **Grouped cards:** rows 54 dp high inside a rounded card (`--card2`), thin dividers, icon on the
  left, text, then the value or chevron or switch on the right. Gaps of 10 dp between cards. Red text
  for a destructive row (Don't play this artist, Delete).
- **Three tiles:** a row of three square-ish tiles (icon over label) for the top actions
  (Play next / Save to playlist / Share; Play / Shuffle / Share).
- **Main button:** full-width pill, black in light theme and white in dark theme, at the bottom
  (Create, Invite a friend, Import, New playlist).
- **Service dots:** small YouTube Music (red) and Spotify (green) logos at the right end of a row show
  where something lives. Spotify dots only when the extension is on.
- **Small note** under a card in grey 12 sp (for example "Skipped in playlists, radio, Autoplay and the DJ.").
- **Popup (hold):** the small frosted popup at the finger: three icons on top (Play next, Like,
  Share), then rows, then "More…" which opens the full sheet.
- **Second steps** slide inside the same sheet with a ‹ back button (Save to playlist → New playlist),
  never a dialog on top of a sheet.

## Each menu: what replaces what

Names on the left are the mock's. Files are the current code that must be replaced (deleted once the
new one is wired). Check every caller with a search before you delete.

| Mock menu (screenshot) | Current code | Notes |
|---|---|---|
| Song menu: hold popup + full sheet (mock "Open a page… → Song menu") | `ui/components/SongActionsMenu.kt` (`SongActionsMenu`) | Keep every action and the signed-out rules. Full sheet: song on top, 3 tiles, grouped cards (queue/like/download/radio; album/artist/story/credits; switch source/open in Spotify). Hold opens the popup first. The player's "…" adds the player rows (speed, sleep, play from, output, lyrics). Sleep timer (`SleepTimerPicker`, in the same file) moves into the new sheet as a second step. |
| Playlist / album menu (12) | `ui/components/BrowseActionsMenu.kt`; Library's `FrostedFolderMenu` / `FrostedSortMenu` in `MainActivity.kt` | One menu for every playlist and album, from Home, Library, Search and the page itself. Sort and folder menus: restyle in the same parts. MainActivity is full; move them out into new files. |
| Artist menu (13) | `ui/components/ArtistMoreButton.kt` and the artist rows in `SongActionsMenu.kt` / `DetailScreen.kt` | Artist radio, Share, Copy link, Go to artist on Spotify (extension only), Don't play this artist (red) with the note. |
| Save to playlist (07) | `ui/components/PlaylistPickerSheet.kt`, `ui/components/QueuePlaylistPicker.kt` | One sheet for both (song and queue). Add the **search box**. Service dot on each row. "New playlist" button at the bottom opens the form inside the sheet. |
| New playlist (08) | `NewPlaylistForm` in `PlaylistPickerSheet.kt`, the New playlist page in `ui/library/MethNewButton.kt` | Big "Name it" field in the middle, YouTube Music / Spotify switch (Spotify only with the extension), Who can see it (opens a small step), Collaborate switch, Create pill. One form used from both places. |
| New (Library + button) | `NewSheet` in `ui/library/MethNewButton.kt` | Restyle into the tiles look: YouTube Music tiles (Playlist, Collaborative, Taste match, Mix, Import) and Spotify tiles (Playlist, Collaborative, Blend). |
| Taste match (09), Blend (10) | `TasteMatchPage` in `MethNewButton.kt` and the Spotify blend path | Two circles, short text, Invite a friend pill, link row with Copy. |
| Import (11) | `ui/components/SpotifyImportAlert.kt` and the import page in `MethNewButton.kt` | Link field with Paste, "Pick a CSV file" row, Import pill. |
| Customise Home: Rows / Moods / Look (01–03) | `ui/screens/CustomiseHomeScreen.kt` (a full page today) | Becomes a sheet with three tabs and a ✓. Rows: drag handle, name, service dot, switch (Kilex DJ row on top). Moods: drag to reorder chips. Look: card size, theme, Home from, logos on titles, mood colour, greeting. **Every option on today's page must be in the sheet**; same settings keys. Home behind updates live. Delete the old page and its route in `AppNavigator.kt`. |
| Customise Radio (14), Customise Explore | `ui/screens/RadioCustomise.kt` (`RadioCustomiseSheet`), `ExploreCustomiseSheet` in `ExploreScreen.kt` | Same look as Customise Home Rows. |
| Account sheet (04) | `ui/components/AccountProfileSelector.kt`, the avatar menu in `ui/components/FrostedTopBar.kt` | Name on top, big avatar **with the red ring (owner: keep it)**, "YouTube Music and Spotify signed in", rows: Your profile, Settings, History, Customise Home, Switch account. |
| "Show all" list sheet (05, Jump back in) | today "Show all" opens a page | Owner liked it but the words were unclear. Ask before replacing the page. |
| Sing (06 and the Sing sheet) | `ui/components/SingSheet.kt` | Off state: mic, one line, Sing (Beta) switch, "Also in Settings → Beta". On state: Sing now, How (Karaoke/Duet/Original), Sound, Singer's voice slider, mic button switch, AI voice remover. |
| Speed & pitch, Slowed + reverb | `ui/components/SongSoundPanel.kt` (`SongSoundSheet`) | Mock: song menu → Speed. Presets as chips, two sliders, Reset. |
| Play from (audio details) | `ui/components/PlayFromSheet.kt` | Mock: player quality line. Keep the pipeline facts; same card look. |
| Output | `ui/player/AudioOutputSheet.kt` | Mock: player Output button. |
| Lyrics source, Timing | `ui/player/LyricsProviderSheet.kt`, `ui/player/LyricsOffsetSheet.kt` | Mock: lyrics chips. |
| Comments / Moments | `ui/player/PlayerTalk.kt` (`CommentsSheet`) | Two tabs, heart and reply on one line, input pill with send. |
| Song story, Credits | `ui/player/SongStory.kt` (`SongStorySheet`) | Sheet look only; the player stays as it is. |
| Share (song, lyrics) | `ui/player/AndroidLyricsShareSheet.kt`, `LyricsShareSheet`, `ui/replay/ReplayShareSheet.kt` | Keep today's features; restyle the sheet shell, buttons and line picker. |
| Listen Together sheets | `ui/screens/ListenTogetherSheets.kt` (`CreatePartySheet`, `InviteSheet`, `JoinPartySheet`, `JoinConfirmSheet`), `ListenTogetherMembersSheet` | Sheet shell and pill buttons. |
| Mix builder | `ui/library/MixBuilder.kt` (`MixBuilderSheet`) | Chips with faces, sliders, Make it pill. |
| Edit order | `EditOrderSheet` in `ui/screens/KilexLibrary.kt` | Rows with red minus and drag handle. |
| Smaller ones | `VideoQualitySheet`, `DjSetupSheet`, `QuickEditSheet`, `MonochromeSheet`, `CastDialog`, `SongInfoDialog`, `AppLanguageDialog`, `TranslationLanguageDialog`, `UpdateAvailableDialog` | Same sheet shell, so the whole app matches. Dialogs become sheets only where it is simple. |

## Context menus in detail (planned 2026-11-30, waiting for the owner's OK)

Rule: the actions people use most sit on top as big tiles or first rows. Rare ones go lower.
Red rows at the very bottom. Every action that works today stays; the list below says where each goes.
"(new)" marks an action that the mock has and the app does not have today.

**1. Song: hold popup** (hold any song row, on any screen). Small frosted popup at the finger.
- Top icons: Play next, Like, Share.
- Rows: Add to a playlist, Add to queue, Start radio | Go to album, Go to artist, Song story | More… (opens 2).

**2. Song: full sheet** (the ⋮ on a row, and More… from the popup). Song cover, name and artist on top.
- Tiles: Play next, Save to playlist, Share.
- Card A (play): Add to queue, Like / Remove from Liked (service dots), Dislike, Download / Remove download, Start radio.
- Card B (go): Go to album, Go to artist, Song story, Song info (credits).
- Card C (source, only when it applies): Switch source / Upgrade quality, Convert to video / audio,
  Go to artist on {service}, Copy link.
- Card D (rare): Save cover art, Remove from cache, Upload to WebDAV, Remove from history.
- Red: Remove from this playlist, Don't play this artist (with the grey note).

**3. Song: player ⋯ sheet.** Same as 2, plus on top:
- Tiles: Speed & pitch, Sleep timer, Sing (Beta).
- Card: Save queue as playlist, Automix overview, Lyrics timing, Equaliser (opens today's equaliser setting).
- Then cards A–D and red rows from 2. Copy log stays last, small and grey.
- Sleep timer and Speed & pitch open as second steps inside the same sheet (mock tiles and sliders).

**4. Playlist / album / mix sheet** (hold a shelf card, ⋮ on a row, the page's ⋯). Cover on top.
- Tiles: Play, Shuffle, Share.
- Card: Play next, Add to queue, Download all / Delete download, Like all / Save to library, Add to playlist, Start radio (new).
- Card (own playlist only): Edit details (rename, cover), Reorder, Invite collaborators.
- Card: Pin / Unpin, Open (only when not already on the page).
- Red: Delete playlist, Don't play this artist (albums).

**5. Artist sheet** (artist page ⋯, hold an artist card). Photo on top.
- Tiles: Artist radio, Share, Copy link.
- Rows: Go to artist on {other service}.
- Red: Don't play this artist (note: skipped in playlists, radio, Autoplay and the DJ), Block (with today's confirm).

**Sign-in rule for every new menu (owner, 2026-11-30).** An action shows when the service the item belongs
to is signed in, not only YouTube Music. Spotify-only users get Like, Add to playlist, Save to library
through Spotify. A YouTube Music song liked by a Spotify-only user: find it on Spotify and like it there;
no match → save on the phone (choice A). Remove the scattered "signedIn || extension" patches. List every
blocked place outside the menus (Home sign-in banner, page buttons) in a report for the owner.

**6. Sort and folder menus** (Library). Keep them as the small popup from 1, same look. Moved out of MainActivity.

Not changed: the pick-several bars (playlist, queue, local folder). They are bars, not menus.
Dead code: `AccountChannelDialog` (no caller) — deleted 2026-11-30.

## Onboarding

**Built 2026-11-30** (commit 60c9af1f): `ui/onboarding/OnboardingScreen.kt`, `WelcomeArt.kt`, `WelcomeVideo.kt`,
clips in `app/src/main/res/raw/meth_welcome_*.mp4`. Live parts were not needed: the owner's own screen
recordings play in the phone frames. The notes below are kept for history.


- Design: `docs/design/meth-onboarding-mock.html`. Screens: All your music, one app → Sing along →
  Know the song → What's your name? → Bring your music (sign in to YouTube Music, then Spotify) →
  Add an extension → All set, {name}.
- Still to ask the owner: should the feature screens show live parts of the app or short videos?
- Replace today's welcome flow (find it from `MainActivity` / the first-run check in `AppSettings`).
  Without the extension, "Add an extension" is a skip-able step and nothing else mentions Spotify.

## Added by the owner (2026-11-29, after the plan)

- **Mood chips order (Customise Home → Moods).** Today the chips can only be held and dragged on Home.
  In the Moods tab: drag to reorder (as in the mock), plus a simple choice on top:
  **YouTube Music first / Spotify first / Custom**. Picking a service first reorders the chips at once;
  Custom keeps the listener's own mixed order. Without the extension the choice is hidden.
- **Recommendations switch near the music.** Settings → Music services → "Recommendations"
  (YouTube Music / Spotify) works and clears the queue's suggestions well, but it is buried and slow.
  Put the same setting (same key, `MusicHub` routing) as a quick switch in the queue (next to the
  Autoplay / Up next part) or the player. Make the switch fast: show the new suggestions as soon as
  the first ones arrive. A "Both" blend is wanted if it can be done well; check before promising it.
- **Song story as cards.** The story box on the player's top left covers the screen. Use the mock's
  story cards stacked under the player (About the artist with photo and Follow, Credits with Show all).
- **Tablet.** Use the wide screen properly (for example the player and its story side by side).

## Order of work

1. Shared sheet parts (`MethSheet.kt`): shell, header, grouped card, row, tiles, pill, service dots, popup.
2. Song menu (popup + sheet) and every caller. Then playlist/album and artist menus.
3. Save to playlist (+ search), New playlist, New, Taste match, Blend, Import.
4. Customise Home sheet (delete the page), Customise Radio and Explore.
5. Account sheet, Sing, Speed & pitch, Play from, Output, lyrics sheets, comments, story, share,
   Listen Together, Mix builder, Edit order, the smaller ones.
6. Onboarding.
7. Search the code for every old composable name above: none should be left. Run the build and tests
   (AGENTS.md), then one prodDebug APK for the owner.

## Checks before handing over

- Every menu works with and without the extension (no Spotify rows, dots or tiles without it).
- Dark and light theme.
- Signed out of YouTube Music: account rows hidden as today.
- Holding a song in Home, Library, Search, playlist, album, artist, queue, history, downloads: all open
  the same popup and sheet.
- Nothing from the old menu is missing (compare the old file's actions list before deleting it).
- No new strings outside `kilex_strings.xml` / shared `strings.xml`.
