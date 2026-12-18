# shared/ — logic without Android (Kotlin Multiplatform)

Read `/AGENTS.md` first. Map: `docs/context/ARCHITECTURE.md`.

- `commonMain`: pure Kotlin. Models (`data/model/`), `Provider` + `Capability`, `SourceSettings`,
  `data/hub/` (MusicHub, HomeLayout, MoodMerge), and the extension contract (`extension/ExtensionApi.kt`).
- `jvmSharedMain`: network code. `YtMusicRepository` + `innertube/` (YouTube Music),
  `data/spotify/` (match cache, importer, BitChord's Spotify library reader), `data/genius/`, `playback/QueueVibe.kt`.
- The Spotify extension compiles against this module, so changing a model it uses means rebuilding the kxt.
- Tests: `src/commonTest`, `src/jvmTest` (`:shared:jvmTest`). Defaults in `MusicHub` are tested.
