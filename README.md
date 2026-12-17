<div align="center">
  <img src="assets/meth/meth-logo.svg" width="104" alt="METH logo">
  <h1>METH</h1>
  <p>An Android music player with interchangeable sources.</p>

  [![Download METH](https://img.shields.io/badge/Download-Android-28222f?style=for-the-badge&logo=android&logoColor=white)](https://github.com/zblehbleh/Meth/releases)
  [![Release asset downloads](https://img.shields.io/github/downloads/zblehbleh/Meth/total?style=for-the-badge&label=Release%20downloads&color=7255a5)](https://github.com/zblehbleh/Meth/releases)
</div>

## A music player you can make your own

METH is an open-source Android music player built around a simple queue, a flexible library, and interchangeable music sources. Play files stored on your phone or listen through YouTube Music. Add Myspoti when you want another library or another way to discover music.

- Build playlists, start a radio from a song, and let autoplay keep the queue moving.
- Save tracks for offline listening and follow synced lyrics where available.
- Choose gapless playback, crossfade, or shape the next transition with the experimental AutoMix editor.

## Use one service or both

The core app handles playback, the queue, downloads, and the player. Extensions connect additional services, and playback sources can be arranged separately. Installing Myspoti gives you another option without having to move your queue or replace your default service.

| What you want to change | Where to change it |
| --- | --- |
| Show one service or both on Home, and choose where Likes are saved | **Settings → Sources** |
| Choose which service recommends what plays next | **Settings → Sources** |
| Choose where Search opens or whose artist page a song opens | **Settings → Sources** |
| Prefer certain playback sources | Set their order in **Settings → Sources** |
| Choose the source for the current song | Open **Play from** in the player |

## Install on Android

1. Open [METH Releases](https://github.com/zblehbleh/Meth/releases) and download a release APK. Choose **universal** if you’re unsure which Android architecture your device uses.
2. Install the APK. For an update, use the same signing channel as your installed copy.
3. For Myspoti, download the matching `.kxt` from that release. Open **Settings → Extensions → Add**, select the file, then connect your account under **Settings → Accounts** when prompted.

## Support

Use **Settings → Support → Export diagnostics** to save or share a report when you hit a bug. Include what you were doing, what you expected, and what happened. [Report an issue](https://github.com/zblehbleh/Meth/issues)

## Build from source

The manual Android workflow publishes signed release APKs and the matching Myspoti extension. Publishing requires the existing release-signing secrets. For a local build, use the SDK and Java setup from the [Android build workflow](.github/workflows/android.yml).

```sh
./gradlew :app:assembleProdDebug :app:assembleProdRelease :extension-spotify:packageExtension
```

## Credits and rights

METH is based on BitChord. It adapts the Monochrome lossless source from Mochy Music and draws inspiration from its transition editor. The optional extension draws on Myspoti. [BitChord](https://github.com/kushagrasinghx/BitChord) · [Mochy Music](https://github.com/realidkroo/Mochy-Music) · [Myspoti](https://github.com/kota-zo/myspoti)

METH does not own or host the services, music, artwork, or lyrics available through its sources. Use content you have permission to access and follow the terms of any service you connect. METH is distributed under the GNU General Public License. [License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)
