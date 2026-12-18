# Start here — the context map

This folder is the project's memory. It is written so that any AI (or person) can pick up the work
with the same understanding as the last one. It is shared between tools, so keep it current
(see "Keep the context up to date" in `/AGENTS.md`).

**Switching to another AI?** Give it the prompt in `PROMPT_FOR_NEW_AI.md`.

## Read in this order

| When | File | What's in it | Size |
|---|---|---|---|
| Always | `/AGENTS.md` | Rules, build, commit, how to keep these docs updated | short |
| Always | `HANDOFF.md` (top 3 entries) | What the last session did and what's next | short |
| Always | `/ROADMAP.md` | Now / Next / Done | short |
| Before coding | `ARCHITECTURE.md` | How the app is built, module by module, file by file | medium |
| Before changing a feature | `FEATURES.md` | Every Kilex feature: what it does, where it lives, its state | medium |
| Next build | `PLAN_MENUS_AND_ONBOARDING.md` | New compact menus (replace the old ones) and onboarding; designs in `docs/design/` | high |
| Next big job | `PLAN_MELO_WAY.md` | Melo vs Myspoti vs Kilex, rated; the chosen way and its port plan | medium |
| AI DJ design (full) | `/docs/reports/Kilex AI DJ design.md` (notes in `/docs/research_notes/Kilex AI DJ design/`) | Deep research: architecture, prompts, free-tier budget, edge cases, UI, build order | long |
| AI DJ idea | `RESEARCH_AI_DJ.md` | Spotify DJ, YouTube Music Ask Music, others: features, complaints, what Kilex could build | medium |
| Before a design choice | `DECISIONS.md` | Choices already made and why. Don't undo them without asking | medium |
| To understand the owner | `OWNER.md` | How they work, their taste, the glossary of their typing | short |
| For background | `HISTORY.md` | The full story: Kilex Movies → Myspoti → Kilex Music on BitChord | long |
| For other apps | `RELATED_APPS.md` | BitChord, Myspoti/Orpheon, Melo, Mochi, Music You, Flow, Kilex Movies, local folders | medium |
| Deep dive on BitChord | `/docs/HOW_BITCHORD_WORKS.md` | BitChord's code in plain words | long |
| Deep dive on the Kilex design | `/docs/KILEX_DESIGN.md` | The original design for Spotify on BitChord | long |
| Exact words | `archive/USER_REQUESTS.md` | Every request the owner typed, oldest first. Grep it; don't read it whole | very long |

## The map

```mermaid
graph TD
  AGENTS["/AGENTS.md<br/>rules + build + protocol"] --> START["START_HERE.md"]
  START --> HANDOFF["HANDOFF.md<br/>session log, newest first"]
  START --> ROADMAP["/ROADMAP.md<br/>Now / Next / Done"]
  START --> ARCH["ARCHITECTURE.md"]
  START --> FEAT["FEATURES.md"]
  START --> DEC["DECISIONS.md"]
  START --> OWNER["OWNER.md"]
  START --> HIST["HISTORY.md"]
  START --> REL["RELATED_APPS.md"]
  START --> ARCHIVE["archive/USER_REQUESTS.md"]
  ARCH --> HOWBC["/docs/HOW_BITCHORD_WORKS.md"]
  ARCH --> DESIGN["/docs/KILEX_DESIGN.md"]
  FEAT --> ROADMAP
  HANDOFF -. "each session updates" .-> ROADMAP
  HANDOFF -. "each session updates" .-> FEAT
  HANDOFF -. "each session updates" .-> DEC
```

## The app in one picture

```mermaid
graph TD
  UI["Screens (sharedUi + app)<br/>BitChord's screens, Kilex additions"] --> VM["MainViewModel (app)"]
  VM --> HUB["MusicHub (shared)<br/>reads Sources settings, picks who answers"]
  HUB --> YT["YtMusicRepository (shared)<br/>YouTube Music, BitChord's own"]
  HUB --> EXT["ExtensionHost / ExtensionCalls (app)<br/>Provider.EXTENSION"]
  EXT --> KXT["spotify.kxt (extension-spotify)<br/>Spotify readers + writers from Myspoti"]
  VM --> MATCH["SpotifyImporter + SpotifyMatchCache (shared)<br/>Spotify song → YouTube video"]
  VM --> PLAY["PlaybackService (app)<br/>ExoPlayer, YouTube audio; no match → Spotify app"]
```

## Where things stand (update when it changes)

- Last big change: Spotify likes and playlist edits the Melo way, Spotify radio for "All" (commit `706ae34e`, extension 1.3).
- Waiting for the owner's phone test of that APK.
- See `HANDOFF.md` for the latest.

- **METH_CHECKLIST.md** — the app is now METH; every planned feature from the owner, by priority.
