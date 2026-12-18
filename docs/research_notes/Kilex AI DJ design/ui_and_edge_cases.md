# UI/UX patterns for AI music features and AI DJ edge cases (late 2026)

Research date: 2026-11-25. About 17 tool calls. Several pages returned HTTP 403 (Android Authority's Prompted Playlist hands-on, TechCabal's Afrobeats AI piece) or returned truncated content (TechRadar's Ask Music piece). Findings from those come from search snippets only and are marked as such.

## How the major services present AI music (entry points, cards, commentary, chips, loading, queue, refine, save)

### Takeaway
The big services have settled on a common pattern. Entry is a Home card or a fixed button, plus a top-bar icon. Starter prompts appear as tappable "Ideas" chips. After a few seconds the result shows up as a normal playlist or radio card with an AI-written title and description. It plays straight away, has thumbs up/down feedback, a save button, and "refine/edit prompt" controls. Spotify DJ is the only one that talks between songs, and that talking is its most criticised part.

### Cited Findings
**Spotify DJ**
- Started by searching "DJ" and pressing play. It plays "a curated mix of music and commentary" voiced by an AI modelled on Xavier "X" Jernigan — [Spotify Newsroom, May 2025](https://newsroom.spotify.com/2025-05-13/dj-voice-requests/)
- Voice requests: press and hold the DJ button in the bottom-right corner, a beep signals it is listening, and you speak. A quick tap with no request skips to the next "section". Requests mix genre, mood, artist and activity, e.g. "Play me some cry-in-the-car songs". Premium only, English only, 60+ markets, music only (no podcasts or audiobooks) — [Spotify Newsroom](https://newsroom.spotify.com/2025-05-13/dj-voice-requests/)
- Android Auto got a "Talk to DJ" button on 23 Sept 2025. Microphone access must first be allowed on the phone — [Spotify Newsroom](https://newsroom.spotify.com/2025-05-13/dj-voice-requests/)
- Voice-only requests were awkward "if you're listening to music with headphones in a quiet space" (early review, via search snippet) — [Android Authority](https://www.androidauthority.com/spotify-dj-voice-requests-3557345)
- Oct 2025: typed requests were added, described as "perfect for public, crowded, or quiet spaces", along with Spanish (DJ Livi) — [9to5Mac](https://9to5mac.com/2025/10/15/spotify-dj-now-takes-typed-requests-expands-support-to-spanish/); [TechCrunch](https://techcrunch.com/2025/10/15/you-can-now-text-spotifys-ai-dj)
- Three personalised prompt suggestion chips were added (e.g. "reggaeton beats for an energetic afternoon"). They appear to come from your taste profile (search snippet) — [Tom's Guide](https://www.tomsguide.com/entertainment/music-streaming/spotifys-ai-dj-now-speaks-spanish-and-offers-new-text-prompts-and-personalized-suggestions); [Android Central](https://www.androidcentral.com/apps-software/spotify/spotify-ai-dj-takes-requests-in-a-new-way-on-android-with-personal-prompts)
- Later: a dedicated DJ button on Home and an "Ideas" tap for quick suggestions (search snippet; date not confirmed) — [Spotify Newsroom tag](https://newsroom.spotify.com/tag/interactive-dj)
- 10 Nov 2026: nine new DJ voices (7 English with British, Irish, Australian, Indian and American accents; 2 Spanish). Users can now turn off commentary between songs. The session is "completely commentary-free" after the opening intro, which still plays at session start and on a refresh with a new request — [Android Central, Nov 2026](https://androidcentral.com/apps-software/spotify/spotifys-ai-dj-is-getting-9-new-personas-to-make-the-experience-better-but-it-wont-fix-the-features-biggest-issue)

**Spotify Prompted Playlist (2026)**
- Beta in New Zealand first, then US/Canada in Jan 2026, later English for Premium in Australia, Ireland, Sweden and the UK — [Spotify Newsroom, Jan 2026](https://newsroom.spotify.com/2026-01-22/prompted-playlists-expansion/); [TechCrunch](https://techcrunch.com/2026/01/22/spotify-brings-ai-powered-prompted-playlists-to-the-u-s-and-canada/)
- There are two levels of control. "Refine" curates some tracks, and "Edit prompt" changes the brief or regenerates the playlist. "Notes" show or hide a per-song "why it fits" explanation. There are auto-refresh options for daily or weekly, and an "Ideas" button in the prompt box (third-party guide plus Android Authority snippet; not checked against Spotify's support docs) — [Free Your Music guide](https://freeyourmusic.com/blog/spotify-prompted-playlist); [Android Authority](https://www.androidauthority.com/spotify-prompted-playlist-us-canada-3634387/)

**YouTube Music Ask Music**
- 2024 version: a purple card in the Home feed ("Turn any idea into a custom radio"). It opens a full-screen chat. After "a few seconds" it returns a playlist card with a short title and a longer AI description. The first track plays automatically, and you can save the result to your library and give feedback. It used the Gemini sparkle icon and launched on Android first, in English — [9to5Google, Sept 2024](https://9to5google.com/2024/09/10/youtube-music-ask-music)
- 2026 help page: open it from an icon in the upper-right corner or the "Ask any way you like" Home entry. It takes voice or text, and you scroll up to see past conversations. It makes mixes and playlists, finds artists and podcasts, reflects on your listening history ("your top songs") and answers fact questions. Results can be refined with "suggestion chips or follow-up prompts". **Creating a mix doesn't interrupt what's playing.** It uses the licensed catalogue only, prioritises official releases, and makes no synthetic music or unofficial remixes. Thumbs down works on any response or card. It is Premium only, mobile only, not for supervised (child) accounts, 18+ in the EU and some other markets. It covers all YouTube Music Premium regions except Hungary and all app languages — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en)
- Sept 2026 (Made On YouTube): Ask Music became more conversational. Examples are "a mix based on the tracks that inspired a particular song" and "who played bass on a particular song". The catalogue is "more than 300 million songs" including remixes, live versions, covers and DJ sets. It is "coming soon… worldwide" — [TechCrunch, 23 Sept 2026](https://techcrunch.com/2026/09/23/youtube-music-gets-more-conversational-with-new-ai-features/)
- The YouTube Music AI Playlist sits under Library → "New" → AI option. It has pre-written prompts and you can adjust the playlist after it is made — [Music In Africa, Feb 2026](https://musicinafrica.net/magazine/apple-music-youtube-launch-ai-playlist-tools/)

**Apple Music / Amazon Maestro**
- Apple Music "Playlist Playground" is in beta and takes text or voice prompts. No UI details or markets were published — [Music In Africa](https://musicinafrica.net/magazine/apple-music-youtube-launch-ai-playlist-tools/)
- Amazon Maestro (2024 beta) takes prompts that can include "sounds, activities, emotions and even emoji". Amazon warned it "won't always get it right the first time" and blocks offensive prompts. On the free and Prime tiers you only get 30-second previews before saving — [About Amazon](https://www.aboutamazon.com/news/entertainment/amazon-music-maestro-ai-playlist-generator); [TechCrunch](https://techcrunch.com/2024/04/16/amazon-music-follows-spotify-with-an-ai-playlist-generator-of-its-own-maestro)

### Inferences
- The shared pattern fits BitChord without new screens. The AI result can be a normal `DetailPage`/playlist with an AI title and description, and refining can be a few chips under it. This follows the AGENTS.md rule "reuse, don't redesign".
- YouTube's choice that "making a mix doesn't interrupt what's playing" is worth copying. Generate the queue in the background, then offer "Play" or "Add to queue", rather than cutting the current song.
- Spotify's late move to typed input and a commentary-off toggle suggests launching Kilex with text first and voice optional, and with commentary off or very short by default.
- A "why this song" note (Spotify Notes) should be optional and hidden by default, to keep text short.

### Gaps
- I found no frame-by-frame teardown of loading or streaming animations in any of these apps. The only timing found is YouTube's "a few seconds".
- I could not open the Android Authority Prompted Playlist hands-on (403), so the exact Refine UI is unconfirmed.
- I found no detailed UI for Deezer's AI features in this pass.

## What design writers and users say goes wrong

### Takeaway
The loudest complaints about AI DJs are repetition (the same recent songs) and too much talking. Discovery failing is next ("new artists" returns artists I know). UX research adds that prompt chips are ignored unless they are relevant and placed right under the input.

### Cited Findings
- The main complaint is repetition. Users say the DJ plays "the exact same tracks in the exact same order" and that they skip more than they listen. They ask for a new-vs-familiar slider and a way to snooze overplayed artists — [Spotify Community](https://community.spotify.com/t5/Live-Ideas/Make-Spotify-DJ-less-repetitive/idi-p/5809645); [Spotify Community](https://community.spotify.com/t5/Android/Dj-repeats-same-songs/m-p/5648305/highlight/true); [PiunikaWeb](https://piunikaweb.com/2023/07/04/spotify-ai-dj-keeps-playing-the-same-recently-played-songs/)
- Talking: users say the voice talks "much longer than he should" between genres. Paying users say they paid to avoid interruptions. Some users ask to change or turn off the voice — [Spotify Community](https://community.spotify.com/t5/App-Features/DJ-feature-feedback/m-p/5599228/highlight/true); [Spotify Community idea](https://community.spotify.com:443/t5/Live-Ideas/Change-Disable-voice-personality-of-AI-DJ/idi-p/5520491/page/3)
- The press agrees. In Nov 2026 Android Central said pressing play queues your most-played songs from the past week, and that asking for new artists returns ones you know. New voices "won't fix the feature's biggest issue" — [Android Central](https://androidcentral.com/apps-software/spotify/spotifys-ai-dj-is-getting-9-new-personas-to-make-the-experience-better-but-it-wont-fix-the-features-biggest-issue). TechRadar said repetitive suggestions kept a reviewer away for years — [TechRadar](https://www.techradar.com/audio/spotify/i-dismissed-spotifys-ai-dj-for-years-heres-why-im-finally-warming-up-to-the-streaming-giants-most-divisive-feature)
- NN/g says prompt suggestions are common but "users often ignore them, especially when they're not in the right place or don't feel useful". It names three kinds: use-case suggestions, autocomplete, and follow-ups. Short pills right under the input take little space — [NN/g Prompt Suggestions](https://www.nngroup.com/articles/prompt-suggestions/); [NN/g Use-case suggestions](https://www.nngroup.com/articles/designing-use-case-prompt-suggestions/)
- NN/g also recommends adding UI controls (buttons, sliders) to prompting so users don't have to type everything — [NN/g Prompt Controls](https://www.nngroup.com/articles/prompt-controls-genai/)
- A UXmatters piece argues that prompt suggestions have not fixed the "blank box" problem — [UXmatters, July 2026](https://www.uxmatters.com/mt/archives/2026/07/first-session-trust-in-ai-products-why-code-editors-onboard-users-better-than-chatbots.php)
- Big apps label the feature as AI and warn about errors. Google says "Quality and accuracy may vary", and Amazon says it "won't always get it right" — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en); [About Amazon](https://www.aboutamazon.com/news/entertainment/amazon-music-maestro-ai-playlist-generator)

### Inferences
- Design against repetition from the start. Cap how much of the queue comes from the last 7 days, add a "fresh / familiar" control (chip or slider), and add "don't play this artist for a while".
- Keep search as search. Every big service added AI as a separate entry (a card, icon or Library option) and did not replace the search box. This matches the AGENTS.md rule against a second search page.
- Undo: no source described undo. A cheap form is to keep the previous queue and offer "Undo" in a snackbar after an AI queue replaces it. This is my suggestion, not taken from a source.

### Gaps
- I found no NN/g or PAIR article in this pass on slow spinners or streaming text for AI specifically. I did not fetch the Google PAIR guidebook.
- I found no Reddit threads; the search returned only Spotify Community posts.

## Material 3 / Compose patterns and low-end Android performance

### Takeaway
Material 3 Expressive gives ready-made Compose loaders. `LoadingIndicator` (a shape-morph loop) is for waits under about 5 seconds, and wavy linear or circular progress is for longer waits. Both are experimental APIs.

### Cited Findings
- `LinearWavyProgressIndicator` and `CircularWavyProgressIndicator` come in determinate and indeterminate forms with adjustable waves. They are marked `@ExperimentalMaterial3ExpressiveApi` — [Android Developers: Progress](https://developer.android.com/develop/ui/compose/components/progress); [API ref](https://developer.android.com/reference/kotlin/androidx/compose/material3/LinearWavyProgressIndicator.composable)
- The M3 Expressive loading indicator is a "looping shape morph sequence composed of seven unique Material 3 shapes". Google recommends it for loads under five seconds and wavy indicators for longer ones — [9to5Google, May 2025](https://9to5google.com/2025/05/16/material-3-expressive-loading-indicator/)

### Inferences
- Use `LoadingIndicator` for the first 1–5 seconds of "thinking", then switch to a status line ("Finding songs…" / "Matching on YouTube…"). Show skeleton rows using BitChord's existing list item shapes, with no new shimmer library.
- On low-end phones, avoid continuous infinite animations off-screen and long token-by-token text streaming. Show the title and description in one go when ready. This comes from general Compose experience, not from a source found here.

### Gaps
- I found no source on haptics guidance for AI surfaces, or on benchmarks of M3 Expressive animations on low-end devices.

## Edge cases and how others solved them

### Takeaway
The safest pattern, used by YouTube, is to let the AI propose titles and artists and then resolve every item against a real catalogue. Drop or swap items that don't match, and prefer official releases. LLM knowledge of local African music and Sheng is weak and patchy. Kids' accounts are excluded, and privacy is spelled out.

### Cited Findings
- **Songs that don't exist or are unavailable / wrong versions:** YouTube Ask Music draws only on the licensed catalogue and "prioritiz[es] official releases" with no synthetic music or unofficial remixes — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en). YouTube's catalogue includes remixes, live versions, covers and DJ sets, so version choice matters — [TechCrunch](https://techcrunch.com/2026/09/23/youtube-music-gets-more-conversational-with-new-ai-features/)
- **LLMs invent music facts:** ChatGPT has made up details about the music app Soundslice so often that the founder built the invented feature — [TechCrunch, July 2025](https://techcrunch.com/2025/07/09/chatgpt-hallucinated-about-music-app-soundslice-so-often-the-founder-made-the-lie-come-true). A Gemini user reported serious hallucinations about composers — [Goodreads blog](https://www.goodreads.com/author_blog_posts/24675164-gemini-has-serious-hallucinations-at-least-when-you-ask-about-composers?tab=book)
- **African music knowledge:** A Pulse Uganda reporter asked ChatGPT for top Ugandan musicians and got doubtful song descriptions plus a 2021 cutoff warning — [Pulse Uganda, 2024](https://www.pulse.ug/story/i-asked-chatgpt-to-name-top-ugandan-musicians-here-is-the-response-2024073108251883843). A Kenyan writer's AI chat on rhumba "went off track" (headline only, not read) — [Nation](https://nation.africa/kenya/life-and-style/weekend/how-conversation-with-ai-on-rhumba-went-off-track-5566508). TechCabal framed AI rankings of Afrobeats artists as showing "global bias" (snippet; page blocked) — [TechCabal, Sept 2025](https://techcabal.com/2025/09/11/ai-ranks-the-greatest-afrobeats-artists/)
- **Swahili/English/Sheng prompts:** An ACL 2025 study of 7 LLMs on Swahili–English–Sheng WhatsApp messages found GPT-4-class models best at nuance, while all models "struggled with cultural nuance" — [arXiv 2406.00343](https://arxiv.org/pdf/2406.00343). A 2025 Swahili benchmark covers Sheng, dialects and code-mixing — [arXiv 2508.14051](https://arxiv.org/html/2508.14051v1). A small-model study found models often answered in English to Swahili prompts (date unclear) — [NeurIPS listing](https://neurips.cc/virtual/2026/162776)
- **Explicit content / kids:** Ask Music is not available on supervised accounts, is 18+ in the EU and some markets, and blocks policy-violating or sensitive prompts — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en). Maestro blocks offensive prompts — [About Amazon](https://www.aboutamazon.com/news/entertainment/amazon-music-maestro-ai-playlist-generator)
- **Privacy:** Google lists exactly what Ask Music uses: the query, session, listening and watch history, top artists, what's on screen, and Search info. Human reviewers may read de-identified chats, kept for up to 3 years. History follows the user's settings and can be deleted in My Activity. Chats aren't used for ads — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en)
- **User skips a lot / repetition:** Users ask for a familiar/new slider and an artist snooze — [Spotify Community](https://community.spotify.com/t5/Live-Ideas/Make-Spotify-DJ-less-repetitive/idi-p/5809645)
- **Rate/availability limits:** All the big features are Premium-only and English-first at launch, with region lists — [Spotify Newsroom](https://newsroom.spotify.com/2025-05-13/dj-voice-requests/); [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en)

### Inferences
- **Resolve before showing:** For each AI-suggested song, search YouTube Music (the main source), then Spotify. Prefer an official "song" result over a video. Reject titles containing "live", "remix", "sped up", "slowed", "cover", "8D" or "nightcore" unless the user asked for them. Drop items with no confident match, and quietly fill the gap with YouTube radio from a matched seed. Never show a song the user can't play.
- **Local music:** Don't trust the model's own memory for Bongo Flava or Singeli. Feed it real names from the user's history and from YouTube Music charts and Home shelves for Tanzania, and ask it to pick and order rather than invent. New releases after the model's cutoff come from the same catalogue data.
- **Sheng/Swahili:** Accept mixed prompts. Reply in the user's language, and keep replies short so wrong phrasing matters less. Show chips in Swahili and English.
- **Duplicates across YouTube and Spotify:** Remove duplicates by normalised title plus main artist (and duration within a few seconds) before building the queue. This is my inference; no source found.
- **Offline / 2G:** Show the last AI mix saved on the phone first. Send one small text request (no audio/voice upload by default). Fall back to normal YouTube radio when the AI times out (matches AGENTS.md rule 3).
- **Cold start:** With little history, show general Tanzania/genre chips ("Bongo Flava mpya", "Amapiano ya weekend") instead of "based on your taste".
- **Privacy:** Copy Google's plain list: say what is sent and where, and give a "clear AI history" button.

### Gaps
- I found no published test of ChatGPT, Gemini or Claude on Bongo Flava, Singeli or Amapiano titles specifically. The 2024 VU Amsterdam thesis on ChatGPT song knowledge was not read in full — [thesis PDF](https://home.cltl.labs.vu.nl/static/data/theses/thesis_Alyssa_MacGregor-Hastie_2024.pdf)
- I found no source on how services handle region-blocked AI picks, LLM rate limits mid-session, or data-cost-aware AI design.

## AI music features for African markets (Boomplay, Audiomack, Mdundo)

### Takeaway
I found no conversational or "AI DJ" feature at Boomplay, Audiomack or Mdundo. Audiomack uses machine-learning recommendations with a regional layer, but it publicly bets on human curation, free offline downloads and data-bundle deals for African users.

### Cited Findings
- Audiomack's recommendations come from Recombee: an ensemble for song suggestions, end-of-queue recommendations and radio, updated in near real time, with a geolocation layer for 100+ cultural regions (vendor-reported) — [Recombee case study](https://recombee.com/case-studies/audiomack)
- Audiomack says "algorithms can sustain listening habits, but humans create stars". It runs human-picked "UpNow" artists, free downloads and offline play (versus Spotify's ₦900/month offline paywall in Nigeria), and an MTN Nigeria data-bundled streaming deal — [The Condia, Jan 2026](https://thecondia.com/audiomack-50m-users-human-curation/)
- Audiomack passed 50M monthly users — [Music Business Worldwide](https://www.musicbusinessworldwide.com/audiomack-reaches-50-million-monthly-active-users-globally/)
- Boomplay has a "Listening Insights" feature in the For You header. It is analytics, and AI use is not stated — [Music In Africa](https://www.musicinafrica.net/node/341015). Boomplay partnered with AirtelTigo for cheaper streaming — [MyJoyOnline](https://www.myjoyonline.com/boomplay-partners-with-airteltigo-to-make-music-streaming-more-affordable%EF%BF%BC)
- Big-service AI playlist launches in 2026 named no African markets — [Music In Africa](https://musicinafrica.net/magazine/apple-music-youtube-launch-ai-playlist-tools/). Ask Music says it is in all YouTube Music Premium regions except Hungary — [Google Help](https://support.google.com/youtubemusic/answer/17090260?hl=en)

### Inferences
- There is an opening. No African-focused app was found with a Swahili-aware "Ask" feature. Local players put data cost and offline first, so Kilex's AI should be light and optional, with offline-saved results.

### Gaps
- Nothing found on Mdundo AI or recommendation features. I found no 2025–2026 Boomplay AI announcement.
