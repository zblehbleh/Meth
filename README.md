<div align="center">
  <img src="assets/meth/meth-icon.png" width="176" height="176" alt="METH’s white skull with headphones on a black background">
  <h1>METH</h1>
  <p><strong>A YouTube Music-first client for Android.</strong></p>
  <p>Stream music from YouTube Music, play local files, and add Myspoti if you want a second service.</p>
  <p>
    <a href="https://github.com/zblehbleh/Meth/releases"><img alt="Download for Android" src="https://img.shields.io/badge/Download-Android-25202b?style=for-the-badge&amp;logo=android&amp;logoColor=white"></a>
    <a href="https://discord.gg/JZdxmfhqMX"><img alt="Join the METH Discord server" src="https://img.shields.io/badge/Join-Discord-5865F2?style=for-the-badge&amp;logo=discord&amp;logoColor=white"></a>
    <a href="https://github.com/zblehbleh/Meth/releases"><img alt="Total GitHub release asset downloads" src="https://img.shields.io/github/downloads/zblehbleh/Meth/total?style=for-the-badge&amp;label=Release%20downloads&amp;color=7255a5"></a>
    <a href="https://github.com/zblehbleh/Meth/stargazers"><img alt="GitHub stars" src="https://img.shields.io/github/stars/zblehbleh/Meth?style=for-the-badge&amp;logo=github&amp;label=Stars&amp;color=d5aa53"></a>
  </p>
  <p>
    <a href="#screenshots">Screenshots</a> ·
    <a href="#what-you-can-do">Features</a> ·
    <a href="#pick-what-each-source-does">Sources</a> ·
    <a href="#get-started">Install</a> ·
    <a href="#compatibility-and-limits">Compatibility</a> ·
    <a href="#support">Support</a> ·
    <a href="#credits-and-license">Credits</a> ·
    <a href="#star-history">Star history</a>
  </p>
</div>

## Screenshots

<div align="center">
  <table>
    <tr>
      <th>Home</th>
      <th>Customise Home</th>
    </tr>
    <tr>
      <td><a href="assets/meth/screenshots/home.jpg"><img src="assets/meth/screenshots/home.jpg" width="208" alt="METH Home with mood filters, Speed dial, and recently played music"></a></td>
      <td><a href="assets/meth/screenshots/customise-home.jpg"><img src="assets/meth/screenshots/customise-home.jpg" width="208" alt="Customise Home with both services selected and toggles for individual sections"></a></td>
    </tr>
    <tr>
      <th>Queue and Autoplay</th>
      <th>Source settings</th>
    </tr>
    <tr>
      <td><a href="assets/meth/screenshots/queue.jpg"><img src="assets/meth/screenshots/queue.jpg" width="208" alt="Now Playing with an open queue of Autoplay recommendations and playback controls"></a></td>
      <td><a href="assets/meth/screenshots/sources.jpg"><img src="assets/meth/screenshots/sources.jpg" width="208" alt="Settings for choosing where recommendations, Home, Search, Explore, and Radio come from"></a></td>
    </tr>
  </table>
</div>

## What you can do

| Feature | In the app |
| --- | --- |
| **Discover music** | Browse Home by mood, search your library or a connected service, or start a radio from a song. Customize which sections appear on Home. |
| **Build a library** | Play files already on your phone, organize tracks into playlists, and save supported tracks for offline listening. |
| **Manage the queue** | Rearrange tracks, use shuffle and repeat, or let Autoplay pick similar music when the queue runs out. |
| **Customize the player** | Choose a player layout and artwork treatment, follow synced lyrics when available, and set a sleep timer. |
| **Shape transitions** | Switch between gapless playback, crossfade, and the experimental AutoMix editor. |
| **Listen together** | Host or join a Listen Together party to keep playback in sync with friends. |
| **See your listening habits** | Replay turns your listening history into summaries and shareable cards. Optional Google Drive backup can bring Replay history together across devices. |

## Pick what each source does

YouTube Music is the built-in streaming source. The app handles the player, queue, library, and downloads. Myspoti is a separate, optional extension. Open **Settings → Sources** to set up each part independently. For example, show both services on Home, start Search in your library, and let YouTube Music pick what plays when your queue ends.

| Control | What you can choose |
| --- | --- |
| **Home** | Show YouTube Music, Myspoti, or both. Use **Customise Home** to choose which sections appear. |
| **Likes** | Send likes to either service or both when the track is available. |
| **Search** | Open on YouTube Music, Myspoti, or your local library. |
| **Artist pages** | Follow the song's service or always open one service. |
| **Explore, Radio, and Up Next** | Choose where Explore and Radio open, and separately choose which service supplies Autoplay recommendations. |
| **Playback** | Order your preferred sources in **Settings → Sources**. Use **Play from** for an individual track when alternatives are available. |

## Get started

1. Download an APK from the newest entry on [METH Releases](https://github.com/zblehbleh/Meth/releases). For most users, pick the APK without an architecture suffix. That is the universal package for the supported ARM architectures. The debug APK is for development.
2. Open the APK on your Android phone. For an update, use a build signed with the same key as your installed copy.
3. To add Myspoti, download the `.kxt` from the same release. Open **Settings → Extensions → Add**, select the file, then connect your account under **Settings → Accounts** if prompted.
4. Open **Settings → Sources** to decide which service handles each part of the app.

## Compatibility and limits

- **Devices.** Releases are for Android phones running Android 8 or later, with ARM64 and 32-bit ARM packages. There are no iOS, desktop, TV, or Wear OS builds.
- **Online services.** Streaming and recommendations need an internet connection. Catalog availability, audio quality, lyrics, and animated artwork vary by track and source. Some features need a connected account.
- **Offline and backups.** Offline listening uses local files and previously saved tracks. Google Drive backup is optional, requires Google Play services, and excludes passwords and sign-ins.
- **Content and rights.** METH is an independent player and does not own or host the music, artwork, or lyrics surfaced by its sources. Rights remain with the respective owners. Access content you have permission to use and follow the terms of connected services.

## Support

If something breaks, open **Settings → Support → Export diagnostics**. The report includes device and playback settings, recent error types, and the last crash stack when available. It excludes account details, listening history, and raw logs. Share what you were doing, what you expected, and what happened. [Report an issue](https://github.com/zblehbleh/Meth/issues) · [Join the Discord](https://discord.gg/JZdxmfhqMX)

## Build from source

The repository contains the Android app, shared Kotlin and Compose modules, and the Myspoti extension. Use the Java and Android SDK setup from the project workflow to build a local debug APK. [Android workflow](.github/workflows/android.yml)

```sh
./gradlew :app:assembleProdDebug
```

The manual Android workflow builds the APKs and the matching `.kxt`. Publishing signed release APKs requires the configured release-signing secrets.

## Credits and license

METH is based on BitChord. It adapts the Monochrome lossless source from Mochy Music and takes inspiration from its transition editor. The optional extension draws on Myspoti. [BitChord](https://github.com/kushagrasinghx/BitChord) · [Mochy Music](https://github.com/realidkroo/Mochy-Music) · [Myspoti](https://github.com/kota-zo/myspoti)

METH is distributed under the GNU General Public License. [License](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md)

## Star history

<a href="https://www.star-history.com/?repos=zblehbleh%2FMeth&amp;type=timeline&amp;legend=bottom-right">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/chart?repos=zblehbleh%2FMeth&amp;type=timeline&amp;theme=dark&amp;legend=bottom-right">
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/chart?repos=zblehbleh%2FMeth&amp;type=timeline&amp;legend=bottom-right">
    <img alt="Chart of METH’s GitHub stars over time" src="https://api.star-history.com/chart?repos=zblehbleh%2FMeth&amp;type=timeline&amp;legend=bottom-right">
  </picture>
</a>
