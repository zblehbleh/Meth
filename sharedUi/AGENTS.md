# sharedUi/ — Compose screens shared by phone, TV and desktop

Read `/AGENTS.md` first. Map: `docs/context/ARCHITECTURE.md`.

- These are BitChord's screens. Reuse them and their components (`ui/components/`); don't make a
  second version of a screen. Kilex additions live in files named `Kilex*.kt`, `ServiceSwitch.kt`,
  `SourceBadge.kt`, `QueueVibeChips.kt`, `SongStory.kt`, `PlayerSheet.kt`.
- Show a source with `SourceMark` (logo), never with words.
- Rows that scroll sideways must not take vertical swipes.
- Strings: `src/commonMain/composeResources/values/strings.xml`.
- Tests: `:sharedUi:jvmTest`.
