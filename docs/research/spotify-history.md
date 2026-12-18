# Sending what you play in METH to your Spotify history

Research, 2026-11-27. Nothing is built yet. You decide.

## The short answer

- **Spotify has no official way to add songs to your history.** Its public API can only read
  "Recently played", not write to it. The only way to get a song into your history, Wrapped and
  "Your top artists" is for Spotify itself to stream it on your account for at least 30 seconds.
- **The Kilex app already solved this, and it worked.** You saw the songs in your Spotify history
  (October 26). It played the same song **muted, at low quality** on Spotify while you listened
  to it in the app. Kilex called it the "Connect mirror".
- **The cheapest real way is the same mirror, but without the hidden web page.** The Kilex app also
  has a "native engine" that streams from Spotify straight into a small muted player, with no
  browser inside. It is much lighter than the hidden Web Player. It was never tested on a phone, so
  step one is a test.
- **The way that costs almost nothing is one I won't build.** That way sends Spotify fake
  "I played this" messages with no audio. Spotify calls that an artificial stream. It breaks their
  rules, they can spot it because no audio was ever downloaded, and it can get the account blocked.

## The four ways, side by side

| Way | Goes into history and Wrapped | Battery | Data | Works today | Verdict |
|---|---|---|---|---|---|
| 1. Hidden Spotify Web Player, muted (what Kilex shipped) | Yes, proven | Highest: a full web page running in the background | About 1 MB per minute (Spotify's lowest web quality is 128 kbps) | Yes, in Kilex | Works, but heavy |
| 2. Native engine, muted (Kilex `engine` + `engine-android`) | Yes, same messages as the Web Player | Low: one small muted player, no web page | About 1 MB per minute | Built in Kilex, never run on a phone | **Recommended. Test first** |
| 3. Fake play messages, no audio | Maybe, until Spotify notices | Almost none | Almost none | No | **No**: against Spotify's rules, risks the account |
| 4. No history, but the songs go into a private Spotify playlist "Played in METH" | No (not in Recently played or Wrapped) | Almost none | Almost none | Easy, uses what the extension already has | Safe extra that helps recommendations a little |

## How way 2 works (in plain words)

1. When a Spotify song starts in METH (it came from Spotify, so we know its Spotify id), the
   extension asks Spotify to play the same song on a hidden "METH" device on your account.
2. Spotify sends the audio. The small player plays it with the volume at zero. You still hear
   METH's own audio (YouTube), exactly as now.
3. After 30 seconds Spotify counts the listen. At the end of the song it gets the normal "song
   finished" report. That's what puts it in history, Wrapped and your top artists.
4. Pause, skip and seek in METH do the same on the hidden device, so the counts match what you
   really heard.

## How to keep it light

- **Off by default.** When it's off, nothing runs and nothing downloads.
- **Spotify songs only.** YouTube-only songs have no Spotify id, so nothing is sent.
- **Only while you're really listening.** It stops when METH pauses, and it never plays on its own.
  One listen in METH equals one listen on Spotify, never more. That keeps it on the "real
  listening" side of Spotify's rule.
- **Wi-Fi only option**, because about 60 MB per hour on mobile data is too much for many people.
- **Start it with the song, not before.** Nothing is loaded early, so a quick skip costs only a few
  seconds of data.
- **Free accounts get ads on Spotify's side.** The mirror is muted, so you hear nothing. Ads are
  never blocked or skipped: a muted ad just runs out, and the mirror waits for it to finish (Kilex
  did the same).

## Risks, honestly

- It's not an official Spotify feature. Spotify could change its servers, and the mirror would
  stop until we fix it, like any other Spotify change.
- Spotify's rules forbid "artificially increasing play counts". Here every Spotify listen matches
  a song you chose and really listened to (just through YouTube's audio), so it follows your real
  listening. Kilex ran this way. Still, it's an unofficial app, so a small account risk stays.
- Data: about 1 MB per minute while it's on.

## What I'd do, if you say go

1. Port Kilex's native engine into `extension-spotify/` (all Spotify code stays in the extension).
2. Add a test button that plays one song muted. On the phone, check that the song shows up in
   Spotify's Recently played. The part we don't know yet: whether Spotify accepts the phone's
   Widevine licence (DRM).
3. If that passes, connect it to METH's player (play, pause, skip, seek). Add the switch in
   Settings → Extensions: "Send listens to Spotify", off by default, with a Wi-Fi only option.
4. If Spotify refuses the phone's Widevine, fall back to way 1, the hidden Web Player. It's
   proven but heavier.

Way 4 (the "Played in METH" playlist) is small and safe. It can be added any time, with or without
the others.

## Sources

- Kilex notes: `music-app-stable/docs/api/NATIVE-PLAYBACK.md` (what makes a listen count; the
  native engine) and `docs/CHANGELOG-full.md` ("Connect mirror for extension sources").
- [Spotify Web API: Get Recently Played Tracks](https://developer.spotify.com/web-api/console/get-recently-played): read only.
- [Spotify community: tracks played with the Web Playback SDK don't appear in recently played](https://community.spotify.com/t5/Spotify-for-Developers/Tracks-played-with-Web-Playback-SDK-don-t-appear-in-recent/td-p/5386327)
- [Spotify User Guidelines](https://www.spotify.com/in-en/legal/user-guidelines/): no artificially increasing play counts.
- [Spotify for Artists: artificial streaming](https://artists.spotify.com/artificial-streaming): "a stream that doesn't reflect genuine user listening intent".
- [Spotify Developer Policy](https://developer.spotify.com/policy/)
