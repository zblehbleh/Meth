# Tasks

| ID | Status | Scope and acceptance |
| --- | --- | --- |
| MIX-001 | IMPLEMENTED_UNVERIFIED | Collaborator `ab55e1a` limits long-transition tempo nudges. Validate DSP, transitions, interruptions, pitch and underruns across required durations and hardware. |
| META-001 | IMPLEMENTED_UNVERIFIED | `c0da2c4` scopes album rows and requires release plus runtime corroboration for conflicting artists. JVM regression passed. Live Views, cached results and end-to-end playback pending. |
| PLAY-001 | IMPLEMENTED_UNVERIFIED | `ab9eab0` keeps collaborator seed matching, caps attempts and seeks to the first late recommendation when playback had ended. Device/party queue behavior pending. |
| SOURCE-001 | IMPLEMENTED_UNVERIFIED | Keep `e0d5185` truncated-range recovery and `d54494c` alternative lookup. `0267575` and `56c264c` validate byte ranges and truncated responses, and keep transport outages from skipping tracks. Verify ranges, auth, offline recovery, seek/quality and current-position continuity. |
| REVERA-001 | IN_PROGRESS | Read source at `6d76eee`. Adapted CDN range checks in `0267575`. See UPSTREAM.md for scope and remaining auth/identity work. |
| HOME-001 | IMPLEMENTED_UNVERIFIED | Keep `562bc10` paging changes. Verify request ownership with errors and rapid navigation. |
| INTRO-001 | IMPLEMENTED_UNVERIFIED | `0b36cf0` uses the 1080p source for the existing Mixkit clip, adds a poster and releases the decoder on end/error. File decoded cleanly. Device lifecycle check pending. |
| POWER-001 | IN_PROGRESS | `dff99a7` gates ambient/reveal clocks on foreground and uses one reveal owner. `ab9eab0` bounds radio calls, `0b36cf0` ends the intro decoder. `f207559` limits queue ring and quality badge motion. Device baselines and whole-app audit pending. |
| UI-001 | IN_PROGRESS | `dff99a7` isolates slider drawing state, adds slider accessibility actions and caches mesh palettes. `6f809b8` retains queue scroll bounds during deck collapse and caches fade brushes. Screen placement, remaining settings and rendered-device audit pending. |
| CODE-001 | TODO | Review Kotlin source sets, native boundaries, dependency footprint and hot-path allocation. |
| UPSTREAM-001 | IN_PROGRESS | Adapted BitChord’s queue scroll fix. Review remaining compatible correctness and performance candidates after local gates. |
| VERIFY-001 | IN_PROGRESS | Run regression/build/lint gates; capture release-mode device frame, energy, memory, playback and size baselines. |
| SHIP-001 | IN_PROGRESS | Preserve release pipeline, commit verified repairs and track open gates before merging. |
