# The owner — how to work with them

A student on Windows building their own music app, Kilex Music, and testing it on an Android phone
(friends test on other phones too, e.g. a Samsung S10 on Android 12). Not a full-time programmer:
they direct the work and judge it by using the app. Users are mostly in Africa (Tanzania), so speed
on ordinary phones and simple English matter.

## How they talk
- They type fast or by voice, with many typos. Read for meaning. Never correct their spelling.
- Glossary of what they mean:

| They write | They mean |
|---|---|
| Bitcode, Bitcoin, bit chord, bitchors | BitChord |
| Opus, offers, Orpheus, my spot, my spotty, myspoty | Orpheon / Myspoti (the Spotify-first fork) |
| Kilex Movies, Clicks movie (when talking about music) | usually the old Myspoti-based Kilex Music in `music-app-stable`. Kilex Movies proper is a separate movie website |
| motchy, mochy, moct, mochi | Mochi, a music player app they like the UI of |
| cheap choice, chip choose, chips | chip choices (filter chips) |
| speed daily, speed dial | YouTube Music's Speed dial |
| ads on, NHIs | the Add-ons tab |
| the APK | the fast debug build, always |
| imverive, immersive | the Immersive (Apple-Music-like) look of the old app |
| rehook / the re hook | a "stop hook" loop in another tool; they wanted it stopped |

## What they want from an AI
- **Do the whole thing, and make it work.** They get angry at half-built features, duplicates and
  things that "exist but don't work". Check every button you touch.
- **Reuse what exists.** "Why are you creating new stuff while it already exists?" Improve on top of
  BitChord; don't rebuild it.
- **Speed is a feature.** They notice lag, jumping rows, slow playlist opening, slow skips. Show what's
  saved first; never block the screen on the network.
- **Plain explanations.** Short, simple, no jargon. Say what changed and how to test it. When asked
  "what did you change", list it simply.
- **Plan big things first, then build.** For big features they like a short plan in words; for
  clear requests just build. "Tell me first" means explain before building.
- **Give the APK** when a build is done (path in `apk-test/`), plus the kxt if the extension changed.
- **Commit often** so a bad change can be reverted. They sometimes ask to revert a redesign they
  didn't like ("revert the settings to how it was") — do it cleanly.
- **Research when asked.** They often ask to study how YouTube Music, Spotify, Apple Music, BitChord
  or Mochi do something, and to read what people ask for online, then build it better.
- **No rule lectures.** Don't fill code or docs with warnings about other services' rules.

## Design taste
- Premium, polished, not "vibe coded" or "AI generated". No childish gradients or random colours.
- BitChord's design system for everything. Spotify things get their own well-designed cards and rows
  in BitChord's style, not plain copies.
- Logos instead of words for sources; Spotify logo green.
- Consistent icons, sizes and spacing; careful about padding and squeezed images.
- Smooth scrolling: rows that scroll sideways must not fight vertical scrolling. Half-height sheets.
- Likes things that feel alive and personal (time of day, moods), YouTube Music's Home style (mood
  chips with images, Speed dial, Quick picks), Spotify's Home structure for Spotify rows.
- Earlier app had two looks: Classic (exactly Spotify) and Immersive (Apple-Music-like, glass). In
  Kilex on BitChord there is one look: BitChord's.

## Their tools and setup
- Windows 11, Android Studio's JDK, Git Bash and PowerShell. Several AI tools (Claude Code, Codex…)
  sometimes working in the same folders — check `git status` before editing and never wipe others' work.
- GitHub account: Baraka-kileo. Repo: https://github.com/Baraka-kileo/kilex-music (private).

## Standing rules learned in sessions (2026-11-26 to 2026-11-30)
- **Plan in chat, then wait.** Show the plan in the chat and wait for the owner's OK before writing app code. Say what every action is for. Don't start the emulator without asking.
- **Clarify, don't guess.** On a checklist, skip unclear items and list the questions at the end.
- **Remind them.** At every hand-over, list what is still waiting (not built, or needs their answer). Some messages are "just notes to remember": save them in ROADMAP Next and remind them when they ask about plans or the checklist.
- **One APK per batch.** Finish every feature of the batch, then build one prodDebug APK (`com.meth.music`, installs over their METH; never the dev flavor), copy it to `apk-test/<name>.apk`, check its md5 changed. APKs stay local: no GitHub upload unless asked. Files over 30 MB can't be sent over Remote Control.
- **Name.** On screen the app is METH (never "METH Dev"). In announcements, Discord posts and release notes write **M.E.T.H**. File names (`METH-0.0.2.apk`), folders (`Music/METH`) and links stay METH. Every announcement ends with the Discord invite: https://discord.com/invite/FNmBAjxTM
- **Audience is worldwide**, not only Tanzania.
- **Settings keep their meaning.** Never hard-code around an existing setting; a fallback beats a risky match.
- **Design.** A redesign means a new look (new card, toggle and picker shapes, and a mock first); moving rows around is not a redesign. New screens keep METH's dark style and reuse its components. Decision D35: keep today's UI and liquid glass; build only the new compact menus and onboarding (`PLAN_MENUS_AND_ONBOARDING.md`).
- **BitChord servers.** When BitChord comes up, remind them what still uses BitChord's servers: Listen Together server, invite links, Automix/Sing model downloads, the Discord application id (named "BitChord", likely why the logo doesn't show in Rich Presence), and the "BitChord" user-agent name.
- **Releases** are on `Baraka-kileo/meth-releases`, always marked pre-release, titled "M.E.T.H x.y.z (pre-release)". App and extension carry the same number. Files: `METH-<v>.apk` (signed with this PC's debug key, see HANDOFF) and `spotify-<v>.kxt`. Before 0.0.3: see "Before releasing 0.0.3" in ROADMAP.
