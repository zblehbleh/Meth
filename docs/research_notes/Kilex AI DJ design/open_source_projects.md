# Open-source AI DJs, LLM playlist generators and LLM music recommenders (as of Nov 2026)

Scope: how real open-source projects built "LLM + music" features, and what Kilex Music (YouTube Music player + Spotify extension, AI as an extension using the listener's own free Gemini key) can learn from them. Star counts are as shown on GitHub when fetched (Nov 2026). Most repos show no dates on the fetched page, so "recent" means "active-looking", not a confirmed date.

## Which projects exist (names, links, stars, stack)?

### Takeaway
The field splits into three groups. (1) Small "LLM writes a playlist, then search Spotify/YouTube" apps, mostly 0-star portfolio projects. (2) Self-hosted library tools for Navidrome/Plex/Jellyfin, which ground the LLM in a known library; these are the best-built and most popular (AudioMuse-AI ~3k stars, SubWave ~1.7k). (3) "AI radio station" projects that pair an LLM script writer with TTS over Liquidsoap/Icecast. No large open-source "Spotify DJ clone" for phones turned up.

### Cited Findings
**AI radio / DJ with a talking host**
- **SubWave** (perminder-klair/subwave): "Personal internet radio: Agentic AI DJ". About 1.7k stars, 143 forks, 2,339 commits on `develop`, 43 open issues. Stack: Node.js controller, Next.js 15 UI, Liquidsoap, Icecast, Navidrome (Subsonic API), Vercel AI SDK. LLMs: Ollama, Anthropic, OpenAI, Google, DeepSeek, OpenRouter. TTS: Piper, Kokoro, Chatterbox, PocketTTS, OpenAI, ElevenLabs. Also exposes an MCP server. — [GitHub](https://github.com/perminder-klair/subwave)
- **deadair** (robert-dean/deadair): a self-hosted AI radio station. About 144 stars, 2,533 commits, release 0.55.0. Sources: Navidrome, Jellyfin, Emby, Plex, Spotify, YouTube Music (via yt-dlp), Apple Music, Pandora. Stack: Node/Koa, PostgreSQL, Redis, Liquidsoap, Icecast. Includes a Kotlin/Compose Android app. TTS: Kokoro, Chatterbox, Rhapsode, ElevenLabs. MIT. — [GitHub](https://github.com/robert-dean/deadair)
- **radio-dj** (johncrash64/radio-dj): a 24/7 AI DJ radio as a single Go binary (~9 MB) with ffmpeg and Icecast. About 63 stars. LLMs: GLM, OpenAI, OpenRouter, Ollama, Groq, any OpenAI-compatible endpoint (bring your own key). TTS: edge-tts by default, also Piper and `say`. — [GitHub](https://github.com/johncrash64/radio-dj)
- **radio-dj** (e13h/radio-dj): an AI DJ for Navidrome. Python, Liquidsoap, Icecast, Kokoro TTS, Claude Haiku. 0 stars, 5 commits (tiny). — [GitHub](https://github.com/e13h/radio-dj)
- **ai-radio-host** (matyas-zavora/ai-radio-host): a Linux GTK4 app that talks between songs of your own Spotify playlist. Python, Claude or Ollama, Google Cloud TTS (Chirp 3 HD) or Piper. 0 stars, 57 commits; the author says it is "vibecoded" with Claude Code. — [GitHub](https://github.com/matyas-zavora/ai-radio-host)
- **Radio-Intelligence** (Julian-Donald-Von): a fully local AI radio using Ollama + Qwen and MeloTTS (showcase README only). — [GitHub](https://github.com/Julian-Donald-Von/Radio-Intelligence)
- **spotify-for-hackers** (anirxdh): a hackathon project with four AI DJ hosts, each mapped to an ElevenLabs voice. A Groq-hosted Llama writes a one-line intro for the next track as the song nears its end. Previews come from iTunes, not Spotify. Known only from a search summary of the hackathon page; I did not check it directly. — [ElevenLabs hacks page](https://hacks.elevenlabs.io/submissions/295abc43-8612-4ad3-9de4-863adaa56565)
- Others seen only in search results (not checked): Rowerguy508/ai-radio-dj, scrappylabsai/scrappy-radio (Gemini), resonantravine/ai-radio-agent (two hosts, ElevenLabs), and the halpradio issue #25 proposing Piper + local LLM. — [GitHub topic ai-radio](https://github.com/topics/ai-radio), [halpradio #25](https://github.com/halpworld/halpradio/issues/25)

**Library-grounded playlist tools (self-hosted servers)**
- **AudioMuse-AI** (NeptuneHub): about 3.0k stars, 176 forks, 3,604 commits. Uses sonic analysis (audio embeddings; CLAP files in the repo) for similar songs, "Song Paths" between two tracks, clustering, text search ("calm piano songs") and AI "Instant Playlists". Works with Navidrome, Jellyfin, LMS/Lyrion, Emby and Plex. Flask + worker containers, PostgreSQL. — [GitHub](https://github.com/NeptuneHub/AudioMuse-AI)
- **MediaSage** (ecwilsonaz/mediasage): "Every track it suggests, you actually own." Plex and Jellyfin. About 141 stars, 218 commits, MIT. Python/FastAPI, rapidfuzz, SQLite cache. LLMs: Anthropic, OpenAI, Gemini, Ollama. — [GitHub](https://github.com/ecwilsonaz/mediasage)
- **MagicLists AI Curator** (pirus99): Navidrome/Jellyfin. Google, OpenRouter, Groq or Ollama. Playlist types "This Is Artist", "Genre Mix", "Re-Discover Weekly". — [GitHub](https://github.com/pirus99/magic-lists-ai-curator)
- **Digarr**: pushes discovery playlists to Navidrome, Jellyfin or Plex, or exports M3U/XSPF. Anthropic, OpenAI, Gemini, Ollama. — [Docker Hub](https://hub.docker.com/r/iuliandita/digarr)
- **aidj** (lolimmlost/aidj): a TypeScript Navidrome AI-DJ app with 193 open issues. Issue #172 proposes library-grounded AI playlists. — [Issue #172](https://github.com/lolimmlost/aidj/issues/172)

**Spotify LLM playlist makers**
- **music-gippity** (r4iju): Next.js/Vercel, tRPC, Drizzle/Turso, OpenAI + Gemini streaming NDJSON. Has an eval harness. 0 stars, 13 commits, but well engineered. — [GitHub](https://github.com/r4iju/music-gippity)
- **ai-playlist-generator** (maurorusso22): a conversational playlist builder. Streamlit + Gemini 3.5 Flash-Lite (local) / Claude Haiku 5.5 (production) + Spotify Web API on the GCP free tier. 0 stars, 76 commits, detailed README. — [GitHub](https://github.com/maurorusso22/ai-playlist-generator)
- **spotifai** (jeremy6680): Python/FastAPI + Claude. — [GitHub](https://github.com/jeremy6680/spotifai)
- Older or simpler ones: mixmate (CryogenicPlanet, OpenAI), playlistGPT (rzwink, OpenAI), mood-playlist-ai, llmusic (dtpreda; its README warns the third-party-hosted model may stop working). — [mixmate](https://github.com/CryogenicPlanet/mixmate), [playlistGPT](https://github.com/rzwink/playlistGPT), [mood-playlist-ai](https://github.com/Chukwuebuka-2003/mood-playlist-ai), [llmusic](https://github.com/dtpreda/llmusic)
- **Telegram AI DJ bot** (Show HN): Go. Adds songs to a shared Spotify playlist. An LLM runs "4 stages" of disambiguation for natural-language requests; Spotify links are added at once; YouTube/Apple links are resolved and confirmed. Has duplicate detection. — [HN](https://news.ycombinator.com/item?id=45844519)
- **Back2Back** (Show HN, Apple Music, macOS/iOS, open source, beta): three LLM passes. An LLM picks tracks per DJ persona, another LLM matches them to Apple Music, and a final LLM checks that the matched track fits the persona. It uses GPT-5 with web search to write persona style guides. — [HN](https://news.ycombinator.com/item?id=45902574)

**YouTube Music + LLM (closest to Kilex)**
- **melodi-ai** (nithin261829): "Context-aware AI DJ: an LLM agent with tool calling and structured outputs that builds playlists of real songs." Python, FastAPI, Claude Haiku 5.5, ytmusicapi. The author flags possible conflict with YouTube's Terms of Service. — [GitHub](https://github.com/nithin261829/melodi-ai)
- **AI_Playlist_Curator** (AbhishekBarali): uses ytmusicapi and Gemini (default gemini-2.0-flash, so older) to make sub-playlists from your existing YouTube Music playlists. — [GitHub](https://github.com/AbhishekBarali/AI_Playlist_Curator)
- **playlist-sorter** (chungsyon): sorts a YouTube Music playlist into vibe playlists using Gemini's free tier, with Claude CLI as a fallback. The user reviews every assignment before anything is written. Notes that ytmusicapi is unofficial and can break. — [GitHub](https://github.com/chungsyon/playlist-sorter)
- **Playlist_Generator** (KBaiju37, Streamlit + Gemini + YouTube Data API), **ytm-studio** (MrTeliot38, client-side, Gemini + YouTube Data API v3), **ytmusic-classifier** (Gemini 2.5 Flash). — [Playlist_Generator](https://github.com/KBaiju37/Playlist_Generator), [ytm-studio](https://github.com/MrTeliot38/ytm-studio), [ytmusic-classifier](https://github.com/DevOpsByNavin/ytmusic-classifier)
- **PixelMusic** (Xing1P): an Android Material 3 YouTube Music client with "Gemini AI playlist helpers". It is the closest in shape to Kilex (Android YouTube Music client + Gemini), but I did not check its internals. — [GitHub](https://github.com/Xing1P/PixelMusic)

### Inferences
- The projects with the most stars and commits (AudioMuse-AI, SubWave, deadair) never let the LLM invent a catalogue. They work from a known library or from audio embeddings. The "ask ChatGPT for 20 songs" repos stay small.
- PixelMusic and deadair (Kotlin/Compose Android app with a YouTube Music source) are the closest relatives to Kilex and worth a code read.

### Gaps
- Exact last-commit dates were not visible on the fetched pages, so I could not confirm which projects are active in late 2026.
- I did not inspect the PixelMusic, AudioMuse-AI chat, or spotify-for-hackers source code.

## Architecture patterns: LLM-names-then-search vs retrieval-first vs embeddings. Which worked better?

### Takeaway
Retrieval-first works better and is the more mature pattern: code builds a candidate list from a real catalogue or radio, and the LLM only picks, ranks and orders by number or ID. "LLM generates names, then search" still works for open-ended discovery, but loses about 10–20% of picks and needs over-generation. Embeddings are good for "sounds like" but break on vague or contradictory text.

### Cited Findings
- **MediaSage (retrieval-first):** the pipeline is analyse the prompt into filters, filter the library, randomly sample if too large for context, let the LLM select from the list, fuzzy-match the selections back to the library (rapidfuzz), then save. It contrasts "AI recommends from infinite catalog" with "AI only sees your library." — [MediaSage](https://github.com/ecwilsonaz/mediasage)
- MediaSage's lesson on order: filtering last gave "a 4-track playlist" when 25 were asked for and only 4 existed in the library, so it filters first. — [MediaSage](https://github.com/ecwilsonaz/mediasage)
- **melodi-ai (retrieval-first with tools):** songs come only from human-curated YouTube Music playlists. The model picks from numbered lists and "code checks every one, so it can't invent songs"; numbers not on the list are dropped. The candidate pool is 331 songs, narrowed to 40 before the model orders them. Its five agent tools are `search_catalog`, `get_playlist_tracks`, `get_radio`, `rank_candidates` and `finish_mix`. — [melodi-ai](https://github.com/nithin261829/melodi-ai)
- **SubWave offers two modes** with the same recency and artist rules:
  - "Track Shortlist": the controller builds candidates from rotating passes over moods, energy, genres and eras, and the model makes "one structured call: pick one of these". It tops up from starred and then random tracks if fewer than 4 candidates are left. It suits small local models that handle tool loops badly.
  - "Agentic Tools" (the default): the model gets discovery tools (similar songs, search by sound, lyrics, mood, energy, genre, deep cuts) and commits with a `done` call. It takes several round-trips per track, so more tokens and time. It is bounded by an "Agent deadline", and "a safe controller fallback keeps the broadcast moving if no choice arrives in time."
  — [SubWave concepts](https://github.com/perminder-klair/subwave/blob/develop/docs/concepts.md)
- **LLM-names-then-search (maurorusso22):** the LLM suggests title/artist/album/year. The resolver runs Spotify search (`limit=5`) with difflib similarity and drops anything below a threshold. It keeps the first N that resolve. — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator)
- **music-gippity:** the LLM proposes and Spotify resolves. For "Discover" it uses MusicBrainz and Last.fm candidates instead, capped by what the listener already knows. — [music-gippity](https://github.com/r4iju/music-gippity)
- **aidj issue #172:** proposes LLM concept → structured candidates (artist, optional title, reason) → Navidrome `search3` resolve, dropping misses → dedupe, cap per artist, order for flow → user preview → one write. It calls this "Grounded, low-risk" and says "generic AI track lists are useless if the user doesn't own the songs." — [aidj #172](https://github.com/lolimmlost/aidj/issues/172)
- **Embeddings (AudioMuse-AI):** audio analysis for similar songs, song paths and text search, "without relying on metadata or external APIs". — [AudioMuse-AI](https://github.com/NeptuneHub/AudioMuse-AI)
- **Embedding failure mode:** in a Medium write-up, when the LLM's song descriptions contradicted each other, "the LLM just generalized all the vectors", and results became vague, almost random. — [Medium (muaz335)](https://medium.com/@muaz335/do-spotify-playlists-never-match-your-mood-yeah-same-heres-how-i-built-an-llm-to-fix-it-597c8054f32f)
- **Spotify API constraint:** spotifai says the recommendations endpoint has been blocked since late 2024, so it uses search with LLM-generated queries. Adding tracks to a playlist returns 403 in development mode, so its playlists are created empty. — [spotifai](https://github.com/jeremy6680/spotifai)

### Inferences
- For Kilex, the natural "catalogue" is what the app already has: YouTube Music radio, Spotify radio, the user's likes, history and playlists, plus search results. Build a numbered candidate list (~30–60) from these and let Gemini pick and order by number. That is the melodi-ai / SubWave Shortlist pattern, and it makes hallucination impossible by construction.
- Keep LLM-names-then-search only for "discover something new / off my radar" requests. Then resolve through the existing YouTube Music search and Spotify→YouTube matcher, and drop misses.
- SubWave's two-mode design maps well to a free Gemini key: Shortlist (one call) as the default, with agentic tool loops optional, since they cost several calls per track and free-tier limits are tight.

### Gaps
- No project published a head-to-head quality comparison of the two approaches. The evidence is design choices, failure anecdotes and the resolution-rate numbers in the next section.

## How do they handle made-up songs, wrong artists, songs not on the service, duplicates and versions?

### Takeaway
Everyone checks each pick against the real catalogue and drops or replaces misses. Typical loss is 10–20%, so projects ask for 20–30% more songs than needed. Duplicates and per-artist caps are enforced in code, not trusted to the LLM. Live, remix and sped-up versions are almost never handled explicitly, which is a gap Kilex must close itself.

### Cited Findings
- About 10–20% of LLM-suggested tracks do not resolve against a streaming catalogue ("Expect 80-90% of suggestions to resolve"). The causes are made-up tracks, obscure releases missing from the service, or misspellings that fuzzy matching catches. — [MusicAPI blog](https://musicapi.com/blog/building-ai-powered-playlists-music-apis-llms)
- The MusicAPI blog's fuzzy-match recipe:
  - normalise (lowercase, strip apostrophes and punctuation, collapse spaces);
  - score exact = 1.0, substring = 0.8, otherwise word overlap;
  - weight title 0.6 and artist 0.4, and reject scores of 0.5 or below;
  - over-generate by 25–30%, and retry up to 3 times asking for the shortfall + 5.
  — [MusicAPI blog](https://musicapi.com/blog/building-ai-powered-playlists-music-apis-llms)
- maurorusso22's system prompt says "Over-generate by 20%" (16 requested → 20 candidates). Unresolved picks are dropped silently. There is deliberately "no automatic 'replace missing tracks' loop, because it would feed Spotify-derived data back into the LLM" (a Spotify developer-policy concern). — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator)
- music-gippity:
  - unfound songs are retried with plain-text search, then replaced in place by a substitute from the same engine;
  - searches are limited to the listener's market, and tracks marked unplayable there are never used;
  - its invariant is "nothing read from Spotify ever enters an engine request", enforced by a test with sentinel strings.
  — [music-gippity](https://github.com/r4iju/music-gippity)
- Back2Back uses a second LLM to match picks to Apple Music and a third to check that the matched track fits the persona. — [HN](https://news.ycombinator.com/item?id=45902574)
- melodi-ai merges duplicate uploads, removes recent plays from candidates, and checks the final order in code. Its evals caught "the same artist playing twice in a row", which was then fixed in code. — [melodi-ai](https://github.com/nithin261829/melodi-ai)
- SubWave caps each artist at three tracks in Shortlist mode. Repeating a recent artist or album "may trigger a re-pick". — [SubWave concepts](https://github.com/perminder-klair/subwave/blob/develop/docs/concepts.md)
- AudioMuse-AI has "built-in duplicate detection" that recognises the same song across servers. — [AudioMuse-AI](https://github.com/NeptuneHub/AudioMuse-AI)
- An NLP4MusA 2026 workshop paper ("Exploring LLM-driven Intent-based Music Recommendations") reportedly measures the share of hallucinated tracks per model, with the worst model at 15.6%. Caution: this figure comes from a search-result summary only. I could not read the PDF text, so the model names and the exact method are unverified. — [ACL Anthology PDF](https://aclanthology.org/2026.nlp4musa-1.7.pdf)
- The author of the choon.app DJ tagger states that LLMs alone hallucinate, so the tool combines metadata, audio DSP and ML. — [HN](https://news.ycombinator.com/item?id=47780619)

### Inferences
- Kilex already has the pieces for a strict resolver: YouTube Music search, Spotify search, and the Spotify→YouTube matcher. Add version rules in code:
  - reject titles with "live", "remix", "sped up", "slowed", "nightcore", "karaoke", "cover" or "8D" unless the user asked for them;
  - prefer official "Song" results over "Video" results;
  - dedupe on normalised title + primary artist, not on video ID, since the same song has many uploads.
- Following music-gippity and maurorusso22, do not paste raw Spotify API data into Gemini prompts beyond what is needed. That keeps Kilex clear of the Spotify developer-policy concern and keeps prompts small.

### Gaps
- No project documented explicit live/remix/sped-up filtering.

## Prompt and output formats, songs per call, tokens, cost and latency

### Takeaway
Structured JSON is universal: a list of `{title, artist}` (sometimes album, year and reason), or picks given as candidate numbers or IDs. Typical batches are 15–36 songs per call. Reported runs are cheap and take about 10–15 s end to end. Reasoning or "thinking" mode adds latency without better picks.

### Cited Findings
- **MusicAPI blog prompt:** "Return a JSON array of exactly 20 tracks" as `[{"title": ..., "artist": ...}]`. LLM inference takes 2–5 s, resolving 20–25 tracks in parallel takes 3–8 s, end to end is under 15 s, and cached popular prompts take under 2 s. Searches run with concurrency 5 and results are cached for 24 h. — [MusicAPI blog](https://musicapi.com/blog/building-ai-powered-playlists-music-apis-llms)
- **maurorusso22 schema:**
  - The LLM returns `AssistantTurn {intent: clarify|propose_playlist|revise_playlist|off_topic, criteria, message, playlist?}`.
  - `PlaylistCriteria` has genres, moods, years, artists, albums, songs and other_constraints.
  - `TrackSuggestion` has title, artist, and optional album and year.
  - Default 16 tracks, clamped 1–30. The system prompt is about 550 tokens.
  - Latency targets are clarification P95 ≤ 3 s and a 16-track playlist P95 ≤ 10 s.
  - A Gemma 4 26B intent gate runs with a 3 s timeout and fails open.
  - Prompt caching was skipped because the prefix barely clears the minimum and the cache would expire between requests.
  - It notes Gemini's free tier gives "a few hundred requests per day", and that Google Search grounding on Gemini 3+ needs billing.
  — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator)
- **music-gippity:**
  - One curator system prompt (persona, no repeated artists, era/subgenre spread, exact spelling, NDJSON output) plus the brief.
  - Results stream as NDJSON so tracks appear one by one.
  - A creativity setting maps to temperature plus an instruction clause.
  - "Reasoning is off on both engines; it added around 15 s before the first track without improving picks."
  - `bun run eval` runs 8 briefs with a Gemini judge.
  — [music-gippity](https://github.com/r4iju/music-gippity)
- **melodi-ai:** each LLM call is 2–4K tokens; sending the whole catalogue of 3,364 playlists would be about 40K. The pipeline mode costs $0.0014 and takes 12 s per mix; the agent mode costs $0.0030 and takes 14 s. Haiku was "about 29 times cheaper" than Opus with similar mixes. The output gives order, title and a reason per song. — [melodi-ai](https://github.com/nithin261829/melodi-ai)
- **MediaSage:** typical cost per run is Gemini $0.03–0.25, Anthropic $0.01–0.40 and OpenAI $0.01–0.20. Up to about 22k tracks per context. Grouping 200 genre tags took about 4,500 tokens and 20 s. Every scheduled refresh "costs what generating the playlist cost". — [MediaSage](https://github.com/ecwilsonaz/mediasage)
- **e13h/radio-dj:** uses `claude-haiku-5-5` at `effort: low`, "one short request per song". — [e13h/radio-dj](https://github.com/e13h/radio-dj)
- **SubWave:** a daily token budget degrades in tiers. Past a soft threshold it drops optional work; at the cap it stops calling the model and plays a fallback playlist ("Music never stops"). — [SubWave concepts](https://github.com/perminder-klair/subwave/blob/develop/docs/concepts.md)
- **radio-dj (Go):** an "LLM Director" plans a batch ("tanda", default 8 songs) in one structured call, covering both setlist and DJ talk. — [johncrash64/radio-dj](https://github.com/johncrash64/radio-dj)

### Inferences
- For a free Gemini key, batching matters more than per-call cost. Plan a block of about 8–10 songs plus all the DJ lines in one structured call (the radio-dj "tanda" pattern), rather than one call per song. Use Flash/Flash-Lite with thinking off or low (music-gippity's latency finding).
- Send candidates as compact numbered lines (for example `12|Title|Artist|src`) and ask for numbers back. That keeps calls in the 2–4K token range melodi-ai reports.
- Stream or show partial results: start playing the first resolved pick while the rest resolve.

### Gaps
- None of the fetched projects published measured Gemini free-tier latency on mobile networks or exact per-call token counts for Gemini.

## TTS and commentary: how open-source AI DJs make the host talk

### Takeaway
The common pattern: the LLM writes a short script grounded in fetched facts (Wikipedia, MusicBrainz, Last.fm, the user's own play stats), names are filled in by code, and TTS renders it while the current song plays. A template line is the fallback if anything fails. Lines are short, about 15–25 s, and usually not after every song.

### Cited Findings
- **ai-radio-host:**
  - Breaks are "15–25 seconds of speech", every few songs (default 3).
  - "Each break is prepared while the current song is still playing."
  - The queue is read about 30 s before the song ends and again just before speaking; if the next song changed, the break is skipped.
  - Facts come only from Wikipedia (host language, then English) and MusicBrainz, and "the AI is told to use only the facts the app found". If nothing is found, it does a plain intro with no trivia.
  - Song and artist names go in via `{song}`/`{artist}` placeholders filled by code, and the script is validated.
  - "Small local models slip more often."
  - TTS is Google Chirp 3 HD (free to 1M characters a month; it switches to Piper at 900k) with Piper offline as fallback.
  - The talk-over-music (ducking) mode conflicts with Spotify's Developer Policy and is off by default.
  — [ai-radio-host](https://github.com/matyas-zavora/ai-radio-host)
- **e13h/radio-dj:**
  - Short, medium and long breaks with weights, and optional segments (fun fact, stats).
  - Stats segments cite all-time top songs, the last 30 days' heavy rotation, top artists and never-played counts; deep dives use the artist bio (Last.fm via Navidrome).
  - Personas and pronunciation fixes.
  - Fallback is a template ("That was X by Y") when there is no key or the key is rejected, retrying Claude an hour later.
  - Breaks are skipped when there are no listeners.
  - `overlap_seconds` (0–3) lets the DJ talk over the song's end.
  — [e13h/radio-dj](https://github.com/e13h/radio-dj)
- **johncrash64/radio-dj:** segment types are track intros, station IDs, time/weather, curiosity facts (web search or Wikipedia) and request shoutouts. A `dj_talk` level (low/regular/high/verbose) sets how chatty the DJ is. Editable "skills" text files hold the prompts. The next batch is prefetched (LLM + TTS). Mid-song speech ducks the music with ffmpeg `sidechaincompress`. — [johncrash64/radio-dj](https://github.com/johncrash64/radio-dj)
- **deadair:**
  - Each presenter has a persona with "a voice, a diction, how much rope it is given and how brief it is".
  - Facts must be sourced: "a claim with no source is not expressible in the schema."
  - If a model's output fails a check, the station uses stored phrasings ("The floor cannot fail, which is the whole design").
  - Rendering runs in stages: words, then audio.
  - A presenter "keeps a notebook of things it has said", and a log shows past breaks.
  — [deadair](https://github.com/robert-dean/deadair)
- **SubWave:** speech ducks the music. Pacing changes by time of day (slower in the small hours, faster at commute times). Each persona has its own voice and writing style. — [SubWave](https://github.com/perminder-klair/subwave), [concepts](https://github.com/perminder-klair/subwave/blob/develop/docs/concepts.md)
- **spotify-for-hackers:** a one-line intro per next track from a Groq Llama, voiced by ElevenLabs, made near the end of the current song (from a search summary only). — [ElevenLabs hacks](https://hacks.elevenlabs.io/submissions/295abc43-8612-4ad3-9de4-863adaa56565)
- **TTS engines in use:** Kokoro (local, OpenAI-compatible), Piper (offline), edge-tts, Google Cloud TTS Chirp 3 HD, ElevenLabs, Chatterbox, MeloTTS. — [e13h](https://github.com/e13h/radio-dj), [subwave](https://github.com/perminder-klair/subwave), [johncrash64](https://github.com/johncrash64/radio-dj), [Radio-Intelligence](https://github.com/Julian-Donald-Von/Radio-Intelligence)

### Inferences
- For Kilex on Android, Android's built-in TextToSpeech is the obvious zero-cost option. Gemini's own TTS could be a richer option on the same key (not checked here). Either way:
  - generate the line about 30 s before the song ends;
  - re-check the queue before speaking (ai-radio-host's trick for skips and queue changes);
  - fall back to a template line on any failure or time-out, matching Kilex's "extension never slows the app" rule.
- Let code insert song and artist names, and only feed facts the app actually has: play counts, "you liked this in 2024", the radio source. This prevents made-up trivia.
- Ducking or talking over Spotify playback may be a Spotify policy issue, per ai-radio-host. It is safer to speak in the gap or over YouTube-sourced audio.

### Gaps
- I found no published numbers on TTS latency or listener reaction to how often the DJ should talk.

## Repetition avoidance, skip handling and memory of past sessions

### Takeaway
Repetition is handled in code with recency weighting, per-artist caps, re-picks and "recently offered" penalties. Skip handling is barely documented in any project. Memory is mostly a local database of plays plus, in deadair, a "notebook" of what the host has already said.

### Cited Findings
- **e13h/radio-dj:** the "rotation" mode weights each song by how long since it was last heard, damped by play count. `favorites_share` reserves picks for top songs. History is kept in SQLite. — [e13h/radio-dj](https://github.com/e13h/radio-dj)
- **SubWave:** artist cap of 3, re-pick on a recent artist or album, a soft penalty for tracks offered but not chosen. Likes influence rotation only if opted in, as "a weighted preference, never a lock" (top 10 liked in 30 days). — [SubWave concepts](https://github.com/perminder-klair/subwave/blob/develop/docs/concepts.md)
- **melodi-ai:** recent plays are removed from candidates, and code fixes the same artist playing back to back. — [melodi-ai](https://github.com/nithin261829/melodi-ai)
- **deadair:** "no per-listener shuffle and no skip button" (a broadcast model). The presenter notebook and "What it said" log give script memory. — [deadair](https://github.com/robert-dean/deadair)
- **ai-radio-host:** skips the prepared break if the queue changed. Changing the queue in the last seconds can make the host introduce the wrong song (a known issue). — [ai-radio-host](https://github.com/matyas-zavora/ai-radio-host)
- **maurorusso22:** session memory is the chat history plus the current draft, stored in Firestore. — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator)

### Inferences
- Kilex can treat a skip within the first ~30 s as a negative signal: drop that artist or style from the current block and refill from the candidate list in code without a new LLM call. Store a short per-session summary ("liked: X; skipped: Y") to send in the next planning call. This is my own design suggestion; no project documented skip learning.
- Keep a list of recent DJ lines and send it as "don't repeat these" (deadair's notebook idea).

### Gaps
- No project documented skip-based learning, or memory of sessions across days beyond play history.

## Known failures and complaints from issue trackers and READMEs

### Takeaway
Reported problems are practical, not exotic: API limits and changes (Spotify development mode, the deprecated recommendations endpoint, unofficial ytmusicapi breaking), wrong songs after queue changes, small models ignoring instructions, cost leaks, and the LLM repeating artists. Public issue threads with user complaints were sparse in what I could fetch.

### Cited Findings
- Spotify development mode allows at most 5 allow-listed users and needs Premium for the owner. — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator), [ai-radio-host](https://github.com/matyas-zavora/ai-radio-host)
- `POST /playlists/{id}/tracks` returns 403 in development mode, and the recommendations endpoint has been blocked since late 2024. — [spotifai](https://github.com/jeremy6680/spotifai)
- deadair: with only the library authorisation and not the playback one, "your playlists list correctly and every record is dropped." — [deadair](https://github.com/robert-dean/deadair)
- ytmusicapi is unofficial and can break ([playlist-sorter](https://github.com/chungsyon/playlist-sorter)). In melodi-ai, "one category page made `ytmusicapi` crash", so the author wrote a tolerant parser ([melodi-ai](https://github.com/nithin261829/melodi-ai)).
- "Small local models slip more often" at sticking to provided facts. — [ai-radio-host](https://github.com/matyas-zavora/ai-radio-host)
- MediaSage:
  - "no login, so anyone who can reach it can create a schedule that spends your AI credit";
  - schedules pause after 3 failures;
  - "a failed sync never replaces a good cache";
  - its predecessor Sonic Sage lost its base when Tidal integration ended in October 2024.
  — [MediaSage](https://github.com/ecwilsonaz/mediasage)
- maurorusso22: Haiku's web-search filtering "sometimes printed nothing", so it switched to direct calls. — [ai-playlist-generator](https://github.com/maurorusso22/ai-playlist-generator)
- Several authors call their projects "vibe-coded" or "probably not production-ready". — [HN Telegram bot](https://news.ycombinator.com/item?id=45844519), [ai-radio-host](https://github.com/matyas-zavora/ai-radio-host)

### Inferences
- Kilex's design should assume any source (Spotify API, YouTube Music internals, the Gemini free tier) can fail or be rate-limited at any time. Keep a non-AI fallback (plain YouTube Music or Spotify radio) so music never stops, like SubWave and deadair.

### Gaps
- I could not fetch the full issue lists for SubWave (43 open), aidj (193 open) or AudioMuse-AI, so user complaints about pick quality or repetition there are not covered.
