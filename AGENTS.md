# AGENTS.md — read this first

This file is for any AI coding tool (Claude, Codex, Cursor, Gemini, Copilot…) working on this repo.
Read it whole. Then open `docs/context/START_HERE.md`, which links to everything else. Load the other
files only when you need them.

## What this is

**Kilex Music** is an Android music app (Kotlin, Jetpack Compose, Media3/ExoPlayer). It is built on
**BitChord**, a YouTube Music player, with **Spotify added as an extension** (`spotify.kxt`). The owner
signs in to both services and gets one app: YouTube Music and Spotify feed the same Home, Library,
Search and queue. YouTube is the main audio source. Spotify fills in where YouTube has no match.

- Repo: https://github.com/Baraka-kileo/kilex-music (private), branch `main`.
- Local copy: `C:\Users\Student\Documents\kilex-bitchord`, branch `kilex/main`, which tracks `origin/main`.
- Licence: GPL-3.0. Keep BitChord's and Myspoti's copyright headers. Credit them in `THIRD_PARTY_NOTICES.md`.

## Rules that keep the app from breaking

1. **Reuse, don't redesign.** BitChord's screens, theme, player, YouTube Music Home and APIs stay as
   they are. New work plugs Spotify data into BitChord's own models (`Song`, `HomeShelf`,
   `DetailPage`…), so the existing screens draw it. Only build new UI when Spotify has something
   BitChord has no place for, and use BitChord's components when you do. Never add a second copy of
   something that exists (no second Liked Songs, no second player, no second search page).
2. **No Spotify code in the app.** All Spotify logic lives in `extension-spotify/`. The app talks to it
   only through the contract in `shared/.../extension/ExtensionApi.kt`, using `Provider.EXTENSION`.
   Without the extension, the app must work fully as a YouTube Music player.
3. **The extension must never slow the app.** Every extension call runs off the main thread with a
   time limit (`ExtensionCalls`). YouTube Music never waits for the extension. Show what is saved on
   the phone first, then refresh.
4. **Change the contract in all three places.** When you add a method to `ExtensionApi`, add it to
   `SpotifyExtension`, to `ExtensionCalls`, *and* to the `ExtensionHost.waiting()` proxy. If the proxy
   misses it, calls made at start-up hang. Bump the extension's `VERSION` and `extensionVersion` in
   `extension-spotify/build.gradle.kts`.
5. **`MainActivity.kt` is full.** The `BitChordApp` composable is at the JVM 64 KB method limit. Put
   new logic in new top-level composables or files, not inside it.
6. **Strings.** App strings go in `app/src/main/res/values/kilex_strings.xml`. Shared UI strings go in
   `sharedUi/src/commonMain/composeResources/values/strings.xml`. In Android XML, write `\'` for an apostrophe.
7. **One source of truth for settings.** Sources settings are `SourceSettings` (shared) and are stored
   by `AppSettings` keys prefixed `kilex_sources_`. Routing decisions go through `MusicHub`.
8. **Tests must pass before you hand anything over.** If you change a default, update its test
   (for example `MusicHubTest`) and say so.
9. **Finish what you start.** Never leave half a feature or two competing ways of doing one thing.
   Read the whole flow first. If you can't finish, write in `HANDOFF.md` exactly what is left.
10. **Don't touch these folders** (reading is fine): `C:\Users\Student\Documents\music-app`,
    `music-app-stable`, `bitchord-reference`. They are other copies and other tools' work.
11. **Never commit** `extension-signing.key`, `keystore.properties`, `local.properties`, or `apk-test/`.
    They are gitignored. Never put the owner's e-mail or tokens in files or commits.
12. **Never force-push.** Never rewrite pushed history.

## Build

Git Bash on Windows:

```bash
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew.bat :app:assembleProdDebug -Pbitchord.bundleWear=false :extension-spotify:packageExtension :shared:jvmTest :sharedUi:jvmTest
```

- An "APK" always means this fast debug build, not the slow, small release build. It is the **prod** flavor
  (`com.meth.music`, the same package and debug key as the public release), so it installs over the owner's
  METH and keeps their data. Never hand over the dev flavor (`com.meth.music.dev`): it installs as a second app.
- The APK is at `app/build/outputs/apk/prod/debug/app-prod-arm64-v8a-debug.apk`. Copy it to
  `apk-test/<short-name>.apk` and give the owner that path.
- The extension file is at `extension-spotify/build/outputs/extension/spotify.kxt`. The owner adds it in
  Settings → Extensions. Give it to them whenever the extension changed.
- A full build takes a few minutes. Run it in the background.
- If the build fails, fix it before saying anything is done. Check the APK is new (its md5 changes).
- **Versions match.** The extension carries the app's number (METH 0.0.2 ↔ Spotify extension 0.0.2): set `extensionVersion` and `SpotifyExtension.VERSION` to the app's `bitchordVersionName` at every release. On the release page the file is named `spotify-<version>.kxt` (for example `spotify-0.0.2.kxt`); remove the older .kxt from that release. Phones take any newer .kxt on the newest release: a few seconds after the app is updated, otherwise once a day (ExtensionUpdater). Ask the owner before uploading: that page is public.
- After a **release** build (`assembleDevRelease` / `assembleProdRelease`), run
  `python scripts/check_extension_release.py prod` (or `dev`). It must say OK, or Spotify silently stops
  working in that APK (D31).

## Commit and push

```bash
git -c user.name=Student -c user.email=student@localhost commit -m "Short summary

Co-Authored-By: <your model name> <noreply@example.com>"
git push origin kilex/main:main
```

Commit small and often, after each working step. Push when a piece of work is done and built.

## How the owner likes to work

- Short, simple English. No jargon. Say what changed and what to test.
- Build what was asked, all of it, and check it works. Don't ask permission for obvious next steps.
- When something is a big change, explain the plan first in plain words.
- They test on a real phone. Give them the APK (and the kxt if the extension changed).
- Details, glossary of their typing, and design taste: `docs/context/OWNER.md`.

## Keep the context up to date (every AI, every session)

**At the start:** read this file, `docs/context/START_HERE.md`, and the last 3 entries of
`docs/context/HANDOFF.md`. Then `ROADMAP.md`.

**At the end** of a session or a big step:
1. Add an entry at the **top** of `docs/context/HANDOFF.md`: date, tool name, what you did (with
   commits), what is half-done, and what is next.
2. Update `ROADMAP.md`: move finished items to Done and add new requests to Next.
3. If you made a design choice that others must follow, add it to `docs/context/DECISIONS.md`.
4. If you added or moved an important file, update `docs/context/ARCHITECTURE.md`.
5. If a feature changed, update `docs/context/FEATURES.md`.
6. Add the owner's new requests, word for word, to the end of
   `docs/context/archive/USER_REQUESTS.md`.

Keep entries short and factual. Don't paste code into the docs. Point to files instead.
