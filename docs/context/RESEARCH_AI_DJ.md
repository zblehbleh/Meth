# AI DJ research — Spotify DJ, YouTube Music Ask Music, and others

Researched 2026-11-25 for the owner's idea: an AI DJ in Kilex Music that can make queues, arrange
playlists and recommend songs, using the listener's own free AI key (see the chat of that day:
a Gemini subscription can't be used through "Sign in with Google"; a free Google AI Studio key can).
Nothing here is built yet.

## Spotify DJ (Premium, beta)
- Feb 2023 launch, English voice "X". Spanish voice 2024. French, German, Italian, Brazilian
  Portuguese voices May 2026; 75+ markets. Nine new voices and an option to silence most of the
  talk, Nov 2026.
- A session mixes favourites, songs not heard for a long time, and new releases, with short talk.
- DJ button: tap to skip to a new vibe, hold to make a request. Requests by voice (May 2025) and by
  text (Oct 2025); three suggested prompts to start. Music only (no podcasts or audiobooks).
  Android Auto "Talk to DJ". DJ button on Home (2026).
- **Prompted Playlist** (Jan 2026, US/Canada, then UK and others): describe a playlist; it is built
  from your history and trends; edit the prompt; refresh daily or weekly; share it. You can't add
  songs by hand; usage limits in the beta.
- **What people complain about** (Spotify Community): plays the same 10–40 songs again and again,
  even with thousands of artists; the same songs in the same order on another device; songs come
  back after being skipped; "just shuffle of my liked songs with talk"; not enough new artists.
  They ask for: leave out what was played lately, more discovery, respect skips.

## YouTube Music "Ask Music" (Premium, Gemini, Sept 2026)
- Grew out of the 2024 "AI radio" test. A chat sheet: ask in your own words by voice or text.
- Makes mixes and playlists from a mood, activity or idea (with a cover and description; can be
  saved and refreshed), recommends new artists and podcasts, talks about your listening history
  (top songs, artists), answers music facts and artist backstories. Doesn't stop what's playing.
- Only official music (no AI songs, voice clones or unofficial remixes). Phones only. Premium only.
- Uses your query, history, what's playing, what's on screen and Google Search. Conversations may
  be read by reviewers and kept up to 3 years.
- **What people complain about** (Play Store reviews): the Ask Music / Gemini button replaced
  Search and voice search; AI answers when they wanted a plain search; it misreads band and artist
  names; slow; no way to turn it off; button tapped by accident; some threaten to leave.
  Reviewers: stations don't show in Speed dial; some picks don't make sense.

## Others
- Amazon Music **Maestro**: prompt (text, voice, emoji) → playlist; beta in the US, all tiers.
- Deezer **Playlist with AI**: prompt → playlist, includes songs you never played; beta for 5%.
- Apple Music: reports disagree (a "Playlist Playground" beta vs. "no AI playlists yet").

## What Kilex could build (an AI extension, like spotify.kxt)
Same rules as Spotify: no AI code in the app; an extension file with the listener's own free key.
1. **Ask** — a sheet like Ask Music, opened from its own button. Never replaces Search; can be
   turned off.
2. **DJ session** — favourites + forgotten songs + new ones from both services, short lines between
   songs read by the phone's free voice (talk can be turned off).
3. **Fix what people hate** — remember what the DJ played this week and leave it out; a skip means
   "not again this session"; a "more new artists" switch.
4. **Requests** — "chill Bongo Flava for studying", by text or voice. Music only.
5. **Prompted playlists** — saved, refresh daily/weekly, prompt editable, songs can be added by hand
   (Spotify doesn't allow that); save to YouTube Music or Spotify (create already works).
6. **Arrange a playlist** — sort by mood or energy, remove doubles, split into smaller lists, name it.
7. **Why this song?** — one line on why the DJ picked it. Facts and backstory: the Song story
   (Genius) already exists.
8. The AI only names songs; Kilex finds them on YouTube Music (the matcher). A song it can't find
   is skipped. Only song and artist names are sent to the AI, not the account.

Sources: Spotify Community threads on DJ repeats; Spotify newsroom (ai-dj tag, 2025-05-13 voice
requests, 2026-01-22 Prompted Playlist); TechCrunch 2026-01-22 and 2026-09-23; TechRepublic on DJ
voices; YouTube Music Help "Ask Music" (answer 17090260); unstar.app review roundup (Nov 2026);
Android Authority YouTube Music trial; Amazon Maestro and Deezer coverage (TechCrunch, TechRadar).
