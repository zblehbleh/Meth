# app/ — the Android phone app

Read `/AGENTS.md` first. Map: `docs/context/ARCHITECTURE.md`.

- `MainActivity.kt`: the only activity. `BitChordApp` is at the 64 KB method limit, so add new code as
  separate top-level composables or files and call them from it.
- `ui/MainViewModel.kt`: screen state. Asks `Hub.get()` (MusicHub) where to read and write; never
  talks to a service's code directly.
- `extension/`: the extension host. If you add an `ExtensionService` method, also add it to
  `ExtensionCalls` and to the `waiting()` proxy in `ExtensionHost`.
- `playback/`: `PlaybackService` (ExoPlayer), `Autoplay` (up next, vibe stations).
- Settings keys for Kilex start with `kilex_sources_` (`data/settings/AppSettings.kt`).
- Strings: `src/main/res/values/kilex_strings.xml`; write `\'` for apostrophes.
- Tests: `src/test/`.
