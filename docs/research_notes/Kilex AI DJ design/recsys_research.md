# LLM-based music recommendation, AI DJs and playlist sequencing (science and industry, as of Nov 2026)

Scope: what papers and engineering blogs show works, for an AI DJ where candidates come from YouTube Music and Spotify (radio, search, history, new releases) and a small LLM call (Gemini Flash / Flash-Lite) ranks, orders and writes short DJ lines.

## 1. Spotify (and other industry) engineering on DJ, LLMs in recs, Prompted Playlist, explanations, generative retrieval

### Takeaway
Industry has converged on "retrieve with classic systems, let an LLM interpret intent, pick or filter from a closed candidate set, and explain". Spotify uses an LLM agent that calls tools, a small distilled router for speed, and preference tuning (DPO) on engagement. Amazon Music shows a small (4B) model filtering a closed list of about 50 tracks, outputting only the rejects, is accurate and cheap. Generative retrieval with semantic IDs (Spotify, YouTube PLUM) needs model training, which is out of reach for an app that calls Gemini.

### Cited Findings
**Spotify DJ (product and pipeline)**
- DJ launched Feb 2023. It combines Spotify personalization, generative AI used by editors ("Writers' Room" of music experts, scriptwriters, data curators), and a synthetic voice (Sonantic acquisition, voice modelled on Xavier "X" Jernigan). Spotify used OpenAI models to scale and personalise scripts; TechCrunch notes the DJ draws on Spotify's own, more limited music knowledge base to keep commentary accurate — [Spotify newsroom](https://newsroom.spotify.com/2023-02-22/spotify-debuts-a-new-ai-dj-right-in-your-pocket/); [TechCrunch](https://techcrunch.com/2023/02/22/spotify-launches-dj-a-new-personalized-music-lineup-that-includes-ai-powered-commentary/). Sources disagree on how much AI writes alone vs editors.
- Later updates: DJ takes voice and text requests (May 2025) — [9to5Mac](https://9to5mac.com/2025/05/14/dj-spotify-ai-now-takes-requests/); more voices and a control to reduce DJ chatter — [Tom's Guide](https://tomsguide.com/ai/spotifys-ai-dj-just-got-9-new-voices-and-you-can-finally-reduce-their-chatter-heres-how-this-new-update-works).
- DJ requests: natural-language prompts are mapped to moods and genres, filtered for discovery, and a playlist that updates as the user interacts; available to Premium in 60+ markets. DJ and AI Playlist share one foundation: real-time intent detection, music retrieval, preference tuning. Target: "sub-second responsiveness" for millions of users — [Spotify Research, NeurIPS 2025](https://research.atspotify.com/2025/11/transforming-ai-research-into-personalized-listening-spotify-at-neurips-2025).
- CNBC (Mar 2026) reports roughly 90 million DJ users per Spotify — [CNBC](https://www.cnbc.com/2026/03/22/spotify-apple-amazon-streaming-music-ai.html).

**AI Playlist / Prompted Playlist**
- AI Playlist agent: LLM interprets query, writes a hidden plan in a DSL, calls tools to search/filter music, assembles playlist. Preference tuning flywheel: generate diverse plans → reward model scores (estimates satisfaction from engagement/retention signals) → build preference pairs with minimum score margins and hard negatives, bucketed by margin → DPO. Results in production A/B: +4% listening time (significant), more saves, 70% fewer erroneous tool calls. Lessons: train on final playlists not intermediate plans; tool-pool sizing and caching gave gains "comparable to model improvements"; simple well-calibrated reward model + standard DPO beat fancier objectives — [Spotify Research, Sep 2025](https://research.atspotify.com/2025/9/personalizing-agentic-ai-to-users-musical-tastes-with-scalable-preference-optimization).
- Prompted Playlist: beta Dec 10, 2025 (Premium, New Zealand first), uses the user's full listening history rather than only recent activity or likes; framed as letting users "steer the algorithm" — [Spotify newsroom](https://newsroom.spotify.com/2025-12-10/spotify-prompted-playlists-algorithm-gustav-soderstrom/). Later reported in US and Canada; music only — [The AI Economy](https://theaieconomy.substack.com/p/prompted-playlist-spotify-ai-music-discovery). Rollout extent varies by source.

**Agentic search / routing (speed and cost)**
- Spotify "Parallel Fusion Router": a small post-trained LLM routes the query to predefined bundles of parallel tool calls (pre-fusion, chosen as faster/cheaper than letting the LLM compose tools at run time). It also fills tool parameters (genre, entity type, recency filter), replacing several classifiers. Router sees only the query (no user features) to raise cache hit rate; personalization happens in downstream tools. Versus the large teacher: prompted small router −5% quality, −53% latency, −93% cost; post-trained small router +3% quality, −60% latency, −99% cost. Production p75 latency ~450 ms. Offline LLM-judge gains: similar artists +115%, new releases +91%; online only +3% success on new-release searches — offline judge gains were much larger than online gains. Lesson: call LLMs only where reasoning or external knowledge is needed — [Spotify Research, Sep 2025](https://research.atspotify.com/2025/9/you-say-search-i-say-recs-a-scalable-agentic-approach-to-query-understanding).

**Large Taste Model / semantic IDs (generative retrieval)**
- Spotify quantizes content embeddings into discrete semantic IDs added as tokens to an open-weight LLM (Qwen; Llama checked). Input: text + history as semantic IDs; output: an item semantic ID + a natural-language explanation. Four-stage training (vocab → domain grounding with frozen backbone → multitask instruction tuning → optional RL). Continued pre-training erased language/world knowledge; frozen-backbone grounding kept it. Beam search produced valid IDs 98% of the time without constrained decoding; constrained decoding can restrict output (e.g. to new releases) at a latency cost; top-p sampling substantially hurt accuracy. LLM judge agreed with humans 75% on podcast recs. ~1 in 4 US Premium subscribers interact with these systems daily — [ZenML summary of Spotify talk](https://www.zenml.io/llmops-database/making-music-and-podcast-recommendations-llm-native) (secondary; original [video](https://www.youtube.com/watch?v=2LRIAfng7eA)); paper post: [Teaching LLMs to Speak Spotify](https://research.atspotify.com/2025/11/teaching-large-language-models-to-speak-spotify-how-semantic-ids-enable).
- YouTube PLUM (Google DeepMind/YouTube, Oct 2025): semantic-ID tokenization + continued pre-training + fine-tuning; generative retrieval in production for long- and short-form video; recall scales as a power law with compute — [arXiv 2510.07784](https://arxiv.org/abs/2510.07784v1). Reported live CTR lift ~+4.96% Shorts, +0.76% long-form (secondary summaries) — [Shaped.ai](https://www.shaped.ai/blog/youtube-semantic-ids-ctr-lift).

**Amazon Music: LLM as playlist quality gate (MuRS 2026)** — [Luo et al., Amazon Science PDF](https://cdn.amazon.science/07/df/900083dc4a63988fec67fa69f9f0/murs-2026-llm-based-playlist-curation-camera-ready.pdf)
- LLM sits after retrieval and ranking, filtering a closed candidate list of ~50 tracks (removes ~15–20%). Tracks referenced by ordinal index to avoid hallucinated IDs.
- Track metadata in prompt: internal tags, title, album, artists, sonic properties, popularity, and a text description generated by a separate multimodal (audio) model. Prompt also has curation guidelines from expert curators and the playlist theme/seeds. XML tags for the verdict gave reliable parsing.
- List-wise (one call per playlist, ~12k input / ~500 output tokens) gave 22× throughput vs track-wise (50 calls, 0.34 vs 7.5 playlists/s on 8×A100).
- Prompt ablation: output only the tracks to remove, with a short reason each, and no playlist-level summary → F1 0.96, accuracy 0.94; all-track output F1 0.91–0.92 with ~2,000 output tokens. "Output structure is the dominant factor"; playlist-level reasoning added tokens but no accuracy. Negatives-only is ~84% fewer output tokens.
- Distilled Claude Opus 4.6 → Qwen3.5-4B with SFT: comparable quality at 227× lower cost. Even un-tuned Qwen3.5-4B beat the production baseline. Online 4-week A/B: +0.06% engagement, +0.03% retention (small but significant). List-wise better for relevance; track-wise (longer per-track reasoning) better for coherence (valence/danceability deviation).
- Stated limits: teacher knowledge cutoff biases toward established artists and canonical genres; text-only LLM cannot hear timbre/production.

### Inferences
- The Kilex design (retrieve from YTM/Spotify, then one small LLM call over a closed numbered list) matches the Amazon and Hou et al. pattern and avoids the main failure (hallucinated items). Refer to candidates by short index, never by free-text title.
- Keep output tiny: return indices (order) plus a few short DJ lines; Amazon's data shows output format drives both quality and cost more than "reasoning about the playlist".
- Spotify's router lesson maps directly: cache by request text without user data, do retrieval with deterministic code, and only call the LLM where it adds value. Offline LLM-judge wins overstate real gains.
- Semantic-ID generative retrieval needs training a model on catalog data; not practical for Kilex.

### Gaps
- No public latency/token numbers for Spotify DJ itself, nor how its commentary is generated today (2023 sources only).
- Could not find a technical write-up of YouTube Music "Ask Music"/AI radio internals.
- Exact Prompted Playlist architecture not published beyond the AI Playlist agent post.

## 2. Academic work: LLMs as recommenders, hallucination, RAG, conversational datasets, playlist continuation, sequencing

### Takeaway
LLMs are decent zero-shot rankers of a supplied candidate list but poor at generating correct items from memory, and they trail trained retrieval systems on playlist-continuation precision. They suffer position and popularity bias in ranking, which candidate shuffling ("bootstrapping") reduces. Sequencing research shows smooth acoustic transitions and a familiar opener reduce skips.

### Cited Findings
- Hou et al. (ECIR 2024), "LLMs are Zero-Shot Rankers": LLMs rank candidates well zero-shot, can rival conventional models when candidates come from multiple generators, but (1) struggle to use the order of history, (2) are biased by item popularity and position in the prompt; bootstrapping (re-running with shuffled candidate order) and special prompts reduce this. Recommended use is the ranking stage because LLMs are too expensive on large candidate sets — [arXiv 2305.08845](https://arxiv.org/html/2305.08845v2); [code](https://github.com/RUCAIBox/LLMRank).
- Hausberger, Jóśár, Schedl (NLP4MusA 2026): 5 small LLMs (Llama 3.2 1B/3B, Llama 3.1 8B, Mistral 7B, Qwen2 7B) ranked 40 shuffled candidates given as "artist - track" and returned top 10. Hallucination (output not in candidate list) averaged 7.0%: Llama-3.2-3B 15.6%, Llama-3.2-1B 10.3%, Mistral-7B 6.0%, Llama-3.1-8B 2.0%, Qwen2-7B 1.0%; 1.2% of lists were entirely hallucinated. Outputs also contained duplicates. Best NDCG@10 0.32 (Llama-3.1-8B) vs 0.20 baseline; giving 3 example tracks (implicit intent) beat naming the intent explicitly (Mistral NDCG 0.37 vs 0.29). Popularity baseline captured user relevance but not intent — [ACL Anthology](https://aclanthology.org/2026.nlp4musa-1.7.pdf).
- Playlist continuation on the Million Playlist Dataset: RecSys Challenge 2018 winners used multi-stage retrieval (matrix factorization) + learning-to-rank — [arXiv 1810.01520](https://arxiv.org/pdf/1810.01520). An unreviewed course deck reports GPT-4o Precision@10 ~0.064 zero-shot, ~0.123 five-shot vs ~0.179 for a fine-tuned method (indicative only) — [slides](https://docs.google.com/presentation/d/19_xvC7koVu5RhRtII5UlJrd_4xlBV8Nm/htmlpresent). EURECOM studies LLM playlist generation from titles both zero-shot and as a ranker of a pre-selection — [EURECOM tool](https://playlist-recommendation.tools.eurecom.fr/).
- Survey "Music Recommendation with LLMs: Challenges, Opportunities, and Evaluation" (Nov 2025): zero-shot LLM recommenders lack grounding, favour popular items, hallucinate plausible items, especially niche or post-cutoff releases; RAG grounds outputs and its index updates without retraining (cost/latency noted as limits); recommends resolving generated names against MusicBrainz/Discogs; few-shot seeds in one language can amplify regional bias; session recs are order-sensitive so test with shuffled/dropped seeds; playlist quality depends on pairwise transitions and overall flow; proposes evaluation axes incl. groundedness, discovery quality, personalization value, controllability, cultural/linguistic coverage. Defines hallucination rate as share of top-K not resolvable to catalog entities — [arXiv 2511.16478](https://arxiv.org/html/2511.16478v2).
- Talk the Walk (Google, 2023): synthesizes >1M conversations via biased random walks over curated playlists + LLM-written user turns; training a conversational retriever on it gave up to 23% relative gain on retrieval metrics — [arXiv 2301.11489](https://arxiv.org/abs/2301.11489v3). TalkPlayData 2 extends with multi-agent LLM pipelines adding audio and lyrics — [arXiv 2509.09685](https://arxiv.org/pdf/2509.09685v2).
- Spotify optimisation-based sequencing (2023): treats ordering as maximising expected discounted reward with position-aware preferences and transition effects (acoustically similar neighbours raise completion; large jumps raise skips). Online RCT (7M users, 80 countries per search snippet): +2.52% completed tracks per session, −2.73% skip rate; bigger gains for Free users (limited skips). Hypothesis that a familiar first track makes users start the playlist — [Spotify Research](https://research.atspotify.com/2023/10/exploiting-sequential-music-preferences-via-optimisation-based-sequencing).
- Spotify RL playlist generation with a user simulator exists as another sequencing line — [Spotify Research 2023](https://research.atspotify.com/2023/07/automatic-music-playlist-generation-via-simulation-based-reinforcement-learning).

### Inferences
- For a Flash-Lite call: give ~20–50 numbered candidates, ask for indices only, validate indices in code (drop unknowns and duplicates, back-fill from the retrieval order). Even good models hallucinate a few percent; small ones up to ~15%.
- Shuffle candidate order before the prompt (or interleave sources) so position bias does not just reproduce "radio order" or "YouTube first".
- Order with cheap code where possible: start with a familiar track, keep neighbours close in energy/tempo/genre, avoid big jumps. Let the LLM choose the set and the rough arc; enforce transitions in code.
- Seeds as example tracks work better than abstract mood labels (NLP4MusA result).

### Gaps
- No found paper measuring Gemini Flash/Flash-Lite specifically on music ranking or hallucination.
- LP-MusicDialog and CPCD dataset details were not retrieved in this pass.
- No full-scale peer-reviewed MPD benchmark of LLM reranking found (2024–2025).

## 3. Exploration vs familiarity, repetition, skips as feedback, session-based recommendation

### Takeaway
Too many discoveries in one session get skipped; satisfaction depends on both perceived diversity and the number of known tracks. No source gives a single best ratio — it varies by user and session — so the ratio should adapt to skip behaviour.

### Cited Findings
- Spotify Mostra (100M sampled sessions, millions of radio sessions): discovery = track by an artist the user never heard. "If a given session contains too many discoveries, users tend to skip most of them"; discovery is negatively correlated with short-term satisfaction. Mostra re-ranks only tracks within epsilon of the top score to serve other objectives (discovery, emerging artists) at small satisfaction cost. No recommended per-session count given — [Spotify Research 2022](https://research.atspotify.com/2022/04/mostra-balancing-multiple-objectives-for-music-recommendation).
- Discover Weekly user study (144 participants): satisfaction significantly influenced by perceived diversity and by number of known tracks — [ResearchGate](https://www.researchgate.net/publication/408152142_Balancing_exploitation_and_exploration_how_preference_characteristics_influence_users'_evaluation_of_Spotify's_Discover_Weekly).
- Deezer (UMAP 2025): discovery patterns differ by self-reported interest in unfamiliar music; tracks how share of known tracks per music cluster changes as users familiarize — [arXiv 2505.03568](https://arxiv.org/abs/2505.03568). Related Deezer study (~50k users): familiarity is a useful signal for predicting discovery success — [ACM DOI](https://doi.org/10.1145/3773078.3841296). Disrupted routines anticipate exploration (users explore more when routines change) — [arXiv 2301.03716](https://arxiv.org/pdf/2301.03716).
- Skip rate (share of skipped tracks in a session) is Spotify's satisfaction measure in contextual/sequential user-embedding work; sessions that deviate from usual taste are a target — [Spotify Research 2021](https://research.atspotify.com/2021/04/contextual-and-sequential-user-embeddings-for-music-recommendation). Public Spotify Music Streaming Sessions Dataset (~150M sessions) underpins skip-prediction work — [arXiv 2301.03881](https://arxiv.org/pdf/2301.03881).
- Spotify AI Playlist DPO tuning uses engagement signals (skips, replays, saves cited as interaction examples) as the closed loop — [Spotify Research NeurIPS 2025](https://research.atspotify.com/2025/11/transforming-ai-research-into-personalized-listening-spotify-at-neurips-2025).
- Longitudinal study on recommendation diversity effects on listeners exists — [ACM TORS](https://dl.acm.org/doi/10.1145/3608487) (details not retrieved).

### Inferences
- Start mostly familiar (familiar opener per sequencing paper), then mix in new tracks spaced apart rather than clustered. A starting point such as roughly 1 new per 2–3 familiar, raised when new tracks are completed and lowered when they are skipped, fits the evidence, but the exact number is a design choice, not a published figure.
- Treat a skip in the first ~30 s of a new track as negative for that artist/style in this session; repeated skips of discoveries should shrink the discovery share for the rest of the session. Keep a recently-played list to avoid repeats across DJ refills.
- Session context (time of day, recent skips) matters more for a DJ than long-term taste alone.

### Gaps
- No peer-reviewed source states an optimal familiar/new ratio or a skip-time threshold. Informal blog figures were found but not used.

## 4. Describing songs compactly to an LLM; predicting mood/energy without audio features; Spotify API status

### Takeaway
Spotify's audio features, recommendations and related-artists endpoints are closed to new apps since Nov 27, 2024, and the Feb 2026 changes removed more (new releases, artist top tracks, track popularity field) and capped search at 10 results. Without audio, mood/valence can be partly inferred from text (tags, lyrics, genre), but energy/arousal is weakly predicted from text. Compact lines with artist, title, year, genre/tags and a source flag are the industry pattern.

### Cited Findings
- Nov 27, 2024: new Web API use cases lose Recommendations, Audio Features, Audio Analysis, Related Artists, featured/category playlists, algorithmic playlists; apps with existing extended access unaffected — [Spotify developer blog](https://developer.spotify.com/blog/2024-11-27-changes-to-the-web-api); [TechCrunch](https://techcrunch.com/2024/11/27/spotify-cuts-developer-access-to-several-of-its-recommendation-features). Developers report 403 on audio-features into 2026 — [Spotify community](https://community.spotify.com/t5/Spotify-for-Developers/Web-API-Get-Track-s-Audio-Features-403-error/td-p/6654507).
- Feb 2026 changelog: removed Get New Releases, Get Artist's Top Tracks, browse categories, several batch "Get Several …" lookups, Get User's Playlists, Create Playlist; library ops moved to `/me/library`; Search `limit` max 50→10, default 20→5; Track loses `popularity`, `available_markets`, `linked_from` (`external_ids` later reverted in March 2026); Artist loses `followers`, `popularity` — [Spotify Web API changelog Feb 2026](https://developer.spotify.com/documentation/web-api/references/changes/february-2026). Secondary report frames it as cutting thousands of third-party apps — [Headphonesty](https://www.headphonesty.com/2026/02/spotify-crackdown-thousands-third-party-music-apps/).
- Amazon Music feeds the LLM tags, title, album, artist, sonic properties, popularity and an audio-model-generated text description; text-only LLMs can't perceive timbre/production — [Amazon MuRS 2026](https://cdn.amazon.science/07/df/900083dc4a63988fec67fa69f9f0/murs-2026-llm-based-playlist-curation-camera-ready.pdf).
- NLP4MusA 2026 used just "artist - track" per candidate and still got above-baseline ranking from 7–8B models — [ACL Anthology](https://aclanthology.org/2026.nlp4musa-1.7.pdf).
- Lyrics predict valence reasonably but arousal from lyrics is near zero; mood categories predicted at 62.5% accuracy from lyrics in one study; combining lyrics and audio beats audio alone — [ICNLSP 2022](https://aclanthology.org/2022.icnlsp-1.28.pdf); [arXiv 2302.13321](https://arxiv.org/pdf/2302.13321v1).
- Last.fm rarely tags individual songs; projects fall back to artist tags, so tag mood is often artist-level — [lyricmood GitHub](https://github.com/yigitates17/lyricmood).
- LLM-written taste profiles: users found nonexistent tracks and misattributed artists/genres; identification varied by mainstreamness and country — [arXiv 2507.16708 (RecSys '25)](https://arxiv.org/html/2507.16708).

### Inferences
- Per candidate, one line: `index | artist – title | year | genre/tags (2–3) | familiar/new | source`. Skip lyrics (token-expensive, weak for energy). This is likely ~15–25 tokens per track, so 40 candidates is ~1k tokens.
- For energy without audio features, rely on the LLM's world knowledge of well-known songs plus genre/tag priors and the YouTube Music / Spotify radio adjacency (tracks a radio places together are already sonically close). Do not trust LLM energy guesses for obscure or new tracks.
- Kilex uses an internal-API extension rather than the public Web API, so these Web API removals may not apply directly, but popularity and audio features should not be assumed available.

### Gaps
- No source measured how well an LLM guesses energy/BPM from artist+title alone.
- Whether Spotify's internal (non-Web API) endpoints still expose audio features was not checked.

## 5. Known LLM weaknesses: popularity bias, Western/English bias, knowledge cutoff, niche genres

### Takeaway
Well documented qualitatively: LLMs favour popular and older catalog, hallucinate more on niche and recent items, and inherit Western/English bias. Grounding on retrieved candidates and code-side quotas are the standard mitigations.

### Cited Findings
- Position and popularity bias in LLM ranking — [Hou et al., arXiv 2305.08845](https://arxiv.org/html/2305.08845v2).
- New tracks absent from training data push models toward older/popular tracks; hallucination risk rises for niche and newly released items; MIR descriptors and datasets are Western-biased; one-language few-shot seeds amplify regional bias — [survey arXiv 2511.16478](https://arxiv.org/html/2511.16478v2).
- Teacher LLM knowledge cutoff biases toward established artists and canonical genre boundaries — [Amazon MuRS 2026](https://cdn.amazon.science/07/df/900083dc4a63988fec67fa69f9f0/murs-2026-llm-based-playlist-curation-camera-ready.pdf).
- LLM-generated taste profiles: identification with profiles varied by mainstreamness, taste diversity, genre and country — [arXiv 2507.16708](https://arxiv.org/html/2507.16708).
- ChatGPT-based recommenders show provider fairness issues, temporal instability and recency bias (cited in) — [arXiv 2602.02582](https://arxiv.org/pdf/2602.02582).
- Spotify constrained decoding can force outputs to new releases (fix for recency at model level) — [ZenML summary](https://www.zenml.io/llmops-database/making-music-and-podcast-recommendations-llm-native).

### Inferences
- Force quotas in code (e.g. at least N new releases, at least N non-English/local tracks if the user listens to them) rather than trusting the LLM to choose them.
- Mark new releases explicitly in the candidate line (year 2026, "new") so the model does not drop unknown items; tell it unknown names are real and from the catalog.
- DJ lines should only use facts given in the prompt (artist, year, genre, why chosen) to avoid invented trivia, echoing Spotify's use of its own knowledge base.

### Gaps
- No quantitative measure found of Western/English bias for Gemini models on music, or for Swahili/East African music specifically.
