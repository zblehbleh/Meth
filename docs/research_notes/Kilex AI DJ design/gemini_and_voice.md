# Gemini API and Android voice options for a bring-your-own-key AI DJ (as of 25 Nov 2026)

Method note: these notes come from pages fetched on 2026-11-25. Google moved the Gemini API docs: `ai.google.dev/gemini-api/docs/*` now returns 301 to `aistudio.google.com/docs/*`. A small summariser model read each page, and none of the pages showed a "last updated" date. The model names below (Gemini 4 "Carbon/Argon/Neon/Hydrogen", 3.8 Flash and so on) are what the live pages show. They are newer than the researcher's training data, so check exact IDs and numbers in AI Studio before writing code. The docs now lead with the **Interactions API** (`/v1beta/interactions`, `client.interactions.create`). `generateContent` still exists for some features.

## 1. Free tier: models, limits, enforcement, errors, privacy, regions

### Takeaway
The free key works in Tanzania and needs no billing. The free models are the Gemini 3.x Flash and Flash-Lite family, Gemini 4 Hydrogen, Gemma 4, the TTS models and the Live models. Daily limits are small: about 20 requests per day on 3.8/3.6 Flash and about 500 per day on Flash-Lite (third-party figures). Limits apply per Google Cloud project. Google may use free-tier prompts to improve its products. An AI DJ should run on Flash-Lite and make very few calls.

### Cited Findings
- **Free on the free tier** (pricing page table): Gemini 4 Hydrogen, Gemini 3.8 Flash, 3.6 Flash, 3 Flash Preview, 3.5 Flash-Lite, 3.1 Flash-Lite, 3.5 Transcribe and Transcribe Live, 3.5 Live Translate Preview, 3.8 Live / Live Extended Thinking, 3.1 Flash Live Preview, 3.8 Flash TTS, 3.8 Flash-Lite TTS, 3.1 Flash TTS Preview, 2.5 Pro and 2.5 Flash (both deprecated), 2.5 Flash-Lite, 2.5 Flash Native Audio and 2.5 Flash Preview TTS. **Not free:** Gemini 4 Carbon, Argon, Neon, 3.1 Pro Preview, all image models and 2.5 Pro Preview TTS — [Pricing](https://aistudio.google.com/docs/pricing)
- Gemma 4 is "Free of charge" on the free tier for input, output and context caching. It is **not available on the paid tier**, and Search grounding does not work with it — [Pricing (part 2)](https://aistudio.google.com/docs/pricing)
- Deprecations: `gemini-2.5-flash` will route to `gemini-3.5-flash-lite` and `gemini-2.5-pro` to `gemini-3.8-flash` on **1 Dec 2026**. `gemini-2.5-flash-lite` is "served until further notice". `gemini-2.0-flash`, `2.0-flash-lite`, `3.1-flash-lite-preview` and `3-pro-preview` are shut down — [Models](https://aistudio.google.com/docs/models)
- Stable IDs to use: `gemini-3.8-flash`, `gemini-3.6-flash`, `gemini-3.5-flash-lite`, `gemini-3.1-flash-lite`. Live: `gemini-3.8-live`. TTS: `gemini-3.8-flash-tts` and `gemini-3.8-flash-lite-tts` — [Models](https://aistudio.google.com/docs/models)
- Limits are measured as RPM, TPM (input) and RPD. Going over any one of them gives a rate-limit error. **Limits apply per project, not per API key.** RPD resets at midnight Pacific time — [Rate limits](https://aistudio.google.com/docs/rate-limits)
- The public docs no longer publish per-model free-tier numbers. They point to the AI Studio rate-limit view (needs sign-in) — [Rate limits](https://aistudio.google.com/docs/rate-limits); [AI Studio rate-limit page](https://aistudio.google.com/rate-limit)
- Third-party figures, not confirmed by Google: **20 RPD** for Gemini 3.8 Flash and 3.6 Flash, **500 RPD** for 3.5 Flash-Lite and 3.1 Flash-Lite — [neuraplus guide, "updated October 2026"](https://neuraplus-ai.github.io/blog/gemini-api-free-tier.html). A developer complains that the 20 RPD cap is too low — [Google AI forum thread](https://discuss.ai.google.dev/t/gemini-3-8-flash-free-tier-20-rpd-is-too-limited-for-practical-evaluation/180609)
- Error shape: the docs show `429 RESOURCE_EXHAUSTED` for spend-based limits (which do not apply to free) and say exceeding a rate limit triggers "a rate limit error". The advice is to wait and retry or send fewer expensive requests. The page did not say whether a `Retry-After` header or `RetryInfo` detail is sent — [Rate limits](https://aistudio.google.com/docs/rate-limits)
- Batch API is **not** on the free tier (Tier 1 and up only). Neither are Gemini Omni Flash and Genie 4 — [Rate limits](https://aistudio.google.com/docs/rate-limits)
- To qualify for the free tier, the project must be an "active project or free trial". Some imported projects need verification — [Rate limits](https://aistudio.google.com/docs/rate-limits); [API key page](https://aistudio.google.com/docs/api-key)
- **Privacy:** the row "Used to improve our products" says **Yes** for the free tier and **No** for paid, on every free model listed — [Pricing](https://aistudio.google.com/docs/pricing)
- **Regions:** **Tanzania** and Kenya are both on the available-regions list, along with most African countries. The EU states, the UK and Switzerland are also listed. The page says nothing about the free tier being limited in the EEA — [Available regions](https://aistudio.google.com/docs/available-regions)
- AI Studio use is free in all available regions — [Pricing](https://aistudio.google.com/docs/pricing)

### Inferences
- Each listener's key sits in their own default project, so one user's quota never affects another. One listener with two keys in the same project gets no extra quota.
- At about 20 RPD, 3.8 Flash cannot be called on every song. Flash-Lite at about 500 RPD can handle a few calls per session. Generate a whole set in one call (a list of picks plus short DJ lines) instead of one call per song.
- A 429 must never block playback. Fall back to non-AI picks, and stop trying until the Pacific-midnight reset if RPD is used up.
- The 1 Dec 2026 re-routing of `gemini-2.5-flash` means the app should not hard-code 2.5 IDs.
- The privacy notice should tell users that Google may use free-tier prompts (their listening history).

### Gaps
- Official per-model RPM/TPM/RPD for the free tier. These are only visible inside AI Studio after sign-in, and the 20/500 RPD figures are third-party.
- The exact 429 body and whether a retry delay is returned. Not shown on the fetched page.
- Whether EEA/UK users get a different free-tier deal (older docs said paid-only data terms in the EEA). Nothing on the current pages.

## 2. Speed: latency, streaming, thinking control, structured output, function calling

### Takeaway
Thinking is the main source of delay. Gemini 3.8 Flash takes about 4 s to its first answer token at "low", 13 s at the default "medium" and 22 s at "high". Flash-Lite models default to "minimal" (near-off) thinking, so they suit a DJ best. Use streaming plus a JSON schema in `response_format`.

### Cited Findings
- Artificial Analysis, Gemini 3.8 Flash: High = 103 tok/s output, **21.99 s** to first answer token. Medium = 102 tok/s, **13.21 s**. Low = 91 tok/s, **4.02 s**. The figures average the last 5 days. Released 2 Sept 2026 — [Artificial Analysis](https://artificialanalysis.ai/models/gemini-3-8-flash)
- Artificial Analysis lists Gemini 3.5 Flash-Lite (Intelligence Index 12) but showed no speed figures on that page — [Artificial Analysis](https://artificialanalysis.ai/models/gemini-3-8-flash)
- Thinking is controlled with `thinking_level` inside `generation_config`. Values are `minimal`, `low`, `medium`, `high` and `xhigh` (`xhigh` only on 4 Neon and 4 Hydrogen). The page does not mention `thinkingBudget` — [Thinking](https://aistudio.google.com/docs/thinking)
- Defaults: `gemini-3.8-flash` and `3.6-flash` = medium. `3-flash-preview` = high. `3.5-flash-lite` and `3.1-flash-lite` = **minimal**. `gemini-2.5-flash-lite` has thinking off by default. `minimal` ("near-off") does **not** work on Gemini 4 models or on `gemini-3.8-flash`. No 3.x/4 model can turn thinking fully off — [Thinking](https://aistudio.google.com/docs/thinking)
- Lower levels are faster. `minimal` has the lowest latency. Thinking tokens are billed as output (count in `total_thought_tokens`) and count toward `max_output_tokens`, so a low cap can cut off a reply mid-reasoning — [Thinking](https://aistudio.google.com/docs/thinking)
- Structured output (Interactions API): `response_format: {type:"text", mime_type:"application/json", schema:{...}}`. Supported: types including null via type arrays, `enum`, `required`, `additionalProperties`, `minItems`/`maxItems` (enforced), `anyOf`, `$ref`. Ignored: `minLength`/`maxLength`, `uniqueItems`. A schema that is too complex returns `400 INVALID_ARGUMENT` — [Structured output](https://aistudio.google.com/docs/structured-output)
- With `stream: true`, JSON arrives as partial strings that join into the final object (`step.delta` events) — [Structured output](https://aistudio.google.com/docs/structured-output)
- Combining structured output with tools (Search, URL Context, Function Calling and others) is a **preview** for Gemini 4 and 3 models, including `gemini-3.8-flash` — [Structured output](https://aistudio.google.com/docs/structured-output)
- The fetched page documents only the Interactions API, not the older `generateContent` names (`response_mime_type`/`response_schema`) — [Structured output](https://aistudio.google.com/docs/structured-output)

### Inferences
- For a DJ: use `gemini-3.5-flash-lite` (minimal thinking by default) for picks and DJ lines. Use 3.8 Flash at `low` only for a rare, richer task such as a weekly mix summary.
- Keep the schema flat (an array of `{i:int, line:string}`) and check it again in Kotlin, since length limits are ignored.
- Stream the output so the first DJ line can be spoken before the full list arrives.

### Gaps
- Measured time-to-first-token for 3.5 / 3.1 Flash-Lite and from East African networks. No benchmark found. Test from Tanzania.
- How function calling on the free tier differs, if at all. Not checked in detail.

## 3. Token efficiency: caching, batching, prompt size

### Takeaway
Implicit caching is automatic, but only above about 4,096 input tokens on 3.6/3.8 Flash and Gemini 4 (2,048 on 2.5). A compact 150-song list is probably below that, so a small prompt is the cheapest option. The Batch API is not on the free tier.

### Cited Findings
- Implicit caching is on by default for Gemini 2.5 and newer. Minimum input: **4,096 tokens** for Gemini 4, 3.8 Flash, 3.6 Flash and 3.1 Pro Preview. **2,048** for 2.5 Flash and 2.5 Pro. To get cache hits, put large shared content first and send similar prefixes close together in time. Cached count appears in `usage.total_cached_tokens` — [Caching](https://aistudio.google.com/docs/caching)
- Explicit caching is not supported in the Interactions API or for Gemini 4. Use `generateContent` for supported 3 and 2.5 models — [Caching](https://aistudio.google.com/docs/caching)
- Pricing table: context caching is "Free" on the free tier for 4 Hydrogen, 3.8 Flash, 3.6 Flash and 3 Flash Preview, but **not available** (✖) for 3.5 and 3.1 Flash-Lite and for the 2.5 models on free — [Pricing](https://aistudio.google.com/docs/pricing)
- Batch API: paid tiers only — [Rate limits](https://aistudio.google.com/docs/rate-limits)

### Inferences
- Rough count (rule of thumb of about 4 characters per token, not measured): a compact line such as `37|Ali Kiba|Mwana|bongo` is about 8–15 tokens. **150 songs come to roughly 1,500–2,500 tokens**, and a short instruction block brings the total to about 2–3k. That is below the 4,096 cache minimum, and caching is not offered on Flash-Lite free anyway, so don't plan around caching.
- To save tokens, send numbered short rows and have the model answer with indexes only (not titles). Leave out IDs and URLs. Send only candidates already filtered on the phone (for example 50–150), not the whole library.
- Cache the AI's answer on the phone (for example for one session or one day) rather than relying on server caching.

### Gaps
- Real token counts for Swahili and English song titles with the Gemini tokenizer. Measure with a countTokens call.
- Implicit-cache discount percentage and TTL. Not on the fetched page.

## 4. Google Search grounding and URL context

### Takeaway
Search grounding works on most models, but the pricing table marks it **not available on the free tier** for Gemini 3-family models. Only the 2.5 Flash / 2.5 Flash-Lite free tier lists it (up to 500 RPD). For "new releases" facts, the free path is 2.5 Flash-Lite, which has a limited future.

### Cited Findings
- Supported models include Gemini 4, 3.8/3.6 Flash, 3.5 Flash-Lite, 3 Flash Preview, 2.5 Pro/Flash/Flash-Lite — [Google Search grounding](https://aistudio.google.com/docs/google-search)
- Gemini 3+: billed per search query run (uncited intermediate queries count too). **First 5,000 per month free, shared across 3+ models, then $14 per 1,000.** The default limit of 1,500/day applies on the paid tier — [Google Search grounding](https://aistudio.google.com/docs/google-search)
- Pricing table: Search grounding is ✖ on the free tier for most Gemini 3-generation models. For 2.5 Flash and 2.5 Flash-Lite it is "Free up to 500 RPD". The 5,000/month allowance is listed under paid tiers — [Pricing](https://aistudio.google.com/docs/pricing). The two pages disagree on whether the 5,000/month applies to free keys. The pricing table says it does not.
- The Live models (3.8 Live and others) list Search as "Supported (5,000 free/month shared)" — [Pricing](https://aistudio.google.com/docs/pricing)
- Responses include `search_suggestions` (an HTML snippet to show in the UI, as the Terms require) and `url_citation` annotations — [Google Search grounding](https://aistudio.google.com/docs/google-search)
- URL Context is a built-in tool that can be combined with Search and structured output. The limits were not stated — [Structured output](https://aistudio.google.com/docs/structured-output); [Google Search grounding](https://aistudio.google.com/docs/google-search)

### Inferences
- Music facts (artist bios, new releases) should come mainly from the app's own YouTube Music / Spotify metadata. Treat grounding as an optional extra for keys that support it. Grounded answers carry a display duty (search suggestions), which adds UI work.

### Gaps
- Exact free-key grounding behaviour on 3.5 Flash-Lite (error or silent refusal). Test with a real free key.
- URL Context size and count limits.

## 5. Gemini TTS and Live API

### Takeaway
`gemini-3.8-flash-tts` supports **Swahili**. Flash-Lite TTS does not. Both are on the free tier. Output is 24 kHz 16-bit PCM and can stream. It is a strong voice option for Swahili DJ lines, but every spoken line uses a request from a small quota.

### Cited Findings
- TTS models: `gemini-3.8-flash-tts` and `gemini-3.8-flash-lite-tts` (new), plus older `gemini-3.1-flash-tts-preview` and `gemini-2.5-pro-preview-tts` — [Speech generation](https://aistudio.google.com/docs/speech-generation)
- 30 prebuilt voices (for example Zephyr, Puck, Charon, Kore, Fenrir, Leda, Orus, Aoede, Sulafat), an extended library via `GET /v1beta/voices`, and custom voice design and replication (200 stored voices per project) — [Speech generation](https://aistudio.google.com/docs/speech-generation)
- **"Swahili (individual language)" is supported by 3.8 Flash TTS, not by Flash-Lite TTS** — [Speech generation](https://aistudio.google.com/docs/speech-generation)
- Audio: non-streaming returns WAV, 24 kHz mono 16-bit. Streaming (`stream: true`) returns raw PCM `audio/l16`. `sample_rate` can be 24000, 16000 or 8000. Up to 2 speakers per request. Style goes in `speech_metadata.style`, and inline tags such as `<laugh>` and `<short pause>` are supported. Flash-Lite TTS is pitched for high-volume and voice-agent use. The docs advise one TTS call per conversational turn — [Speech generation](https://aistudio.google.com/docs/speech-generation)
- 3.8 Flash TTS, 3.8 Flash-Lite TTS, 3.1 Flash TTS Preview and 2.5 Flash Native Audio (Live) are free-tier models. 2.5 Pro Preview TTS has no free tier — [Pricing](https://aistudio.google.com/docs/pricing)
- Live API: `gemini-3.8-live` is the default low-latency Live model. `gemini-3.1-flash-live-preview` is legacy. `gemini-3.5-live-translate-preview` does speech-to-speech translation in 70+ languages. `gemini-3.5-transcribe` and `transcribe-live` handle speech to text and are free — [Models](https://aistudio.google.com/docs/models); [Pricing](https://aistudio.google.com/docs/pricing)

### Inferences
- PCM streaming fits Media3: play it as a short "voice-over" over a ducked track.
- To save quota, use Gemini TTS for Swahili (or "premium voice"). Use Android TTS for English, and as the fallback when the quota is used up.
- `gemini-3.5-transcribe` could be a cloud option for Swahili voice commands if on-device recognition is weak, but it also uses quota.

### Gaps
- TTS latency figures and free-tier RPD for the TTS models. Not published, and a forum thread asks about exactly this ([forum](https://discuss.ai.google.dev/t/what-are-the-rpd-rpm-and-tpm-limits-for-gemini-3-1-flash-tts-preview-per-tier/141793)).
- Whether the Live API models speak Swahili. Not checked.
- Max TTS input length.

## 6. Android on-device options: TextToSpeech, SpeechRecognizer, Gemini Nano

### Takeaway
Android's built-in TTS (Speech Services by Google) has a Swahili voice that sources call "Swahili (Kenya)". No sw-TZ voice was confirmed, and no source confirms the quality, so check `getVoices()` at runtime. SpeechRecognizer can check and download languages on Android 13+. Gemini Nano (ML Kit Prompt API, beta) runs only on recent flagship and upper-mid phones, which few listeners in Tanzania will have.

### Cited Findings
- A Wikipedia-derived list of Speech Services languages includes **Swahili (Kenya)**. No Tanzanian variant was found — [Wikipedia: Speech Services](https://en.wikipedia.org/wiki/Speech_Recognition_%26_Synthesis)
- Historic note: in 2010 Google added Swahili TTS through the eSpeak synthesizer and said its quality was lower than other languages (old, may be superseded) — [Google blog 2010](https://googleblog.blogspot.com/2010/05/giving-voice-to-more-languages-on.html)
- 2022: all 421 voices in 67 languages got a new voice model on 64-bit devices. It is not confirmed that Swahili was included — [Android Developers Blog](https://android-developers.googleblog.com/2022/09/listen-to-our-major-text-to-speech-upgrades-for-64-bit-devices.html)
- ML Kit has a GenAI Text-to-Speech API with more natural voices. Search results showed English-oriented voices only — [ML Kit GenAI TTS](https://developers.google.com/ml-kit/genai/text-to-speech/android)
- Google voice typing added Swahili among 30 new languages in 2017 — [TechCrunch 2017](https://techcrunch.com/2017/08/14/googles-voice-typing-tech-adds-support-for-30-more-languages-reaching-further-into-africa-india)
- SpeechRecognizer: `createOnDeviceSpeechRecognizer` and `isOnDeviceRecognitionAvailable` (API 31+). `checkRecognitionSupport` and `triggerModelDownload` (API 33+, with a download listener on 34+). Errors include `ERROR_LANGUAGE_NOT_SUPPORTED` and `ERROR_LANGUAGE_UNAVAILABLE` (not downloaded). API 34 adds language detection (`EXTRA_ENABLE_LANGUAGE_DETECTION`, `DETECTED_LANGUAGE`) and language switching. Must be called on the main thread. Needs `RECORD_AUDIO`, and a `<queries>` entry for `android.speech.RecognitionService` on Android 11+. The default recognizer "is likely to stream audio to remote servers" and is not meant for continuous listening — [SpeechRecognizer reference](https://developer.android.com/reference/android/speech/SpeechRecognizer)
- ML Kit GenAI Prompt API (Gemini Nano on device) is in **beta**, with no SLA — [Prompt API](https://developers.google.com/ml-kit/genai/prompt/android)
- Device coverage: Nano 2 on some Xiaomi/POCO/vivo/realme. Nano 3 on Pixel 9 and some OPPO/realme. Nano 4 on Pixel 10/11, Galaxy S25/S26, Z Fold/Flip, OnePlus 13/15, Motorola Razr/Edge, vivo X200–X500 and others. Built on AICore, and availability depends on RAM, OS and AICore version. No language list is given and Swahili is not mentioned — [ML Kit GenAI overview](https://developers.google.com/ml-kit/genai)

### Inferences
- Default voice plan: Android `TextToSpeech` with `Locale("sw","KE")` or `"sw"`, chosen through `getVoices()`. If no Swahili voice is installed, offer the Gemini 3.8 Flash TTS voice, or speak English.
- Voice input: online SpeechRecognizer with `EXTRA_LANGUAGE="sw-TZ"`/`"sw"` and a fallback to `en`. Before showing the mic, check with `checkRecognitionSupport`.
- Gemini Nano is a nice extra for flagship owners, not a base feature.

### Gaps
- Whether Swahili TTS on current Speech Services is a neural voice or still low quality, and whether `sw-TZ` exists. Test on a real phone.
- Whether Google's recognizer supports sw-TZ on-device. Not confirmed.

## 7. Bring-your-own-key: creation, validation, storage

### Takeaway
A listener creates a key in AI Studio with one click after accepting the Terms. No billing is needed for the free tier, but the docs never say "no credit card" in those words. Google warns against keys in client apps. With bring-your-own-key the key belongs to the user, so store it encrypted with Android Keystore. `EncryptedSharedPreferences` is deprecated.

### Cited Findings
- Steps: open aistudio.google.com/apikey and press **Create API key**. New users get a default project and key after accepting the Terms. Keys made after 28 May 2026 are "auth keys", restricted to the Gemini API by default. Unrestricted standard keys are **rejected** and must be limited with "Restrict to Gemini API only" — [API key](https://aistudio.google.com/docs/api-key)
- The page does not say a credit card is needed for the free tier. Billing is only needed for the paid tier, and imported projects may need verification — [API key](https://aistudio.google.com/docs/api-key)
- Google's advice: "Never expose keys client-side in production"; use a backend proxy. Requests send the key in the `x-goog-api-key` header (the example also sends an `Api-Revision` header) — [API key](https://aistudio.google.com/docs/api-key)
- `androidx.security:security-crypto` (EncryptedSharedPreferences) 1.1.0, July 2025: "Deprecated all APIs in favour of existing platform APIs and direct use of Android Keystore" — [AndroidX Security releases](https://developer.android.com/jetpack/androidx/releases/security)

### Inferences
- Store the key with an AES-GCM key from Android Keystore (or Tink with a Keystore-wrapped keyset) in DataStore or SharedPreferences. Exclude it from backups. Never log it, and never put it in URLs (send the header, not `?key=`).
- Check the key with one tiny call (for example a 1-token request to Flash-Lite, or a models list call if it works with auth keys). Show the result as plain messages: ok / invalid (400/403) / quota (429) / region not supported.
- Google's "don't embed keys" warning is about a developer's own key shipped in an APK. The user pasting their own key is a different case, but the in-app wording should still say the key stays on the phone and goes only to Google.

### Gaps
- A documented cheap "validate key" endpoint on the Interactions API, and whether `models.list` works with auth keys.
- Official wording on whether a card or phone verification is ever asked for during AI Studio sign-up in Tanzania.
