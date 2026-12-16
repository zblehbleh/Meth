# Audit

- Repository scopes: app, shared, sharedUi, extension-spotify, native audio, Gradle and Android publishing.
- PlaybackService autoplay loop: successful recommendations can all be removed by the second duplicate check; session history and seed can still be updated. Late results added to an ended player need explicit continuation.
- TrackMatcher: exact duration currently overrides conflicting known artist names even when there is no corroborating release.
- UI/battery: collaborator reduced decorative idle redraws and paused playback polling. Continue from video visibility, transition clocks, and the now-playing state boundary.
- Screen-level traces, settings inventory, source-set coverage and hardware baselines remain open.
- Follow-up: album rows are taken from the album's track shelf; search/source substitution requires stronger evidence when credits differ. Checked the YouTube browse parser and shared source matcher. Live catalogue and cache migration still need verification.
- Settings meter now reads animated position in Canvas and exposes progress semantics. The AutoMix reveal clock does no background frame work and uses one owner when expanded and mini covers coexist. Only the touched UI paths were inspected this batch.
- Source reader validates start/end and known file size before consuming a 206. A truncated range retries the same offset against the next link. Verify retry timing and provider variations with actual playback.
- Queue deck collapse changed list padding mid-gesture and could clamp the scroll offset. Retain the inset while scrolling; use the actual deck for the drag edge. The queue fade brushes are cached by viewport size and inset.
- Each recommendation chip registered an infinite transition while idle. Only the loading selection now animates in the foreground; the lossless label releases its offscreen layer after a brief sweep.
- Reviewed scheduling entry points for playlist sync, liked-track sync, download recovery and Drive backup. They use unique WorkManager jobs, with network and low-battery constraints on playlist/Drive sync. Idle download queues cancel periodic recovery. Media3 uses a local playback wake mode. Runtime lock lifetimes and the remaining workers, sockets and collectors still need a device trace and source audit.
