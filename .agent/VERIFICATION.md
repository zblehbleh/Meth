# Verification

- Baseline `d2bd120` fetched and clean at branch creation.
- No runtime results were recorded for the collaborator patches. Neither battery nor frame-time gains have been measured.
- Shared JVM: `env -u ANDROID_HOME -u ANDROID_SDK_ROOT ./gradlew --offline :shared:jvmTest :sharedUi:jvmTest`, Java 17, cached dependencies. Passed at `dff99a7`: shared 230, sharedUi 119, 0 failures/errors/skips.
- Intro: `ffprobe` found 576×1024, H.264, 24 fps, six seconds, silent. `ffmpeg -v error -i app/src/main/res/raw/meth_welcome_bg.mp4 -f null -` decoded cleanly at `0b36cf0`.
- Baseline GitHub release workflow passed at `d2bd120` ([run 49742898093](https://github.com/zblehbleh/Meth/actions/runs/49742898093)).
- Local SDK mapping: app and extension build against the stock API 37.0 platform in a disposable Gradle init script. Repository SDK settings are unchanged. Local Java truststore includes the workspace proxy CA.
- Android unit suite through `56c264c`: 1,570 passed, one Genius case skipped. Extension debug suite: 67 passed. Debug APK built, verified using APK Signature Scheme v2 and contains the arm64-v8a native ABI. Packaged `spotify.kxt` passed ZIP integrity.
- Shared JVM rerun through `f207559`: 230 shared and 119 sharedUi tests passed with zero failures or skips.
- Full local release, lint and extension release mapping checks remain in progress. Device runtime and full Settings audit remain open.
