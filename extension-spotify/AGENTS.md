# extension-spotify/ — the Spotify extension (spotify.kxt)

Read `/AGENTS.md` first. Map: `docs/context/ARCHITECTURE.md` §4.

- `SpotifyExtension.kt` implements `ExtensionService` (contract in `shared/.../extension/ExtensionApi.kt`).
  Bump `VERSION` here and `extensionVersion` in `build.gradle.kts` when it changes.
- `SpotifyGql.kt`: Spotify GraphQL using the sp_dc session from the app's Settings → Accounts.
- `app/myspoti/`: Spotify readers from Myspoti (GPL-3.0). Keep their headers.
- Everything from the app is `compileOnly`: the extension runs on the app's own copy of shared code.
- Build: `./gradlew.bat :extension-spotify:packageExtension` → `build/outputs/extension/spotify.kxt`
  (signed with `extension-signing.key` at the repo root, never committed).
- Tests: `src/test/` (`:extension-spotify:testDebugUnitTest`).
