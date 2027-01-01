package com.meth.music.ui

import com.meth.music.playback.mainArtistName
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.meth.music.data.model.provider
import com.meth.music.R
import com.meth.music.auth.AuthStore
import com.meth.music.auth.SignedIn
import com.meth.music.auth.GoogleAccountSession
import com.meth.music.auth.YouTubeProfile
import com.meth.music.auth.profileId
import com.meth.music.auth.sessionId
import com.meth.music.auth.adjacentProfile
import com.meth.music.data.AppUpdateChecker
import com.meth.music.data.LocalMediaRepository
import com.meth.music.data.LikeState
import com.meth.music.data.YtMusicRepository
import com.meth.music.data.TopPicks
import com.meth.music.data.AppleArtistPhotos
import com.meth.music.data.model.ArtistRef
import com.meth.music.data.model.inOrder
import com.meth.music.data.model.TopPick
import com.meth.music.data.GigsRepository
import com.meth.music.data.gigShelf
import com.meth.music.data.stats.Forgotten
import com.meth.music.data.stats.ListeningStats
import com.meth.music.data.stats.ReplayPeriod
import android.util.Log
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import com.meth.music.data.model.SPOTIFY_MISSING_PREFIX
import com.meth.music.data.model.SPOTIFY_PENDING_PREFIX
import com.meth.music.data.model.isMatchPending
import com.meth.music.data.hub.HomeExtras
import com.meth.music.data.genius.GeniusMeaning
import com.meth.music.data.SongInfoRepository
import com.meth.music.ui.player.SongStory
import com.meth.music.data.hub.HomeLayout
import com.meth.music.data.hub.HomeMix
import com.meth.music.data.hub.layoutKey
import com.meth.music.extension.CardKind
import com.meth.music.extension.ExtCard
import com.meth.music.extension.ExtRef
import com.meth.music.extension.ExtSong
import com.meth.music.extension.ExtPage
import com.meth.music.extension.InstalledExtension
import com.meth.music.extension.ExtensionCalls
import com.meth.music.extension.ExtensionContent
import com.meth.music.extension.ExtensionFeature
import com.meth.music.extension.ExtensionHost
import com.meth.music.extension.KilexSpotify
import com.meth.music.data.model.Provider
import com.meth.music.data.model.durationMillis
import com.meth.music.data.spotify.SPOTIFY_PAGE_PREFIX
import com.meth.music.data.spotify.SpotifyImporter
import com.meth.music.data.spotify.SpotifyLibrary
import com.meth.music.data.spotify.SpotifyMatchCache
import com.meth.music.data.spotify.SpotifyTrack
import com.meth.music.data.lyrics.EmbeddedLyrics
import com.meth.music.data.lyrics.StreamedLyrics
import com.meth.music.data.lyrics.LyricLine
import com.meth.music.data.lyrics.LyricsRepository
import com.meth.music.data.lyrics.LyricsSource
import com.meth.music.data.local.ListenHistory
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.navigation.AppNavigator
import com.meth.music.data.innertube.Innertube
import com.meth.music.data.innertube.PlaybackTracker
import com.meth.music.data.innertube.StreamResolver
import com.meth.music.auth.CapturedSession
import com.meth.music.auth.WebSessionMode
import com.meth.music.data.model.Account
import com.meth.music.data.model.AccountChannel
import com.meth.music.data.model.BrowseType
import com.meth.music.data.model.DetailPage
import com.meth.music.data.model.HomeFeed
import com.meth.music.data.model.HomeMood
import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.withoutRepeatsOf
import com.meth.music.data.model.LibraryPage
import com.meth.music.data.model.LibraryState
import com.meth.music.data.model.LikeStatus
import com.meth.music.data.model.MoodGenre
import com.meth.music.data.model.MoodGenreSection
import com.meth.music.data.model.PlaylistPrivacy
import com.meth.music.data.model.SearchFilter
import com.meth.music.data.model.SearchResult
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.hub.Hub
import com.meth.music.data.hub.LibraryMerge
import com.meth.music.data.hub.MoodMerge
import com.meth.music.data.model.BrowseItem
import com.meth.music.extension.SearchKind
import com.meth.music.data.model.KeyedMix
import com.meth.music.data.model.Song
import com.meth.music.data.model.SongMenu
import com.meth.music.data.model.SubscriptionState
import com.meth.music.data.model.ShelfLayout
import com.meth.music.data.model.ServiceArtistInfo
import com.meth.music.data.model.ServiceProfileInfo
import com.meth.music.ui.screens.SERVICE_LIKED_PREFIX
import com.meth.music.data.model.UiState
import com.meth.music.data.model.UserPlaylist
import com.meth.music.data.model.EntityType
import com.meth.music.data.model.SearchHistoryEntity
import com.meth.music.data.settings.SearchHistory
import com.meth.music.download.Downloads
import com.meth.music.auth.BrowserSession
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import com.meth.music.data.sources.AddonSource
import com.meth.music.data.sources.SourceRegistry
import com.meth.music.data.sources.SourceResolver
import com.meth.music.data.sources.TrackMatcher
import com.meth.music.playback.AudioCache
import com.meth.music.playback.BoundedContextRequests
import com.meth.music.playback.DirectSourceGate
import com.meth.music.playback.contextEntryKey
import com.meth.music.playback.StreamChoice
import com.meth.music.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.meth.music.data.LocalGroup
import com.meth.music.data.LocalGroups
import com.meth.music.data.OfflinePlaylists
import com.meth.music.data.matchesSearch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/** What the Search tab searches: YouTube Music, or the Local Music folder on this device. */
/**
 * Where Search looks. Kilex shows YouTube Music, the search extension (Spotify) when one is
 * connected, and the Library; ADDONS stays for old saved state but has no tab.
 */
enum class SearchSource { YOUTUBE, LIBRARY, ADDONS, EXTENSION }

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val authStore = AuthStore(app)

    // Process-wide, so the playback service offers Like on the same tracks.
    private val _signedIn = SignedIn.state(app)
    val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    /** YouTube Music's Home feed, as METH loads it. Top Picks reads this one. */
    private val _home = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)

    /**
     * Kilex: the installed extensions' Home rows; an empty success when Home shows none. They
     * load beside YouTube Music's and never hold it up (see [loadExtensionHome]).
     */
    private val _extensionHome = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Success(emptyList()))
    private var extensionHomeJob: Job? = null

    private val _library = MutableStateFlow<UiState<LibraryPage>>(UiState.Loading)
    val library: StateFlow<UiState<LibraryPage>> = _library.asStateFlow()

    /** Kilex: Quick picks, built from a radio of the newest play (see [loadQuickPicks]). */
    private val _quickPicks = MutableStateFlow<HomeShelf?>(null)
    private var quickPicksJob: Job? = null

    /**
     * Songs played a lot and then left alone (see [Forgotten]).
     *
     * Asked once per session, not per Home refresh: it is read straight off the
     * listening files, the answer moves by months rather than minutes, and a
     * song replayed today would only leave the shelf on the next start.
     */
    private val _forgotten = MutableStateFlow<HomeShelf?>(null)

    /** METH: "Near you" — shows in the listener's city by artists they already play. */
    private val _nearYou = MutableStateFlow<HomeShelf?>(null)

    /** Kilex: Speed dial, from the Library of every service — pinned playlists first. */
    private val speedDial: Flow<HomeShelf?> = combine(_library, AppSettings.pinnedPlaylists) { library, pinned ->
        HomeExtras.speedDial((library as? UiState.Success)?.data?.shelves.orEmpty(), pinned)
    }.distinctUntilChanged()

    // ---- Kilex: moods ----

    /** The mood chips YouTube Music offers over Home; empty when it offers none. */
    private val _homeMoods = MutableStateFlow<List<HomeMood>>(emptyList())

    /** Kilex: the moods and genres the Home extensions offer (Spotify's Browse). */
    // METH: starts from the moods last read, so Home's chips have Spotify's marks from the first
    // frame; kept through a moment's disconnect (the merge leaves them out while Spotify is off Home).
    private val _extensionMoods = MutableStateFlow(
        AppSettings.savedExtensionMoods().map { (ext, name, id, title) -> MoodMerge.ExtensionMood(ext, name, id, title) },
    )

    /**
     * Kilex: the chips over Home — every service on Home's moods as one row, a mood they share
     * being one chip that opens both (see [MoodMerge]).
     */
    val homeMoods: StateFlow<List<HomeMood>> = combine(_homeMoods, _extensionMoods, AppSettings.sourceSettings, ExtensionHost.extensions, AppSettings.homeMoodOrder) { youtube, extension, _, _, order ->
        MoodMerge.merge(youtube, extension, Hub.get().homeProviders()).inOrder(order)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** METH: Home's mood chips in the order the listener dragged them into (see [HomeMood.key]). */
    fun saveMoodOrder(keys: List<String>) = AppSettings.setHomeMoodOrder(keys)

    /** The mood chosen, or null for everything. */
    private val _selectedMood = MutableStateFlow<HomeMood?>(null)
    val selectedMood: StateFlow<HomeMood?> = _selectedMood.asStateFlow()

    /** The chosen mood's Home; null while none is chosen. The main Home stays loaded beside it. */
    private val _moodHome = MutableStateFlow<UiState<List<HomeShelf>>?>(null)
    private var moodJob: Job? = null
    private var moodContinuation: String? = null
    private val moodSeenTitles = mutableSetOf<String>()
    private val _mainBackdrop = MutableStateFlow<String?>(null)
    private val _moodBackdrop = MutableStateFlow<String?>(null)

    /** The service's picture behind Home: the mood's own while one is chosen. */
    val homeBackdrop: StateFlow<String?> = combine(_selectedMood, _moodBackdrop, _mainBackdrop) { mood, moodPicture, main ->
        if (mood != null) moodPicture ?: main else main
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /**
     * Kilex: every row Home can show — the services picked for Home (Settings → Home), mixed,
     * with Speed dial and Quick picks — in the listener's order, hidden rows included.
     * Customise Home lists these.
     */
    private val extraShelves = combine(_quickPicks, _forgotten, _nearYou) { picks, old, gigs -> Triple(picks, old, gigs) }

    val homeRows: StateFlow<UiState<List<HomeShelf>>> = combine(
        combine(_home, _extensionHome, AppSettings.sourceSettings, ExtensionHost.extensions) { youtube, extensions, _, _ ->
            youtube to extensions
        },
        extraShelves,
        speedDial,
        AppSettings.homeLayout,
    ) { (youtube, extensions), (quickPicks, forgotten, nearYou), dial, layout ->
        val providers = Hub.get().homeProviders()
        mixHome(youtube, extensions, providers).let { state ->
            if (state !is UiState.Success) return@let state
            val withExtras = HomeExtras.place(
                state.data,
                speedDial = dial,
                quickPicks = quickPicks.takeIf { Provider.YOUTUBE_MUSIC in providers },
                recentsTitle = YtMusicRepository.RECENT_TITLE,
                forgotten = forgotten,
                nearYou = nearYou.takeIf { Provider.YOUTUBE_MUSIC in providers },
            )
            UiState.Success(layout.arrange(withExtras))
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    /**
     * What Home draws: [homeRows] without the hidden ones — or the chosen mood's Home, which keeps
     * Speed dial and gets Quick picks of its own (see [HomeExtras.forMood]).
     */
    val home: StateFlow<UiState<List<HomeShelf>>> = combine(homeRows, AppSettings.homeLayout, _moodHome, speedDial) { rows, layout, mood, dial ->
        when {
            mood is UiState.Success -> UiState.Success(
                HomeExtras.forMood(mood.data, dial, _selectedMood.value?.title.orEmpty()).filterNot { it.layoutKey in layout.hidden },
            )
            mood != null -> mood
            rows is UiState.Success && layout.hidden.isNotEmpty() -> UiState.Success(rows.data.filterNot { it.layoutKey in layout.hidden })
            else -> rows
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    /**
     * Kilex: choose a mood, or [mood] null (or the one already chosen) for all of Home again —
     * which is instant, as the main Home was never let go. A mood's Home is kept a few
     * minutes, so going back to one is instant too.
     */
    fun selectMood(mood: HomeMood?) {
        moodJob?.cancel()
        dropHomePage()
        moodContinuation = null
        moodSeenTitles.clear()
        if (mood == null || mood == _selectedMood.value) {
            _selectedMood.value = null
            _moodHome.value = null
            _moodBackdrop.value = null
            return
        }
        _selectedMood.value = mood
        _moodHome.value = UiState.Loading
        moodJob = viewModelScope.launch { fetchMoodHome(mood) }
    }

    /** Kilex: the chosen mood's rows from each service, as they come, mixed row by row. */
    private val moodParts = mutableMapOf<Provider, List<HomeShelf>>()

    /**
     * Kilex: a mood's Home from every service that has it, asked side by side. Whichever answers
     * first shows straight away; the other's rows are mixed in, a row from each in turn, when
     * they come. Only when every service fails does the page say so.
     */
    private suspend fun fetchMoodHome(mood: HomeMood) = coroutineScope {
        moodParts.clear()
        var failure: Throwable? = null
        var pending = 0
        fun publish() {
            if (_selectedMood.value != mood) return
            val mixed = HomeMix.mix(moodParts.toMap(), Hub.get().homeProviders())
            moodSeenTitles.clear()
            mixed.forEach { moodSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
            when {
                mixed.isNotEmpty() -> _moodHome.value = UiState.Success(mixed)
                pending == 0 -> _moodHome.value = UiState.Error(failure?.friendly() ?: text(R.string.kilex_extension_home_failed))
            }
        }
        if (mood.params.isNotBlank()) {
            pending++
            launch {
                YtMusicRepository.moodHome(mood.params)
                    .onSuccess { feed ->
                        moodContinuation = feed.continuation
                        val seen = mutableSetOf<String>()
                        moodParts[Provider.YOUTUBE_MUSIC] = feed.shelves.filter { seen.add(it.title.lowercase(Locale.ROOT)) }
                        _moodBackdrop.value = feed.backdropUrl
                    }
                    .onFailure { failure = it }
                pending--
                publish()
            }
        }
        val extension = mood.extensionId?.let { ExtensionHost.find(it) }
        val extensionMoodId = mood.extensionMoodId
        if (extension != null && extensionMoodId != null) {
            pending++
            launch {
                val rows = ExtensionCalls.mood(extension, extensionMoodId)
                if (rows != null) {
                    moodParts[Provider.EXTENSION] = rows.map { ExtensionContent.row(extension.id, extension.name, it) }
                    // A mood only the extension has: its first card's picture stands behind Home.
                    if (mood.params.isBlank()) _moodBackdrop.value = rows.firstOrNull()?.cards?.firstOrNull()?.imageUrl
                }
                pending--
                publish()
            }
        }
        if (pending == 0) _moodHome.value = UiState.Error(text(R.string.kilex_extension_home_failed))
    }

    private var extensionMoodsJob: Job? = null

    /** METH: when Spotify last answered with its moods in this run (0: not yet). */
    private var moodsFetchedAt = 0L

    private fun moodsStale() = moodsFetchedAt == 0L || System.currentTimeMillis() - moodsFetchedAt > MOODS_FRESH_MS

    /**
     * Kilex: the Home extensions' moods (Spotify's Browse is one request). Asked again a few
     * times when the answer is empty, as it is when the extension is still starting.
     */
    private fun loadExtensionMoods() {
        extensionMoodsJob?.cancel()
        extensionMoodsJob = viewModelScope.launch {
            // METH: asked until Spotify answers (it can be slow to wake), backing off to every
            // 30 s; a few tries were not enough and Home lost its Spotify chips until a reload.
            repeat(MOOD_TRIES) { attempt ->
                val answer = ExtensionCalls.moods()
                // The same answer is Spotify's Explore: kept ready for when it is opened.
                exploreSectionsOf(answer).takeIf { it.isNotEmpty() }?.let(::publishExtensionExplore)
                val moods = answer.flatMap { (extension, moods) ->
                    moods.map { MoodMerge.ExtensionMood(extension.id, extension.name, it.id, it.title) }
                }
                if (moods.isNotEmpty()) {
                    _extensionMoods.value = moods
                    moodsFetchedAt = System.currentTimeMillis()
                    AppSettings.saveExtensionMoods(moods.map { listOf(it.extensionId, it.extensionName, it.id, it.title) })
                    return@launch
                }
                // Gone for now: the watcher below asks again the moment it is back.
                if (ExtensionHost.serving(ExtensionFeature.MOODS).isEmpty()) return@launch
                delay(minOf(EXTENSION_RETRY_MS * (attempt + 1), MOOD_RETRY_MAX_MS))
            }
        }
    }

    /** The moods and picture of a freshly loaded main Home. */
    private fun publishHomeMoods(feed: HomeFeed) {
        _homeMoods.value = feed.moods
        _mainBackdrop.value = feed.backdropUrl
        // A mood that's no longer offered (another account, another day) lets go.
        _selectedMood.value?.let { chosen -> if (feed.moods.none { it.params == chosen.params }) selectMood(null) }
    }

    /**
     * Kilex: Quick picks from a radio of [seed], without the songs in [played]. Only asked when
     * YouTube's own Home has none; the radio is one request, made after Home is on screen.
     */
    private fun loadQuickPicks(shelves: List<HomeShelf>, identity: String?) {
        if (shelves.any { it.title.contains("quick pick", ignoreCase = true) }) return
        val seed = HomeExtras.quickPicksSeed(shelves, YtMusicRepository.RECENT_TITLE)?.videoId ?: return
        if (quickPicksJob?.isActive == true) return
        val played = shelves.firstOrNull { it.title == YtMusicRepository.RECENT_TITLE }
            ?.items?.mapNotNullTo(mutableSetOf()) { it.videoId }.orEmpty() + seed
        quickPicksJob = viewModelScope.launch {
            YtMusicRepository.radio(seed).onSuccess { songs ->
                if (identity == listenerKey()) HomeExtras.quickPicks(songs, played)?.let { _quickPicks.value = it }
            }
        }
    }

    /** The forgotten shelf, or null when the listening history is too new or too thin. */
    private suspend fun loadForgotten(): HomeShelf? = runCatching {
        HomeExtras.forgotten(Forgotten.pick(ListeningStats.trackEntries()))
    }.onFailure { com.meth.music.data.TrackLog.w("METH", "forgotten shelf failed: ${it.message}") }.getOrNull()

    /**
     * METH: the "Near you" shelf. The city is the listener's to pick (Settings →
     * Gig city); blank hides the shelf and costs no request.
     */
    private suspend fun loadNearYou(city: String): HomeShelf? {
        if (city.isBlank()) return null
        return runCatching {
            val artists = GigsRepository.artistsFrom(ListeningStats.trackEntries())
            gigShelf(city, GigsRepository.near(city, artists))
        }.onFailure { com.meth.music.data.TrackLog.w("METH", "near you failed: ${it.message}") }.getOrNull()
    }

    /** Kilex: the services on Home right now, first one first. */
    fun homeProviders(): List<Provider> = Hub.get().homeProviders()

    /**
     * Token for the next page of Home shelves; null once there's nothing
     * more. Declared here rather than by [loadMoreHome] because [init] calls
     * [loadHome] synchronously up to its first suspension point — a property
     * declared after [init] would still be null when that runs.
     */
    private var homeContinuation: String? = null

    /** Titles already on screen, so a later page can't repeat a shelf. */
    private val homeSeenTitles = mutableSetOf<String>()

    private val _homeLoadingMore = MutableStateFlow(false)

    /** The next page of Home, or of the chosen mood, being fetched. One at a time. */
    private var homePageJob: Job? = null

    /**
     * Drops a page still loading for a feed that is being replaced (a reload, a
     * refresh, another mood), so it can neither append to the new feed nor leave
     * the "more coming" state on after its feed is gone.
     */
    private fun dropHomePage() {
        homePageJob?.cancel()
        homePageJob = null
        _homeLoadingMore.value = false
    }

    /** Fetches one page with [load]; the loading state always settles, whoever wins. */
    private fun loadHomePage(load: suspend () -> Unit) {
        if (homePageJob?.isActive == true) return
        _homeLoadingMore.value = true
        val job = viewModelScope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            val self = coroutineContext[Job]
            try {
                load()
            } finally {
                if (homePageJob === self) {
                    homePageJob = null
                    _homeLoadingMore.value = false
                }
            }
        }
        homePageJob = job
        job.start()
    }

    /**
     * Requests still filling out the first Play page. The core feed and each
     * supplement browse run in parallel and publish as they land, so the list
     * goes Success while several shelves are still on the wire — counted here
     * so the feed can say more is coming instead of just ending mid-load.
     */
    private val _homePendingShelves = MutableStateFlow(0)

    /** True whenever shelves are still due at the end of the feed, from either source. */
    val homeLoadingMore: StateFlow<Boolean> =
        combine(_homeLoadingMore, _homePendingShelves) { paging, pending -> paging || pending > 0 }
            .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val _homeRecentlyPlayedLoading = MutableStateFlow(false)
    val homeRecentlyPlayedLoading: StateFlow<Boolean> = _homeRecentlyPlayedLoading.asStateFlow()
    private val homeLoadGeneration = AtomicLong(0L)
    /** Kilex: the shelves shown from [HomeDisk] until the fresh Home comes. */
    @Volatile private var homeFromDisk: List<com.meth.music.data.model.HomeShelf> = emptyList()
    /** Kilex: whose Home is on screen, so loading it again for them keeps it there meanwhile. */
    private var homeShownIdentity: String? = "none"

    /**
     * Home's "Top Picks for You" row: null until built, empty if there was
     * nothing to build it from. Declared ahead of [init] for the same reason
     * as [homeContinuation] — [loadHome] reaches it synchronously.
     */
    private val _topPicks = MutableStateFlow<List<TopPick>?>(null)
    val topPicks: StateFlow<List<TopPick>?> = _topPicks.asStateFlow()
    private val _topPicksLoading = MutableStateFlow(false)
    val topPicksLoading: StateFlow<Boolean> = _topPicksLoading.asStateFlow()
    private var topPicksJob: Job? = null

    private val _explore = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)

    /** Kilex: the connected extension with moods to browse (Spotify), by name; null hides the switch. */
    val browseExtensionName: StateFlow<String?> = ExtensionHost.extensions
        .map { list -> list.firstOrNull { it.connected && it.has(ExtensionFeature.MOODS) }?.name }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Kilex: Explore and Radio showing the extension's side (Spotify) rather than YouTube Music's. */
    private val _exploreOnExtension = MutableStateFlow(AppSettings.sourceSettings.value.browseOnExtension)
    val exploreOnExtension: StateFlow<Boolean> = _exploreOnExtension.asStateFlow()
    private val _radioOnExtension = MutableStateFlow(AppSettings.radioStart.value == "extension")
    val radioOnExtension: StateFlow<Boolean> = _radioOnExtension.asStateFlow()

    /** METH: Radio showing both services' mixes together (the default when Spotify is added). */
    private val _radioBoth = MutableStateFlow(AppSettings.radioStart.value == "both")
    val radioBoth: StateFlow<Boolean> = _radioBoth.asStateFlow()

    /** Kilex: the extension's Browse categories, as Explore's tiles. */
    private val _extensionExplore = MutableStateFlow<UiState<List<MoodGenreSection>>>(UiState.Loading)

    /** Kilex: the extension's mixes and stations, as Radio's cards. */
    private val _extensionMixes = MutableStateFlow<UiState<List<KeyedMix>>>(UiState.Loading)

    /** Explore's categories: YouTube Music's, or the extension's when its side is chosen. */
    /** METH: Explore showing both services' categories, as Radio can. */
    private val _exploreBoth = MutableStateFlow(false)
    val exploreBoth: StateFlow<Boolean> = _exploreBoth.asStateFlow()

    val explore: StateFlow<UiState<List<MoodGenreSection>>> =
        combine(_explore, _extensionExplore, combine(_exploreOnExtension, _exploreBoth, ::Pair), browseExtensionName) { youtube, extension, (on, both), name ->
            when {
                name == null -> youtube
                both -> {
                    val a = (youtube as? UiState.Success)?.data.orEmpty()
                    val b = (extension as? UiState.Success)?.data.orEmpty()
                    if (a.isEmpty() && b.isEmpty()) youtube else UiState.Success(a + b)
                }
                on -> extension
                else -> youtube
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)

    fun setExploreOnExtension(on: Boolean) {
        _exploreBoth.value = false
        _exploreOnExtension.value = on
        if (on && _extensionExplore.value !is UiState.Success) loadExtensionExplore()
    }

    fun setExploreBoth() {
        _exploreBoth.value = true
        if (_extensionExplore.value !is UiState.Success) loadExtensionExplore()
    }

    fun setRadioOnExtension(on: Boolean) {
        _radioBoth.value = false
        _radioOnExtension.value = on
        if (on && _extensionMixes.value !is UiState.Success) loadExtensionMixes()
    }

    fun setRadioBoth() {
        _radioBoth.value = true
        if (_extensionMixes.value !is UiState.Success) loadExtensionMixes()
    }

    /**
     * METH: Spotify's Explore draws at once from the copy kept on the phone (or from the moods Home
     * already fetched), and Spotify's fresh answer replaces it when it lands.
     */
    private fun loadExtensionExplore() {
        if (_extensionExplore.value !is UiState.Success) {
            _extensionExplore.value = ExtensionExploreStore.read(getApplication())
                ?.let { UiState.Success(it) } ?: UiState.Loading
        }
        viewModelScope.launch {
            val sections = exploreSectionsOf(ExtensionCalls.moods())
            if (sections.isNotEmpty()) publishExtensionExplore(sections)
            else if (_extensionExplore.value !is UiState.Success) _extensionExplore.value = UiState.Error(text(R.string.nothing_to_explore))
        }
    }

    private fun exploreSectionsOf(answer: Map<com.meth.music.extension.InstalledExtension, List<com.meth.music.extension.ExtMood>>) =
        answer.map { (extension, moods) ->
            MoodGenreSection(
                title = extension.name,
                items = moods.map { mood ->
                    MoodGenre(
                        title = mood.title,
                        browseId = EXTENSION_GENRE_PREFIX + extension.id + EXTENSION_GENRE_SPLIT + mood.id,
                        params = null,
                        thumbnailUrl = mood.imageUrl,
                        stripeColor = mood.color?.removePrefix("#")?.toLongOrNull(16)?.let { 0xFF000000L or it },
                    )
                },
            )
        }.filter { it.items.isNotEmpty() }

    private fun publishExtensionExplore(sections: List<MoodGenreSection>) {
        _extensionExplore.value = UiState.Success(sections)
        val context = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { ExtensionExploreStore.write(context, sections) }
    }

    /**
     * Kilex: the extension's mixes and stations — the Daily Mixes, Discover Weekly, Release Radar,
     * artist, mood and decade mixes and radios that its Home and Library carry.
     */
    private fun loadExtensionMixes() {
        _extensionMixes.value = UiState.Loading
        viewModelScope.launch {
            val context = getApplication<Application>()
            val serving = ExtensionHost.serving(ExtensionFeature.HOME)
            fun mixesOf(rows: Map<String, List<com.meth.music.extension.ExtRow>>): List<KeyedMix> {
                val cards = serving.flatMap { extension ->
                    rows[extension.id].orEmpty().flatMap { row ->
                        row.cards.map { ExtensionContent.card(extension.id, extension.name, it) }
                    }
                } + (_library.value as? UiState.Success)?.data?.shelves.orEmpty().flatMap { it.items }
                    .filter { it.provider == Provider.EXTENSION }
                return cards
                    .filter { MIX_WORDS.containsMatchIn(it.title) }
                    .distinctBy { it.browseId ?: it.title }
                    .map { KeyedMix(it, it.title) }
            }
            // Kilex: the mixes saved on the phone first, at once; Spotify's fresh ones replace them.
            val saved = serving.associate { it.id to ExtensionCalls.cachedHome(context, it.id) }
            mixesOf(saved).takeIf { it.isNotEmpty() }?.let { _extensionMixes.value = UiState.Success(it) }
            val fresh = ExtensionCalls.home().mapKeys { it.key.id }
            val mixes = mixesOf(saved + fresh.filterValues { it.isNotEmpty() })
            _extensionMixes.value = when {
                mixes.isNotEmpty() -> UiState.Success(mixes)
                _extensionMixes.value is UiState.Success -> _extensionMixes.value
                else -> UiState.Error(text(R.string.nothing_to_explore))
            }
        }
    }

    /** The signed-in "Mixed for you" cards: My Mixes, Supermix, the mood mixes. */
    private val _mixes = MutableStateFlow<UiState<List<KeyedMix>>>(UiState.Loading)

    /** Radio's mixes: YouTube Music's, or the extension's when its side is chosen. */
    val mixes: StateFlow<UiState<List<KeyedMix>>> by lazy {
        // Posted (not immediate) so every property is set before the first load.
        // Meth: Customise Radio's "opens on", applied at once when changed.
        viewModelScope.launch(Dispatchers.Main) {
            AppSettings.radioStart.drop(1).collect { start ->
                when (start) {
                    "both" -> setRadioBoth()
                    else -> setRadioOnExtension(start == "extension")
                }
            }
        }
        viewModelScope.launch(Dispatchers.Main) {
            browseExtensionName.collect { name ->
                if (name != null && _radioBoth.value && _extensionMixes.value !is UiState.Success) loadExtensionMixes()
            }
        }
        combine(_mixes, _extensionMixes, combine(_radioOnExtension, _radioBoth, ::Pair), browseExtensionName) { youtube, extension, (on, both), name ->
            when {
                name == null -> youtube
                both -> bothMixes(youtube, extension)
                on -> extension
                else -> youtube
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)
    }

    /** METH: YouTube Music's and the extension's mixes taken in turn, so neither side is buried. */
    private fun bothMixes(youtube: UiState<List<KeyedMix>>, extension: UiState<List<KeyedMix>>): UiState<List<KeyedMix>> {
        val a = (youtube as? UiState.Success)?.data.orEmpty()
        val b = (extension as? UiState.Success)?.data.orEmpty()
        if (a.isEmpty() && b.isEmpty()) {
            return if (youtube is UiState.Loading || extension is UiState.Loading) UiState.Loading else youtube
        }
        val merged = ArrayList<KeyedMix>(a.size + b.size)
        for (i in 0 until maxOf(a.size, b.size)) {
            a.getOrNull(i)?.let(merged::add)
            b.getOrNull(i)?.let(merged::add)
        }
        return UiState.Success(merged)
    }

    private val _selectedMoodGenre = MutableStateFlow<MoodGenre?>(null)
    val selectedMoodGenre: StateFlow<MoodGenre?> = _selectedMoodGenre.asStateFlow()

    private val _moodGenreShelves = MutableStateFlow<UiState<List<HomeShelf>>>(UiState.Loading)
    val moodGenreShelves: StateFlow<UiState<List<HomeShelf>>> = _moodGenreShelves.asStateFlow()

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val results: StateFlow<UiState<List<SearchResult>>?> = _results.asStateFlow()

    /** The mixed YouTube Music result page is the fast, useful default. */
    private val _filter = MutableStateFlow(SearchFilter.ALL)
    val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    private val _searchLoadingMore = MutableStateFlow(false)
    val searchLoadingMore: StateFlow<Boolean> = _searchLoadingMore.asStateFlow()

    /** Increments once per first-page request so the UI can reset its list. */
    private val _searchScrollReset = MutableStateFlow(0)
    val searchScrollReset: StateFlow<Int> = _searchScrollReset.asStateFlow()

    /** True while a committed search is in flight — gates suggestion/media callbacks. */
    private var searchSubmitted = false

    /**
     * What the search page offers while a query is being typed, led by the
     * query itself.
     *
     * Non-empty *is* the signal that the field is mid-edit, so the screen
     * needs no second flag: these rows are shown in place of the results
     * whenever there are any, and cleared the moment a search is actually run
     * — see [submitSearch], [searchFor].
     *
     * Element 0 is always the raw text as typed. It's put there by the
     * keystroke itself rather than taken from the response, so the row the
     * thumb is already heading for is correct before the network answers, and
     * stays correct if it never does — YouTube's list never contains the
     * half-typed text, only completions of it.
     */
    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /**
     * Live media results shown alongside typeahead suggestions. Populated by a
     * lightweight search that runs in parallel with text completions; the UI
     * renders these as playable track cards and browse items below the text
     * suggestion rows. Cleared when the user commits to a search or empties
     * the field.
     */
    private val _typeaheadResults = MutableStateFlow<List<SearchResult>>(emptyList())
    val typeaheadResults: StateFlow<List<SearchResult>> = _typeaheadResults.asStateFlow()

    /** Where the Search tab looks — see [setSearchSource]. */
    private val _searchSource = MutableStateFlow(
        when (AppSettings.sourceSettings.value.searchStart) {
            com.meth.music.data.settings.SearchStart.EXTENSION -> SearchSource.EXTENSION
            com.meth.music.data.settings.SearchStart.LIBRARY -> SearchSource.LIBRARY
            com.meth.music.data.settings.SearchStart.YOUTUBE_MUSIC -> SearchSource.YOUTUBE
        },
    )
    val searchSource: StateFlow<SearchSource> = _searchSource.asStateFlow()

    /**
     * The Addons source's answer for the submitted query: every enabled addon
     * searched at once and their rows interleaved. Null until something has
     * been submitted. These songs carry source track keys, so a tap plays the
     * addon's own stream with no YouTube lookup in between.
     */
    private val _addonResults = MutableStateFlow<UiState<List<Song>>?>(null)
    val addonResults: StateFlow<UiState<List<Song>>?> = _addonResults.asStateFlow()
    private var addonSearchJob: Job? = null

    /** The words typed into the Addons search before, newest first. */
    val addonSearchHistory: StateFlow<List<String>> = SearchHistory.addonRecent

    fun removeAddonSearch(query: String) = SearchHistory.removeAddonQuery(query)

    fun clearAddonSearchHistory() = SearchHistory.clearAddonQueries()

    /** Kilex: the connected extension that searches (Spotify), by name; null hides its tab. */
    val searchExtensionName: StateFlow<String?> = ExtensionHost.extensions
        .map { list -> list.firstOrNull { it.connected && it.has(ExtensionFeature.SEARCH) }?.name }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Kilex: the search extension's answer, as the rows Search already draws. */
    private val _extensionResults = MutableStateFlow<UiState<List<SearchResult>>?>(null)
    val extensionResults: StateFlow<UiState<List<SearchResult>>?> = _extensionResults.asStateFlow()
    private var extensionSearchJob: Job? = null

    /** Answers already fetched this session, by query and filter: flipping filters is instant. */
    private val extensionSearchCache = object : LinkedHashMap<String, List<SearchResult>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<SearchResult>>?) = size > 24
    }

    /** Every track in the Local Music folder, read when the Library source is picked. */
    private val _librarySongs = MutableStateFlow<UiState<List<Song>>>(UiState.Loading)

    /**
     * The Library source's answer for the current query: the Local Music
     * folder narrowed by the same match its own filter box uses, so the two
     * places never disagree about what is on the device. Null while the field
     * is empty — there is nothing asked yet.
     */
    val libraryResults: StateFlow<UiState<List<Song>>?> = combine(_librarySongs, _query, _library) { state, query, library ->
        val term = query.trim()
        // Kilex: liked and saved songs (both services') count as the Library too.
        val saved = (library as? UiState.Success)?.data?.let { it.likedSongs + it.librarySongs }.orEmpty()
            .filter { it.matchesSearch(term) }
        when {
            term.isEmpty() -> null
            state is UiState.Success -> UiState.Success((saved + state.data.filter { it.matchesSearch(term) }).distinctBy { it.videoId })
            saved.isNotEmpty() -> UiState.Success(saved.distinctBy { it.videoId })
            else -> state
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Kilex: the Library's playlists, albums and artists (both services') whose name has the
     * query, for the Library tab of Search.
     */
    val libraryCardResults: StateFlow<List<BrowseItem>> = combine(_library, _query) { library, query ->
        val term = query.trim()
        if (term.isEmpty()) return@combine emptyList()
        (library as? UiState.Success)?.data?.shelves.orEmpty()
            .flatMap { it.items }
            .filter { it.browseId != null && (it.title.contains(term, ignoreCase = true) || it.subtitle.contains(term, ignoreCase = true)) }
            .distinctBy { it.browseId }
            .take(LIBRARY_CARD_RESULTS)
            .map { BrowseItem(it.browseId!!, it.title, it.subtitle, it.thumbnailUrl, BrowseType.OTHER, it.provider) }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // The search pipeline's own state. Declared here, above [init], because
    // that is where the collector is started from and a property declared
    // below it would still be null when it runs. See [startSearchPipeline].

    /**
     * Buffered so an emission is never lost to a collector that happens to be
     * mid-search, and [BufferOverflow.DROP_OLDEST] because when two arrive
     * together the later one is the one meant.
     */
    private val searchRequests = MutableSharedFlow<SearchRequest>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /**
     * The same arrangement as [searchRequests], for the typeahead — where the
     * drop policy earns its keep rather than just being safe: this one really
     * does take a keystroke each, and a fast typist's backlog should collapse
     * to the prefix they ended on instead of being worked through a letter at
     * a time.
     */
    private val suggestRequests = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** METH: what is typed in the Spotify tab, for [startExtensionSuggestPipeline]. */
    private val extensionSuggestRequests = MutableSharedFlow<String>(
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )


    private val newestRequestId = AtomicLong(0L)

    /**
     * Results of recent searches, so a query searched before is answered
     * without asking again. That covers the two ways a query is repeated most:
     * a filter tab, which re-runs the same text against a different tab and
     * then usually goes back, and a term tapped out of the recent searches.
     *
     * Its other half is [prefixMatch], which is what the typeahead makes worth
     * keeping: picking "coldplay yellow" off a list is normally preceded by
     * having searched "coldplay", and those results are close enough to leave
     * up for the moment the narrower one takes rather than blanking the page
     * to a spinner.
     */
    private data class SearchCacheEntry(
        val rows: List<SearchResult>,
        val continuation: String?,
    )

    private data class SearchSession(
        val key: String,
        val requestId: Long,
        val filter: SearchFilter,
        val continuation: String?,
    )

    private val searchCache = LruCache<String, SearchCacheEntry>(SEARCH_CACHE_ENTRIES)
    private var searchSession: SearchSession? = null

    /** Synced lyrics for whatever is playing; null while unknown or absent. */
    private val _lyrics = MutableStateFlow<List<LyricLine>?>(null)
    val lyrics: StateFlow<List<LyricLine>?> = _lyrics.asStateFlow()

    /** Which of the four databases [lyrics] came from, for the panel's credit. */
    private val _lyricsSource = MutableStateFlow<LyricsSource?>(null)
    val lyricsSource: StateFlow<LyricsSource?> = _lyricsSource.asStateFlow()

    /**
     * Whether the lookup for the current track has finished. [lyrics] alone
     * can't tell "still looking" apart from "looked, found nothing" — both
     * are null — and the player needs that distinction to show "Lyrics not
     * available" only once it actually means that.
     */
    private val _lyricsChecked = MutableStateFlow(false)
    val lyricsChecked: StateFlow<Boolean> = _lyricsChecked.asStateFlow()

    private var lyricsJob: Job? = null
    private val manualLyricsJobs = mutableMapOf<LyricsSource, Job>()

    private val _lyricsProviderStates = MutableStateFlow(
        LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED },
    )
    val lyricsProviderStates: StateFlow<Map<LyricsSource, LyricsProviderState>> =
        _lyricsProviderStates.asStateFlow()

    /** Completed hits are retained for the playing track so choosing one is instant. */
    private val lyricsProviderResults = ConcurrentHashMap<LyricsSource, LyricsRepository.Result>()

    private data class LyricsRequest(
        val videoId: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val album: String?,
    )

    private var currentLyricsRequest: LyricsRequest? = null
    private var lyricsGeneration = 0L
    private var selectedLyricsSource: LyricsSource? = null

    /**
     * What the loaded lyrics are for. Both the track *and* the settings that
     * chose them, so switching a source on or off re-runs the lookup rather
     * than leaving the last answer sitting on a player that would now find a
     * different one.
     */
    private var lyricsFor: List<Any>? = null

    /**
     * Called as the playing track changes; cheap no-op when already loaded.
     *
     * [localUri] is the file this track plays from when it is on the device,
     * and it is tried before the network: a downloaded track had its lyrics
     * fetched once already and written into its own file (see `LyricsTag`), so
     * asking the same servers again is a round trip to arrive at a string that
     * is on disk — and one that fails outright with the connection off, which
     * is what made a downloaded song show nothing offline.
     */
    fun loadLyrics(
        videoId: String,
        title: String,
        artist: String,
        durationMs: Long,
        album: String? = null,
        localUri: String? = null,
    ) {
        val sources = if (AppSettings.syncedLyrics.value) {
            AppSettings.lyricsSources.value
        } else {
            emptySet()
        }
        val key = lyricsLookupKey(
            videoId, sources, AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
        )
        if (lyricsFor == key) return
        // The duration lands a beat after the track, and a database match needs
        // it. Turned away here rather than inside the job below: claiming the
        // lookup first and giving it up asynchronously means the very re-trigger
        // that carries the duration can arrive while the claim still stands, be
        // dropped as a duplicate, and leave the track marked as being looked up
        // by nobody — which is what left a paused track loading for ever, since
        // pausing is when the duration is most likely to arrive a frame late.
        if (localUri == null && durationMs <= 0L) return
        lyricsFor = key
        lyricsGeneration += 1
        val generation = lyricsGeneration
        currentLyricsRequest = LyricsRequest(videoId, title, artist, durationMs, album)
        selectedLyricsSource = null
        manualLyricsJobs.values.forEach(Job::cancel)
        manualLyricsJobs.clear()
        lyricsProviderResults.clear()
        _lyricsProviderStates.value =
            LyricsSource.entries.associateWith { LyricsProviderState.NOT_FETCHED }
        _lyrics.value = null
        _lyricsSource.value = null
        lyricsJob?.cancel()
        if (sources.isEmpty()) {
            // Switched off, or every source unticked. Nothing to look up, and
            // nothing to say about it — the player drops the lyric strip
            // rather than reporting a track with no lyrics.
            _lyricsChecked.value = true
            return
        }
        _lyricsChecked.value = false
        lyricsJob = viewModelScope.launch {
            // The file first, and without the duration gate below: a length is
            // only needed to *match* a track against a stranger's database, and
            // nothing is being matched here — these lyrics were written into
            // this exact file, for this exact recording.
            // Plain words from the file: shown at once, but they only stand in
            // until a source answers with timing. Most taggers store lyrics
            // untimed (an MP3's USLT nearly always is), and ending the lookup
            // on them would cost every such file the synced lyrics it got
            // before the file's own words were read at all.
            var embeddedPlain: List<LyricLine>? = null
            if (localUri != null) {
                EmbeddedLyrics.forUri(getApplication(), localUri)?.let { embedded ->
                    _lyrics.value = embedded
                    // No source to name: what the file records is the lyrics,
                    // not which of the eight services they came from months ago.
                    _lyricsSource.value = null
                    _lyricsChecked.value = true
                    if (EmbeddedLyrics.isSynced(embedded)) return@launch
                    embeddedPlain = embedded
                }
            }
            // METH: a streamed song keeps the lyrics it already showed, so losing
            // signal does not take the words away with it. Shown, never in place of
            // asking: the sources are still gone through, because picking another
            // one in the drawer has to change what is on screen, and a cache that
            // answered first would leave that switch looking broken.
            var cachedLyrics: List<LyricLine>? = null
            if (localUri == null) {
                StreamedLyrics.read(getApplication(), videoId)?.let { cached ->
                    cachedLyrics = cached
                    _lyrics.value = cached
                    _lyricsSource.value = null
                }
            }
            if (durationMs <= 0L) {
                // Duration arrives a beat after the track does; wait for it.
                lyricsFor = null
                return@launch
            }
            // METH: a local file matched on Spotify by hand is looked up under Spotify's names.
            val named = com.meth.music.extension.LocalSpotifyMatch.pickFor(videoId, localUri)
            val found = LyricsRepository.lyrics(
                videoId, named?.title ?: title, named?.artist ?: artist, durationMs, named?.album ?: album, sources,
                AppSettings.lyricsSourceOrder.value, AppSettings.prioritizeSyllableSync.value,
                onSourceStarted = { source -> providerStarted(generation, source) },
                onSourceResult = { source, result ->
                    providerFinished(generation, source, result)
                },
                onSourceCancelled = { source -> providerCancelled(generation, source) },
            )
            val picked = selectedLyricsSource?.let(lyricsProviderResults::get)
            // The file's own words beat a stranger's untimed copy; only timing,
            // or a provider the listener picked by hand, displaces them.
            val selected = picked
                ?: found?.takeIf { embeddedPlain == null || EmbeddedLyrics.isSynced(it.lines) }
            if (localUri == null) {
                selected?.let { StreamedLyrics.save(getApplication(), videoId, it.lines) }
            }
            val fallback = embeddedPlain ?: cachedLyrics
            if (selected == null && fallback != null) {
                _lyrics.value = fallback
                _lyricsSource.value = null
            } else {
                _lyrics.value = selected?.lines
                _lyricsSource.value = selected?.source
            }
            _lyricsChecked.value = true
        }
    }

    /**
     * Selects a provider from the player drawer. Completed hits are applied
     * from memory; misses are inert; only an untouched provider goes online.
     */
    fun selectLyricsProvider(source: LyricsSource) {
        val request = currentLyricsRequest ?: return
        when (_lyricsProviderStates.value[source]) {
            LyricsProviderState.FOUND -> {
                selectedLyricsSource = source
                lyricsProviderResults[source]?.let(::showLyricsResult)
            }
            LyricsProviderState.FETCHING -> {
                // Apply it as soon as the already-running automatic attempt completes.
                selectedLyricsSource = source
            }
            LyricsProviderState.NOT_FETCHED, null -> {
                selectedLyricsSource = source
                fetchLyricsProvider(request, lyricsGeneration, source)
            }
            LyricsProviderState.NOT_FOUND -> Unit
        }
    }

    private fun fetchLyricsProvider(
        request: LyricsRequest,
        generation: Long,
        source: LyricsSource,
    ) {
        if (manualLyricsJobs[source]?.isActive == true) return
        manualLyricsJobs[source] = viewModelScope.launch {
            LyricsRepository.lyrics(
                videoId = request.videoId,
                title = request.title,
                artist = request.artist,
                durationMs = request.durationMs,
                album = request.album,
                sources = setOf(source),
                order = listOf(source),
                prioritizeSyllableSync = false,
                onSourceStarted = { provider -> providerStarted(generation, provider) },
                onSourceResult = { provider, result ->
                    providerFinished(generation, provider, result)
                },
                onSourceCancelled = { provider -> providerCancelled(generation, provider) },
            )
        }
    }

    private fun providerStarted(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FETCHING) }
    }

    private fun providerFinished(
        generation: Long,
        source: LyricsSource,
        result: LyricsRepository.Result?,
    ) {
        if (generation != lyricsGeneration) return
        if (result == null) {
            _lyricsProviderStates.update { it + (source to LyricsProviderState.NOT_FOUND) }
            return
        }
        lyricsProviderResults[source] = result
        _lyricsProviderStates.update { it + (source to LyricsProviderState.FOUND) }
        if (selectedLyricsSource == source) showLyricsResult(result)
    }

    private fun providerCancelled(generation: Long, source: LyricsSource) {
        if (generation != lyricsGeneration) return
        _lyricsProviderStates.update { states ->
            if (states[source] == LyricsProviderState.FETCHING) {
                states + (source to LyricsProviderState.NOT_FETCHED)
            } else {
                states
            }
        }
        // A tap may have selected a provider while the priority race was still
        // using it. If that race then cancels the loser, honour the tap with a
        // dedicated request instead of leaving the row stuck at "Fetching".
        if (selectedLyricsSource == source) {
            currentLyricsRequest?.let { fetchLyricsProvider(it, generation, source) }
        }
    }

    private fun showLyricsResult(result: LyricsRepository.Result) {
        _lyrics.value = result.lines
        _lyricsSource.value = result.source
        _lyricsChecked.value = true
    }

    private val _account = MutableStateFlow<Account?>(null)
    val account: StateFlow<Account?> = _account.asStateFlow()

    /**
     * The channels this login can act as. Empty until the picker asks for
     * them — it is one more request per sign-in and nothing else on the
     * settings page needs the answer.
     */
    private val _channels = MutableStateFlow<List<AccountChannel>>(emptyList())
    val channels: StateFlow<List<AccountChannel>> = _channels.asStateFlow()

    private val _channelsLoading = MutableStateFlow(false)

    /**
     * The chosen channel's [AccountChannel.key], or null while the app is
     * acting as whichever channel YouTube Music serves by default.
     */
    private val _selectedChannelKey = MutableStateFlow(
        authStore.activeSession?.activeProfileId ?: authStore.channelPageId ?: authStore.channelDataSyncId,
    )

    private val _selectedChannelName = MutableStateFlow(
        authStore.activeSession?.profiles?.firstOrNull { it.profileId == authStore.activeProfileId }?.name
            ?: authStore.channelName,
    )
    val selectedChannelName: StateFlow<String?> = _selectedChannelName.asStateFlow()

    /** Source of truth for Google sessions and their YouTube identities. */
    private val _googleAccounts = MutableStateFlow(authStore.sessions)
    val googleAccounts: StateFlow<List<GoogleAccountSession>> = _googleAccounts.asStateFlow()
    private val _activeAccountId = MutableStateFlow(authStore.activeSession?.accountId)
    val activeAccountId: StateFlow<String?> = _activeAccountId.asStateFlow()
    private val _activeProfileId = MutableStateFlow(authStore.activeProfileId)
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    private val _history = MutableStateFlow<UiState<HistoryFeed>>(UiState.Loading)
    val history: StateFlow<UiState<HistoryFeed>> = _history.asStateFlow()
    private val _historyFilter = MutableStateFlow(HistoryFilter.BOTH)
    val historyFilter: StateFlow<HistoryFilter> = _historyFilter.asStateFlow()

    /** In-memory cache is partitioned by account and profile; it is never shared. */
    private data class ListenerSnapshot(
        val account: Account?, val library: UiState<LibraryPage>,
        val history: UiState<HistoryFeed>, val playlists: List<UserPlaylist>,
        val owned: Map<String, Boolean>,
    )
    private val listenerCache = mutableMapOf<String, ListenerSnapshot>()

    /** True while an account switch is in flight; surfaced for UI and recovery. */
    private val _accountSwitching = MutableStateFlow(false)

    /**
     * Album / artist / playlist pages, as a stack — opening an artist from an
     * album page and pressing back returns to the album, not to search.
     */
    private val _detailStack = MutableStateFlow<List<DetailPage>>(emptyList())
    val detailStack: StateFlow<List<DetailPage>> = _detailStack.asStateFlow()

    /**
     * The app's back stack: the routes pushed over the tabs, interleaved with
     * [detailStack]. Held here so it survives a configuration change along
     * with the release pages it is ordered against.
     */
    val navigator = AppNavigator(
        detailDepth = { _detailStack.value.size },
        popDetail = ::closeDetail,
        clearDetails = ::clearDetail,
    )

    /** UI-side continuation fetches that can be handed to the playback service. */
    private val fillInJobs = mutableMapOf<String, Job>()

    private val _releaseLibrary = MutableStateFlow<Map<String, LibraryState>>(emptyMap())

    /**
     * Library state of releases that are only a card on some page — the artist
     * page's top release — keyed by browse id. They have no page of their own on
     * the stack to carry it, so it is read off the release and kept here.
     */
    val releaseLibrary: StateFlow<Map<String, LibraryState>> = _releaseLibrary.asStateFlow()

    /** Reads whether the release [browseId] is saved, once; a no-op if already known. */
    fun loadReleaseLibrary(browseId: String) {
        if (browseId in _releaseLibrary.value) return
        viewModelScope.launch {
            YtMusicRepository.releaseLibraryState(browseId).getOrNull()?.let { state ->
                _releaseLibrary.value += (browseId to state)
            }
        }
    }

    /** Saves the release [browseId] to the library or takes it out, as [toggleLibrary] does for a page. */
    fun toggleReleaseLibrary(browseId: String) {
        if (!requireSignIn()) return
        viewModelScope.launch {
            val current = _releaseLibrary.value[browseId]
                ?: YtMusicRepository.releaseLibraryState(browseId).getOrNull()
                ?: return@launch
            val target = !current.saved
            _releaseLibrary.value += (browseId to current.copy(saved = target))
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                libraryStale = true
            } else {
                _releaseLibrary.value += (browseId to current)
            }
        }
    }


    /** Set once per launch if GitHub has a release newer than this build. */
    val updateAvailable: StateFlow<AppUpdateChecker.UpdateInfo?> = AppUpdateChecker.available

    // ---- Ratings, library and playlists -------------------------------------

    /**
     * Ratings this session has set, which win over whatever the library feed
     * last said.
     *
     * Kept apart from the library rather than folded into it because the two
     * answer different questions: Liked Music is what YouTube knew when the
     * page was fetched, and this is what the user has done since. Layering
     * them ([likeStatuses]) means a tap shows immediately without the library
     * having to be re-fetched, and a later refresh can't undo it.
     */
    /** Every rating known for this account: the library's, then this session's. */
    val likeStatuses: StateFlow<Map<String, LikeStatus>> =
        combine(_library, LikeState.overrides, com.meth.music.extension.ExtensionLikes.liked, AppSettings.sourceSettings, _signedIn) { library, overrides, extensionLiked, sources, signedIn ->
            val liked = (library as? UiState.Success)?.data?.likedSongs
                ?.associate { it.videoId to LikeStatus.LIKE }
                .orEmpty()
            // Kilex: when hearts go to Spotify, a song liked there shows a full heart too
            // (through its saved YouTube Music match).
            // METH: signed out of YouTube Music, every like goes to Spotify (see setLike), so
            // Spotify's likes show whatever "Liked songs go to" says (a listener's report).
            val spotifyLiked = if (sources.likesTo == com.meth.music.data.settings.ServiceChoice.YOUTUBE_MUSIC && signedIn) emptyMap()
                else buildMap {
                    val directConfig = com.meth.music.data.sources.SourceRegistry.extensionAudio()?.id
                    extensionLiked.forEach { id ->
                        // ...and the hearts read the queue's track key for it.
                        directConfig?.let { put(com.meth.music.data.sources.SourceRegistry.trackKey(it, id), LikeStatus.LIKE) }
                        // A song played straight from Spotify is asked about by its Spotify id.
                        put(id, LikeStatus.LIKE)
                        (com.meth.music.data.spotify.SpotifyMatchCache.lookup(id) as? com.meth.music.data.spotify.SpotifyMatchCache.Lookup.Found)
                            ?.song?.videoId?.let { put(it, LikeStatus.LIKE) }
                    }
                }
            liked + spotifyLiked + overrides
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun likeStatusOf(videoId: String): LikeStatus =
        likeStatuses.value[videoId]
            // METH: a song played straight from Spotify carries a track key; its Spotify id is inside.
            ?: com.meth.music.data.sources.SourceRegistry.parseTrackKey(videoId)?.second?.let { likeStatuses.value[it] }
            // METH: starred from the notification while signed out; the account has no say.
            ?: if (OfflinePlaylists.isStreamLiked(videoId)) LikeStatus.LIKE else LikeStatus.INDIFFERENT

    /**
     * Sets (or clears) the thumbs rating on [videoId].
     *
     * Written to the screen first and rolled back if YouTube refuses. A rating
     * is a one-tap, low-stakes action taken while a song is playing; waiting
     * on a round trip before the heart fills reads as the tap not having
     * registered, and people tap again.
     */
    private val _unlikeUndo = kotlinx.coroutines.flow.MutableSharedFlow<List<Song>>(extraBufferCapacity = 4)
    /** Recently unliked songs, so the UI can offer one tap back. */
    val unlikeUndo = _unlikeUndo.asSharedFlow()

    fun setLike(videoId: String, status: LikeStatus, song: Song? = null, announceUndo: Boolean = true) {
        // Kilex: Sources → "Liked songs go to". Spotify when chosen and the song is found there;
        // YouTube Music when chosen, or as the fallback when Spotify can't.
        val likesTo = AppSettings.sourceSettings.value.likesTo
        // METH: with YouTube Music not signed in, Spotify takes the like whatever the setting says
        // (a fallback, not a new meaning: YouTube Music can't take it).
        // METH: a Spotify song played from Spotify has no YouTube Music copy, so YouTube Music
        // can't take its like: it goes to Spotify (a fallback, as when YouTube isn't signed in).
        val noYouTube = song != null && com.meth.music.data.sources.ExtensionPlayback.isDirect(song)
        val toSpotify = song != null && status != LikeStatus.DISLIKE &&
            (likesTo != com.meth.music.data.settings.ServiceChoice.YOUTUBE_MUSIC || !_signedIn.value || noYouTube) &&
            ExtensionCalls.editor() != null
        if (!toSpotify && !requireSignIn()) return
        val previous = likeStatusOf(videoId)
        if (previous == status) return
        if (announceUndo && previous == LikeStatus.LIKE && status == LikeStatus.INDIFFERENT && song != null) {
            _unlikeUndo.tryEmit(listOf(song))
        }
        LikeState.set(videoId, status)
        viewModelScope.launch {
            val liked = status == LikeStatus.LIKE
            val (spotify, spotifyId) = if (toSpotify) com.meth.music.extension.KilexSpotify.like(song!!, liked)
                else com.meth.music.extension.KilexSpotify.Like.NOT_THERE to null
            val spotifyTook = spotify == com.meth.music.extension.KilexSpotify.Like.TOOK || spotify == com.meth.music.extension.KilexSpotify.Like.KEPT_FOR_LATER
            if (spotifyTook && spotifyId != null) syncExtensionLikedSongs(song!!, spotifyId, liked)
            if (spotify == com.meth.music.extension.KilexSpotify.Like.KEPT_FOR_LATER) showLibraryNotice(R.string.kilex_spotify_kept)
            val onlySpotify = likesTo == com.meth.music.data.settings.ServiceChoice.EXTENSION || noYouTube
            // Spotify refused (not a missing song): the heart goes back, unless YouTube Music takes it too.
            if (spotify == com.meth.music.extension.KilexSpotify.Like.REFUSED) {
                showLibraryNotice(R.string.kilex_spotify_failed)
                if (onlySpotify || !_signedIn.value) {
                    LikeState.set(videoId, previous)
                    return@launch
                }
            }
            if (spotifyTook && (onlySpotify || !_signedIn.value)) return@launch
            // Chosen Spotify, but the song isn't there: say where it went instead.
            if (onlySpotify && spotify == com.meth.music.extension.KilexSpotify.Like.NOT_THERE && liked && _signedIn.value) {
                showLibraryNotice(R.string.kilex_like_not_on_spotify)
            }
            if (!_signedIn.value) {
                // METH: Spotify-only, and Spotify hasn't got this song: say so rather than
                // dropping the heart without a word.
                if (spotify == com.meth.music.extension.KilexSpotify.Like.NOT_THERE && liked) {
                    showLibraryNotice(R.string.meth_like_not_found)
                }
                LikeState.set(videoId, previous)
                return@launch
            }
            // A Spotify-only song never goes to YouTube Music: its id isn't one YouTube knows.
            if (noYouTube) {
                if (!spotifyTook) LikeState.set(videoId, previous)
                return@launch
            }
            YtMusicRepository.rate(videoId, status).fold(
                onSuccess = {
                    // Liked Music is now out of date either way.
                    libraryStale = true
                    if (status != LikeStatus.LIKE) dropFromLikedLists(videoId)
                    // Clearing the heart means forgetting the song, not
                    // demoting it — see [forgetFromLibrary].
                    val unliked = previous == LikeStatus.LIKE &&
                        status == LikeStatus.INDIFFERENT
                    if (unliked) forgetFromLibrary(videoId)
                },
                onFailure = {
                    if (!spotifyTook) LikeState.set(videoId, previous)
                },
            )
        }
    }

    /**
     * Takes an un-liked track out of the library as well, and reports whether
     * it did.
     *
     * Liking and saving are two independent flags on YouTube's side, and
     * clearing only the first leaves the song saved — still feeding the
     * Library tab's Artists shelf, still in the library feeds, with nowhere
     * left in this app to reach it and finish the job. Clearing the heart
     * reads as "forget this song", so it clears both.
     *
     * The token is fetched here rather than taken from [songMenu] because the
     * heart in the player never opens a menu, so there is often nothing
     * cached to take. One extra request, on an action nobody performs in bulk.
     * A song that was never saved has no removal token and this is a no-op.
     */
    private suspend fun forgetFromLibrary(videoId: String): Boolean {
        val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return false
        val token = menu.removeFromLibraryToken?.takeIf { menu.inLibrary } ?: return false
        if (YtMusicRepository.setLibraryStatus(token).isFailure) return false
        // The menu may be the one on screen; don't leave it offering a
        // removal that has already happened.
        _songMenu.value = _songMenu.value?.copy(inLibrary = false)
        return true
    }

    /**
     * Takes an un-liked track out of the lists that exist *because* it was
     * liked — the Library tab's Liked Music section, and the Liked Music page
     * itself if it happens to be open.
     *
     * Marking the library stale isn't enough on its own: that only acts when
     * the tab is next opened, and un-liking is nearly always done from inside
     * one of these two lists, looking straight at the row. Leaving it there
     * reads as the tap not having worked — the menu says "Like" again while
     * the song sits in Liked Music.
     *
     * Only ever removes. A track liked from somewhere else doesn't get spliced
     * into a list that YouTube orders for itself; the next fetch places it.
     */
    private fun dropFromLikedLists(videoId: String) {
        val library = (_library.value as? UiState.Success)?.data
        if (library != null && library.likedSongs.any { it.videoId == videoId }) {
            _library.value = UiState.Success(
                library.copy(likedSongs = library.likedSongs.filterNot { it.videoId == videoId }),
            )
        }
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            if (page.browseId != YtMusicRepository.LIKED_MUSIC || songs == null) {
                page
            } else {
                page.copy(songs = UiState.Success(songs.filterNot { it.videoId == videoId }))
            }
        }
    }

    /** The heart: liked becomes neutral, anything else becomes liked. */
    /**
     * METH: likes every song of a playlist or album, one at a time (so the service isn't
     * flooded), on the service chosen for likes. Songs already liked are skipped.
     */
    fun likeAll(songs: List<Song>) {
        val todo = songs.filter { it.videoId.isNotBlank() && likeStatusOf(it.videoId) != LikeStatus.LIKE }
            .distinctBy { it.videoId }
        if (todo.isEmpty()) return
        showLibraryNotice(R.string.meth_liking_all)
        viewModelScope.launch {
            todo.forEach { song ->
                setLike(song.videoId, LikeStatus.LIKE, song)
                kotlinx.coroutines.delay(LIKE_ALL_GAP_MS)
            }
        }
    }

    // ---- METH: a playlist's suggestions, from YouTube Music or Spotify (as Myspoti offers) ----

    private val suggestJobs = mutableMapOf<String, Job>()

    /** METH: the last suggestions each page got from each choice, and when, for switching back at once. */
    private val suggestKept = mutableMapOf<String, Pair<Long, List<Song>>>()

    /** Suggested already on a page (shown, added or refreshed away): not suggested again there. */
    private val suggestSeen = mutableMapOf<String, MutableSet<String>>()

    private fun updateDetail(browseId: String, change: (DetailPage) -> DetailPage) {
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) change(it) else it }
    }

    /** Whose suggestions one of your own playlists can show; empty for anything else. */
    fun suggestSources(browseId: String): List<Provider> {
        val own = editablePlaylist(browseId) ?: return emptyList()
        if (own.provider == Provider.EXTENSION && own.playlistId == com.meth.music.extension.KilexSpotify.LIKED_ID) return emptyList()
        val spotify = ExtensionHost.serving(ExtensionFeature.RADIO).isNotEmpty()
        return listOfNotNull(Provider.YOUTUBE_MUSIC, Provider.EXTENSION.takeIf { spotify })
    }

    /** A Spotify playlist's page asks its own service for suggestions once, when it opens (YouTube's come with the page). */
    fun startSuggestions(browseId: String) {
        val page = _detailStack.value.firstOrNull { it.browseId == browseId } ?: return
        if (page.provider != Provider.EXTENSION || page.suggestedFrom != null || page.suggestedSongs.isNotEmpty()) return
        if (Provider.EXTENSION in suggestSources(browseId)) loadSuggestions(browseId, Provider.EXTENSION)
    }

    /**
     * New suggestions for [browseId] from [from] (null: the same choice again, for Refresh).
     * METH: [both] asks both services at once and mixes them, one of each in turn.
     */
    fun loadSuggestions(browseId: String, from: Provider?, both: Boolean = false) {
        val first = _detailStack.value.firstOrNull { it.browseId == browseId } ?: return
        val source = from ?: first.suggestedFrom ?: if (first.provider == Provider.EXTENSION) Provider.EXTENSION else Provider.YOUTUBE_MUSIC
        val mixed = if (from == null && !both) first.suggestedBoth else both
        suggestJobs[browseId]?.cancel()
        // METH: switching between Both, YouTube and Spotify shows what each just gave at once;
        // only Refresh (from == null) asks again.
        if (from != null || both) {
            suggestKept["$browseId|${source.name}|$mixed"]?.takeIf { System.currentTimeMillis() - it.first < SUGGEST_KEEP_MS }?.let { (_, kept) ->
                updateDetail(browseId) { it.copy(suggestedSongs = kept, suggestedLoading = false, suggestedFrom = source, suggestedBoth = mixed) }
                return
            }
        }
        updateDetail(browseId) {
            it.copy(
                suggestedFrom = source,
                suggestedBoth = mixed,
                suggestedLoading = true,
                suggestedSongs = if ((from != null || both) && (from != (it.suggestedFrom ?: it.provider) || mixed != it.suggestedBoth)) emptyList() else it.suggestedSongs,
            )
        }
        suggestJobs[browseId] = viewModelScope.launch {
            // The playlist's own songs first: suggestions never repeat them, and they seed them.
            val songs = kotlinx.coroutines.withTimeoutOrNull(SUGGEST_WAIT_MS) {
                _detailStack.map { stack -> stack.firstOrNull { it.browseId == browseId }?.songs }
                    .first { it !is UiState.Loading }
            }.let { (it as? UiState.Success)?.data.orEmpty() }
            val page = _detailStack.value.firstOrNull { it.browseId == browseId } ?: return@launch
            fun key(song: Song) = song.externalId ?: song.videoId
            // METH: the same song from the other service (or already in the playlist under the
            // other service's id) is caught by its name and main artist.
            fun sameSong(song: Song) = suggestKey(song)
            val inList = songs.flatMapTo(HashSet()) { listOfNotNull(it.videoId, it.externalId) }
            val namesInList = songs.mapTo(HashSet(), ::sameSong)
            val seen = suggestSeen.getOrPut(browseId) { mutableSetOf() }
            page.suggestedSongs.forEach { seen += key(it); seen += sameSong(it) }
            val started = System.currentTimeMillis()
            // One service's suggestions, never longer than SUGGEST_SERVICE_MS: a slow answer is dropped.
            suspend fun from(service: Provider): List<Song> = kotlinx.coroutines.withTimeoutOrNull(SUGGEST_SERVICE_MS) {
                runCatching {
                    if (service == Provider.EXTENSION) spotifySuggestions(page, songs, seen) else youtubeSuggestions(page, songs)
                }.getOrDefault(emptyList())
            }.orEmpty()
            val other = if (source == Provider.EXTENSION) Provider.YOUTUBE_MUSIC else Provider.EXTENSION
            var answered = source
            val fetched = if (mixed) {
                kotlinx.coroutines.coroutineScope {
                    val youtube = async { from(Provider.YOUTUBE_MUSIC) }
                    val spotify = async { from(Provider.EXTENSION) }
                    interleave(youtube.await(), spotify.await())
                }
            } else {
                // METH: the chosen service first. If it hasn't answered in a few seconds the other
                // starts too, and it fills the box when the chosen one comes back empty or too
                // late, so the box is never empty or stuck because one service was slow.
                kotlinx.coroutines.coroutineScope {
                    val primary = async { from(source) }
                    val backup = async(start = kotlinx.coroutines.CoroutineStart.LAZY) { from(other) }
                    if (kotlinx.coroutines.withTimeoutOrNull(SUGGEST_BACKUP_AFTER_MS) { primary.await() } == null) backup.start()
                    val first = primary.await()
                    if (first.isNotEmpty()) { backup.cancel(); first } else { answered = other; backup.await() }
                }
            }
            com.meth.music.data.TrackLog.i("Kilex", "suggestions: ${fetched.size} from ${if (mixed) "both" else answered.name} in ${System.currentTimeMillis() - started} ms")
            fun notInList(song: Song) = song.videoId !in inList && (song.externalId == null || song.externalId !in inList) &&
                sameSong(song) !in namesInList
            val fresh = fetched.filter { song -> notInList(song) && key(song) !in seen && sameSong(song) !in seen }
            // METH: there is no limit: once every song a service gives was suggested before (it
            // often gives the same few), the page starts over rather than showing nothing.
            if (fresh.isEmpty()) seen.clear()
            val found = fresh.ifEmpty { fetched.filter(::notInList) }
                .distinctBy(::sameSong)
                .take(SUGGEST_COUNT)
            found.forEach { seen += key(it); seen += sameSong(it) }
            // The chip shows the service that really answered (the other one when the chosen had none).
            val shownFrom = if (found.isEmpty() || mixed) source else answered
            if (found.isNotEmpty()) suggestKept["$browseId|${shownFrom.name}|$mixed"] = System.currentTimeMillis() to found
            updateDetail(browseId) { it.copy(suggestedSongs = found, suggestedLoading = false, suggestedFrom = shownFrom, suggestedBoth = mixed) }
        }
    }

    /** YouTube Music's: a radio of a few of the playlist's songs, or for an empty one, songs found by its name. */
    private suspend fun youtubeSuggestions(page: DetailPage, songs: List<Song>): List<Song> {
        if (songs.isEmpty()) {
            val name = page.title.filter { it.isLetterOrDigit() || it.isWhitespace() }.trim()
            if (name.isEmpty()) return emptyList()
            return YtMusicRepository.search(name, SearchFilter.SONGS).getOrNull().orEmpty()
                .mapNotNull { (it as? SearchResult.Track)?.song }
        }
        // METH: seeds that are YouTube songs already need no matching, so they go first; the
        // radios are asked all at once rather than one after another.
        val (ready, needMatch) = songs.shuffled().partition {
            !it.videoId.startsWith(SPOTIFY_PENDING_PREFIX) && !it.videoId.startsWith(SPOTIFY_MISSING_PREFIX) &&
                !com.meth.music.data.sources.ExtensionPlayback.isDirect(it)
        }
        val seeds = (ready + needMatch).take(SUGGEST_SEEDS)
        return kotlinx.coroutines.coroutineScope {
            seeds.map { seed ->
                async {
                    val id = youtubeCopy(seed)?.videoId ?: return@async emptyList<Song>()
                    YtMusicRepository.radio(id).getOrNull().orEmpty().drop(1).take(SUGGEST_PER_SEED)
                }
            }.awaitAll().flatten().shuffled()
        }
    }

    /** METH: one song's name and main artist, the same on either service. */
    private fun suggestKey(song: Song): String {
        val title = song.title.lowercase().substringBefore(" (").substringBefore(" [").substringBefore(" - ").filter { it.isLetterOrDigit() }
        val artist = song.mainArtistName().lowercase().filter { it.isLetterOrDigit() }
        return "$title|$artist"
    }

    /** METH: one from each list in turn, so Both reads as both. */
    private fun <T> interleave(a: List<T>, b: List<T>): List<T> =
        (0 until maxOf(a.size, b.size)).flatMap { i -> listOfNotNull(a.getOrNull(i), b.getOrNull(i)) }

    /** Spotify's: its own "Recommended songs" for a Spotify playlist; else a Spotify radio of a few of its songs. */
    private suspend fun spotifySuggestions(page: DetailPage, songs: List<Song>, seen: Set<String>): List<Song> {
        val extension = ExtensionHost.serving(ExtensionFeature.RADIO).firstOrNull() ?: return emptyList()
        val own = ExtRef.parse(page.browseId)?.takeIf { page.provider == Provider.EXTENSION }
        val picked = if (own != null) {
            // Spotify's ids are 22 letters long; YouTube's are 11.
            val skip = (songs.mapNotNull { it.externalId } + seen.filter { it.length == SPOTIFY_ID_LENGTH })
                .map { "spotify:track:${it.substringAfterLast(':')}" }
            ExtensionCalls.playlistSuggestions(extension, own.cardId, skip, SUGGEST_COUNT * 2)
        } else {
            kotlinx.coroutines.coroutineScope {
                // METH: songs that already have a Spotify id go first (no search needed).
                val (known, unknown) = songs.shuffled().partition { it.externalId != null && it.provider == Provider.EXTENSION }
                (known + unknown).take(SUGGEST_SEEDS).map { seed ->
                    async {
                        val id = seed.externalId?.takeIf { seed.provider == Provider.EXTENSION }
                            ?: ExtensionCalls.searchOne(extension, "${seed.title} ${seed.artist}", com.meth.music.extension.SearchKind.SONGS)
                                ?.songs?.firstOrNull()?.id
                            ?: return@async emptyList<ExtSong>()
                        ExtensionCalls.radio(id).take(SUGGEST_PER_SEED)
                    }
                }.awaitAll().flatten().shuffled()
            }
        }
        return picked.map { it.asTrack().asCachedOrPendingSong() }
    }

    /** [song] as a YouTube Music song: itself, or for a Spotify one its match (null when there is none). */
    private suspend fun youtubeCopy(song: Song): Song? {
        // METH: a Spotify song playing Spotify's audio is matched only here, when a YouTube
        // Music action needs its YouTube copy (a YouTube playlist, YouTube's radio).
        val direct = com.meth.music.data.sources.ExtensionPlayback.isDirect(song)
        if (!direct && !song.videoId.startsWith(SPOTIFY_PENDING_PREFIX) && !song.videoId.startsWith(SPOTIFY_MISSING_PREFIX)) return song
        val id = song.externalId ?: return null
        val match = runCatching {
            SpotifyImporter.matchTrack(SpotifyTrack(id, song.title, song.artist, song.albumName, 0, song.thumbnailUrl))
        }.getOrNull() ?: return null
        return match.copy(externalId = id, origin = Provider.EXTENSION)
    }

    /** METH: takes every one of [songs] out of Liked Songs (the picked songs' heart, when all are liked). */
    fun unlikeAll(songs: List<Song>) {
        val todo = songs.filter { it.videoId.isNotBlank() && likeStatusOf(it.videoId) == LikeStatus.LIKE }
            .distinctBy { it.videoId }
        if (todo.isEmpty()) return
        showLibraryNotice(R.string.meth_unliking_all)
        viewModelScope.launch {
            todo.forEach { song ->
                setLike(song.videoId, LikeStatus.INDIFFERENT, song, announceUndo = false)
                kotlinx.coroutines.delay(LIKE_ALL_GAP_MS)
            }
            _unlikeUndo.tryEmit(todo)
        }
    }

    /** One tap Undo for the last unlike (or batch): puts them back in Liked Songs. */
    fun restoreLiked(songs: List<Song>) {
        if (songs.isEmpty()) return
        viewModelScope.launch {
            songs.forEach { song ->
                setLike(song.videoId, LikeStatus.LIKE, song, announceUndo = false)
            }
        }
    }

    fun toggleLike(videoId: String, song: Song? = null) {
        // Starred from the notification while signed out: the player's heart
        // takes that same local star back off, rather than asking the account.
        if (OfflinePlaylists.isStreamLiked(videoId)) {
            OfflinePlaylists.toggleLike(song ?: Song(videoId, "", "", null))
            return
        }
        setLike(
            videoId,
            if (likeStatusOf(videoId) == LikeStatus.LIKE) LikeStatus.INDIFFERENT else LikeStatus.LIKE,
            song,
        )
    }

    /** As [toggleLike], for the thumb-down. */
    fun toggleDislike(videoId: String, song: Song? = null): LikeStatus? {
        // METH: "Not interested" on a Spotify song. It is always hidden here (marked, and skipped
        // when playing); YouTube Music is told about the same song there, found by name, so its
        // suggestions learn too. Spotify has no "not interested" a song can be sent to.
        if (song != null && song.provider == Provider.EXTENSION) {
            val previous = likeStatusOf(videoId)
            val next = if (previous == LikeStatus.DISLIKE) LikeStatus.INDIFFERENT else LikeStatus.DISLIKE
            LikeState.set(videoId, next)
            if (_signedIn.value) {
                viewModelScope.launch {
                    val track = SpotifyTrack(song.externalId ?: videoId, song.title, song.artist, song.albumName, 0, song.thumbnailUrl)
                    val match = runCatching { SpotifyImporter.matchTrack(track) }.getOrNull()
                    match?.videoId?.let { id -> YtMusicRepository.rate(id, next) }
                }
            }
            return previous
        }
        if (!requireSignIn()) return null
        val previous = likeStatusOf(videoId)
        setLike(
            videoId,
            if (previous == LikeStatus.DISLIKE) {
                LikeStatus.INDIFFERENT
            } else {
                LikeStatus.DISLIKE
            },
        )
        return previous
    }

    /**
     * Saves the album or playlist [browseId] to the library, or takes it out.
     *
     * Written to the screen first and rolled back if YouTube refuses, for the
     * same reason [setLike] is: it is one tap on a page the user is looking at,
     * and a control that waits on a round trip before it changes reads as a tap
     * that missed.
     *
     * A page with no [DetailPage.library] is one YouTube never offered to save
     * — a local page, an auto-playlist, a generated mix — and the UI has no
     * control on it to have been tapped, so this is a no-op rather than a guess.
     */
    fun toggleLibrary(browseId: String) {
        val page = _detailStack.value.firstOrNull { it.browseId == browseId }
        // Kilex: an extension's playlist or album is saved in the extension's own library.
        if (page?.provider == Provider.EXTENSION) {
            val ref = ExtRef.parse(browseId) ?: return
            val current = page.library ?: return
            val editor = ExtensionHost.find(ref.extensionId) ?: return
            val target = !current.saved
            setSavedOnPage(browseId, target)
            viewModelScope.launch {
                val card = ExtCard(ref.cardId, ref.kind, page.title, page.subtitle, page.thumbnailUrl)
                if (ExtensionCalls.save(editor, card, target)) {
                    showLibraryNotice(if (target) R.string.kilex_spotify_saved else R.string.kilex_spotify_removed)
                    loadExtensionLibraryAfterSave()
                } else {
                    setSavedOnPage(browseId, current.saved)
                    showLibraryNotice(R.string.kilex_spotify_failed)
                }
            }
            return
        }
        if (!requireSignIn()) return
        val current = _detailStack.value.firstOrNull { it.browseId == browseId }?.library ?: return
        val target = !current.saved
        setSavedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSaved(current.playlistId, target).isSuccess) {
                // The Library tab's Albums/Playlists shelf is now out of date.
                libraryStale = true
            } else {
                setSavedOnPage(browseId, current.saved)
            }
        }
    }

    /**
     * Subscribes to the artist page [browseId]'s channel, or unsubscribes.
     *
     * The release equivalent is [toggleLibrary], and this behaves the same way:
     * optimistic, rolled back on refusal, and a no-op on a page whose header
     * never offered a subscribe button — a signed-out response among them.
     */
    fun toggleSubscription(browseId: String) {
        // METH: an extension's artist is followed on its service, not subscribed to on YouTube.
        ExtRef.parse(browseId)?.takeIf { it.kind == CardKind.ARTIST }?.let { ref ->
            val current = _detailStack.value.firstOrNull { it.browseId == browseId }?.subscription ?: return
            val target = !current.subscribed
            setSubscribedOnPage(browseId, target)
            viewModelScope.launch {
                val extension = ExtensionHost.find(ref.extensionId)
                val card = com.meth.music.extension.ExtCard(current.channelId, CardKind.ARTIST, "")
                if (extension == null || !ExtensionCalls.follow(extension, card, target)) setSubscribedOnPage(browseId, current.subscribed)
                else libraryStale = true
            }
            return
        }
        if (!requireSignIn()) return
        val current = _detailStack.value
            .firstOrNull { it.browseId == browseId }?.subscription ?: return
        val target = !current.subscribed
        setSubscribedOnPage(browseId, target)
        viewModelScope.launch {
            if (YtMusicRepository.setSubscribed(current.channelId, target).isSuccess) {
                // The Library tab's Subscriptions shelf is now out of date.
                libraryStale = true
            } else {
                setSubscribedOnPage(browseId, current.subscribed)
            }
        }
    }

    /** As [setSavedOnPage], for the artist header's subscribe button. */
    private fun setSubscribedOnPage(browseId: String, subscribed: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val subscription = page.subscription
            if (page.browseId != browseId || subscription == null) {
                page
            } else {
                page.copy(subscription = subscription.copy(subscribed = subscribed))
            }
        }
    }

    /**
     * Restates whether a page is saved. By id rather than by index: the user may
     * have pushed or popped pages while the write was in flight.
     */
    private fun setSavedOnPage(browseId: String, saved: Boolean) {
        _detailStack.value = _detailStack.value.map { page ->
            val library = page.library
            if (page.browseId != browseId || library == null) {
                page
            } else {
                page.copy(library = library.copy(saved = saved))
            }
        }
    }

    /**
     * The open track menu's account state, or null while it is still being
     * fetched. Only one menu can be open at a time, so one slot is enough.
     */
    private val _songMenu = MutableStateFlow<SongMenu?>(null)
    val songMenu: StateFlow<SongMenu?> = _songMenu.asStateFlow()

    private var songMenuJob: Job? = null

    /** In-flight liked-library continuation sync — see [syncLikedMusic]. */
    private var likedSyncJob: Job? = null

    /**
     * Loads the account state behind an opening track menu — the library
     * tokens, and any rating the response happens to state.
     *
     * The rating is only ever taken when it *adds* something: a LIKE or a
     * DISLIKE the library couldn't have told us, such as a disliked track or
     * one liked past the tenth page of Liked Music. An INDIFFERENT is
     * discarded.
     *
     * That asymmetry is not fussiness. This lookup reads a watch queue, and a
     * watch queue routinely renders a liked track with no rating on it at all;
     * believing that silence downgraded songs sitting in Liked Music to
     * "not liked" a beat after their menu opened — the label changing under
     * the user, with no request sent and nothing removed.
     */
    fun loadSongMenu(videoId: String?) {
        songMenuJob?.cancel()
        _songMenu.value = null
        if (videoId == null || !_signedIn.value) return
        songMenuJob = viewModelScope.launch {
            val menu = YtMusicRepository.songMenu(videoId).getOrNull() ?: return@launch
            _songMenu.value = menu
            LikeState.rememberStated(videoId, menu.likeStatus)
        }
    }

    /** The account's own playlists, for the picker and the library tab. */
    private val _playlists = MutableStateFlow<List<UserPlaylist>>(emptyList())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private val _playlistsLoading = MutableStateFlow(false)
    val playlistsLoading: StateFlow<Boolean> = _playlistsLoading.asStateFlow()

    /** Re-fetched rather than cached for the session: playlists are edited here. */
    fun loadPlaylists() {
        if (!_signedIn.value || _playlistsLoading.value) return
        val identity = listenerKey()
        _playlistsLoading.value = true
        viewModelScope.launch {
            YtMusicRepository.userPlaylists().onSuccess { if (identity == listenerKey()) _playlists.value = it }
            if (identity == listenerKey()) _playlistsLoading.value = false
        }
    }

    /**
     * The library feed's Playlists shelf, rewritten by [edit].
     *
     * Every playlist edit has to do this by hand, because the library tab reads
     * `_library` and nothing else — [playlists] is the picker's list, not the
     * tab's — so a rename that only updated that list left the card on screen
     * still bearing the old name.
     *
     * Re-fetching instead is what this replaces, and it did not work: YouTube's
     * `FEmusic_liked_playlists` is eventually consistent, and a fetch fired the
     * moment an edit returns reliably answers with the state from *before* it.
     * So the edit was applied, the feed denied it, and the denial is what
     * reached the screen — the bug this exists to fix. The re-fetch still
     * happens, via [libraryStale], once the tab is next opened and the feed has
     * caught up.
     *
     * A shelf that isn't there yet is created by [edit] returning rows for it
     * (a first playlist has no shelf to add to), and one left empty is dropped —
     * see [LibraryScreen], which draws the create tile with or without a shelf.
     */
    private fun editPlaylistShelf(edit: (List<ShelfItem>) -> List<ShelfItem>) {
        val page = (_library.value as? UiState.Success)?.data ?: return
        val existing = page.shelves.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }
        val items = edit(existing?.items.orEmpty())
        if (items == existing?.items) return
        val shelves = when {
            existing == null && items.isEmpty() -> return
            // No shelf yet: this is the account's first playlist, so the feed
            // has never had one to send. Leads the page, as the feed orders it.
            existing == null ->
                listOf(HomeShelf(YtMusicRepository.PLAYLISTS_SHELF, items)) + page.shelves
            // Emptied by deleting the last playlist. Dropped rather than left as
            // a heading over nothing; the create tile is drawn either way.
            items.isEmpty() -> page.shelves.filterNot { it === existing }
            else -> page.shelves.map { if (it === existing) existing.copy(items = items) else it }
        }
        _library.value = UiState.Success(page.copy(shelves = shelves))
    }

    /**
     * Restates a playlist's name everywhere it is currently drawn: its card in
     * the library, the picker's list, and its own open page — header and top
     * bar both, which read [DetailPage.title].
     */
    private fun setPlaylistTitle(playlist: UserPlaylist, title: String) {
        _playlists.value = _playlists.value.map {
            if (it.playlistId == playlist.playlistId) it.copy(title = title) else it
        }
        editPlaylistShelf { items ->
            items.map { if (it.browseId == playlist.browseId) it.copy(title = title) else it }
        }
        _detailStack.value = _detailStack.value.map {
            if (it.browseId == playlist.browseId) it.copy(title = title) else it
        }
    }

    /**
     * Adds [song] to every playlist in [playlists] — the picker's ticked rows —
     * and reports how each went, once, when they all have.
     *
     * Not optimistic, unlike a rating: the picker closes on the tap and there is
     * nothing left of it to update, and a playlist that shows a track it turned
     * out not to have taken is worse than one that shows it a moment late. The
     * playlist's own page is the exception — see [addOne].
     *
     * YouTube itself has no objection to a duplicate row, so whether the track
     * is already there is checked here, against the playlist's open page or a
     * fresh fetch of it, and a real duplicate is never sent.
     *
     * One at a time rather than all at once: each check reads the playlist it
     * is about, and a burst of parallel edits is exactly what YouTube answers
     * with a rate limit. The duplicate check is per playlist, so a track
     * already in one of them is skipped there and still added to the rest.
     */
    fun addToPlaylists(
        playlists: List<UserPlaylist>,
        song: Song,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        val (spotify, youtube) = playlists.partition { it.provider == Provider.EXTENSION }
        if (spotify.isNotEmpty()) addToExtensionPlaylists(spotify, listOf(song), if (youtube.isEmpty()) onResult else { _, _, _ -> })
        if (youtube.isEmpty()) return
        if (!requireSignIn()) return
        viewModelScope.launch {
            val outcomes = youtube.map { addOne(it, song) }
            onResult(
                outcomes.count { it == AddOutcome.ADDED },
                outcomes.count { it == AddOutcome.ALREADY_THERE },
                outcomes.count { it == AddOutcome.FAILED },
            )
        }
    }

    /**
     * METH "Saved in": [song] taken out of each of [playlists] from Save to playlist. A YouTube
     * playlist needs the song's own row there ([rows], by playlist id: it carries the entry id);
     * Liked Songs on either side is an un-like. Each goes the same way the playlist page's own
     * Remove goes, so its open page and saved copy follow.
     */
    fun removeFromPlaylists(playlists: List<UserPlaylist>, song: Song, rows: Map<String, Song>, quiet: Boolean = false) {
        if (playlists.isEmpty()) return
        val editor = ExtensionCalls.editor()
        var done = 0
        playlists.forEach { playlist ->
            com.meth.music.ui.components.SavedIn.forget(playlist.playlistId)
            when {
                playlist.provider == Provider.EXTENSION -> {
                    if (editor == null) return@forEach
                    val ref = ExtRef(editor.id, CardKind.PLAYLIST, playlist.playlistId)
                    val row = rows[playlist.playlistId] ?: song
                    removeFromExtensionPlaylist(ref, ref.browseId, row)
                    done++
                }
                playlist.playlistId == "LM" -> {
                    setLike(song.videoId, LikeStatus.INDIFFERENT, song)
                    done++
                }
                else -> rows[playlist.playlistId]?.let { row ->
                    removeFromPlaylist(playlist.browseId, row)
                    done++
                }
            }
        }
        if (!quiet && done > 0) showLibraryNotice(R.string.meth_removed_from_playlists)
    }

    /** Adds every distinct song in [songs] to each selected playlist, serially. */
    fun addSongsToPlaylists(
        playlists: List<UserPlaylist>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit = { _, _, _ -> },
    ) {
        if (songs.isEmpty()) return onResult(0, 0, 0)
        val (spotify, youtubeOnes) = playlists.partition { it.provider == Provider.EXTENSION }
        if (spotify.isNotEmpty()) addToExtensionPlaylists(spotify, songs, if (youtubeOnes.isEmpty()) onResult else { _, _, _ -> })
        if (spotify.isNotEmpty() && youtubeOnes.isEmpty()) return
        @Suppress("NAME_SHADOWING") val playlists = youtubeOnes
        // Answered either way: the queue's picker waits on this to close.
        if (!requireSignIn() || playlists.isEmpty()) return onResult(0, 0, songs.size)
        viewModelScope.launch {
            var addedCount = 0
            var alreadyThereCount = 0
            var failedCount = 0
            // METH: Spotify songs (Spotify's audio) go in as their YouTube Music copy, found now.
            val copies = songs.distinctBy { it.videoId }.map { song ->
                if (com.meth.music.data.sources.ExtensionPlayback.isDirect(song)) youtubeCopy(song) else song
            }
            val uniqueSongs = copies.filterNotNull().distinctBy { it.videoId }
            failedCount += copies.count { it == null } * playlists.size
            playlists.forEach { playlist ->
                val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
                    ?.songs as? UiState.Success)?.data
                val known = openSongs ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
                val knownIds = known?.mapTo(HashSet()) { it.videoId }
                val missing = uniqueSongs.filterNot { it.videoId in knownIds.orEmpty() }
                alreadyThereCount += uniqueSongs.size - missing.size
                missing.chunked(50).forEach { chunk ->
                    YtMusicRepository.addToPlaylist(playlist.playlistId, chunk.map { it.videoId }).fold(
                        onSuccess = { returned ->
                            libraryStale = true
                            addedCount += chunk.size
                            chunk.forEach { song ->
                                appendToOpenPlaylist(playlist.browseId, song, returned[song.videoId])
                            }
                        },
                        onFailure = { failedCount += chunk.size },
                    )
                }
            }
            onResult(addedCount, alreadyThereCount, failedCount)
        }
    }

    private enum class AddOutcome { ADDED, ALREADY_THERE, FAILED }

    /** Kilex: [songs] into the extension's [playlists] (Spotify), each found there by title and artist. */
    private fun addToExtensionPlaylists(
        playlists: List<UserPlaylist>,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit,
    ) {
        viewModelScope.launch {
            var added = 0
            var failed = 0
            val editor = ExtensionCalls.editor()
            playlists.forEach { playlist ->
                val (took, missed) = com.meth.music.extension.KilexSpotify.addToPlaylist(playlist, songs)
                added += took.size
                failed += missed
                // The playlist shows the new songs at once, the Melo way: its open page and its
                // saved copy on the phone get them; nothing is read again.
                if (took.isNotEmpty() && editor != null) {
                    val browseId = ExtRef(editor.id, CardKind.PLAYLIST, playlist.playlistId).browseId
                    took.forEach { (song, id) -> appendToOpenPlaylist(browseId, song.copy(externalId = id), null) }
                    editSavedExtensionPage(editor, playlist.playlistId) { saved ->
                        val fresh = took.map { (song, id) -> extSongOf(song, id) }.filter { new -> saved.none { it.id == new.id } }
                        if (playlist.playlistId == com.meth.music.extension.KilexSpotify.LIKED_ID) fresh + saved else saved + fresh
                    }
                }
            }
            if (added > 0) loadExtensionLibraryAfterSave()
            onResult(added, 0, failed)
        }
    }

    /**
     * Kilex: Spotify's Liked Songs after a like or un-like there — changed on screen at once when
     * it is open, and in its saved copy on the phone, so the next open is right without a refresh.
     */
    private suspend fun syncExtensionLikedSongs(song: Song, id: String, liked: Boolean) {
        val editor = ExtensionCalls.editor() ?: return
        val likedId = com.meth.music.extension.KilexSpotify.LIKED_ID
        val browseId = ExtRef(editor.id, CardKind.PLAYLIST, likedId).browseId
        val tagged = song.copy(externalId = id)
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            when {
                page.browseId != browseId || songs == null -> page
                liked -> if (songs.any { it.videoId == song.videoId || it.externalId == id }) page
                    else page.copy(songs = UiState.Success(listOf(tagged) + songs))
                else -> page.copy(songs = UiState.Success(songs.filterNot { it.videoId == song.videoId || it.externalId == id }))
            }
        }
        editSavedExtensionPage(editor, likedId) { saved ->
            if (liked) (if (saved.any { it.id == id }) saved else listOf(extSongOf(song, id)) + saved)
            else saved.filterNot { it.id == id }
        }
    }

    /** Kilex: [song] as the extension's song [id], for its saved pages. */
    private fun extSongOf(song: Song, id: String) = ExtSong(
        id = id,
        title = song.title,
        artist = song.artist,
        album = song.albumName,
        durationMs = song.durationMillis().toInt(),
        imageUrl = song.thumbnailUrl,
    )

    /** Kilex: the saved copy of the extension's page [cardId] changed in place; nothing when there is none yet. */
    private suspend fun editSavedExtensionPage(editor: InstalledExtension, cardId: String, edit: (List<ExtSong>) -> List<ExtSong>) {
        val context = getApplication<Application>()
        val saved = ExtensionCalls.cachedPage(context, editor.id, cardId) ?: return
        ExtensionCalls.savePage(context, editor.id, cardId, saved.copy(songs = edit(saved.songs)))
    }

    /**
     * Kilex: the extension's playlist behind [browseId] when the listener made it (theirs to
     * rename, delete and take songs out of); Liked Songs too when [withLiked] (songs come out by
     * un-liking). Null for anything else.
     */
    fun extensionPlaylist(browseId: String?, withLiked: Boolean = false): UserPlaylist? {
        val ref = ExtRef.parse(browseId)?.takeIf { it.kind == CardKind.PLAYLIST } ?: return null
        val extension = ExtensionHost.find(ref.extensionId)?.takeIf { ExtensionFeature.EDIT in it.info.features } ?: return null
        val isLiked = ref.cardId == com.meth.music.extension.KilexSpotify.LIKED_ID
        if (!(isLiked && withLiked) && !com.meth.music.extension.KilexSpotify.ownsPlaylist(ref.cardId)) return null
        val page = _detailStack.value.firstOrNull { it.browseId == browseId }
        val card = (_library.value as? UiState.Success)?.data?.shelves?.flatMap { it.items }?.firstOrNull { it.browseId == browseId }
        return UserPlaylist(
            playlistId = ref.cardId,
            title = page?.title ?: card?.title.orEmpty(),
            subtitle = extension.name,
            thumbnailUrl = page?.thumbnailUrl ?: card?.thumbnailUrl,
            provider = Provider.EXTENSION,
        )
    }

    /** Kilex: [song] taken out of the extension's playlist [ref] — off the screen at once, back if refused. */
    private fun removeFromExtensionPlaylist(ref: ExtRef, browseId: String, song: Song) {
        val before = _detailStack.value.firstOrNull { it.browseId == browseId }
        _detailStack.value = _detailStack.value.map { page ->
            val songs = (page.songs as? UiState.Success)?.data
            if (page.browseId != browseId || songs == null) page
            else {
                // One copy only, as Spotify takes out one.
                val at = songs.indexOfFirst { it.videoId == song.videoId && (song.externalId == null || it.externalId == song.externalId) }
                if (at < 0) page else page.copy(songs = UiState.Success(songs.filterIndexed { index, _ -> index != at }))
            }
        }
        viewModelScope.launch {
            val id = com.meth.music.extension.KilexSpotify.removeFromPlaylist(ref.cardId, song)
            val editor = ExtensionCalls.editor()
            // Out of Liked Songs is un-liked: the heart empties everywhere too.
            if (id != null && ref.cardId == com.meth.music.extension.KilexSpotify.LIKED_ID) LikeState.set(song.videoId, LikeStatus.INDIFFERENT)
            if (id == null || editor == null) {
                if (before != null) _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(songs = before.songs) else it }
                showLibraryNotice(R.string.kilex_spotify_failed)
                return@launch
            }
            editSavedExtensionPage(editor, ref.cardId) { saved ->
                val at = saved.indexOfFirst { it.id == id }
                if (at < 0) saved else saved.filterIndexed { index, _ -> index != at }
            }
        }
    }

    /** Kilex: the extension's playlist renamed — on screen at once, back if refused. */
    private fun renameExtensionPlaylist(playlist: UserPlaylist, name: String) {
        val editor = ExtensionCalls.editor() ?: return
        val browseId = ExtRef(editor.id, CardKind.PLAYLIST, playlist.playlistId).browseId
        val old = playlist.title
        fun show(title: String) {
            retitleDetail(browseId, title)
            editPlaylistShelf { items -> items.map { if (it.browseId == browseId) it.copy(title = title) else it } }
        }
        show(name)
        viewModelScope.launch {
            if (com.meth.music.extension.KilexSpotify.renamePlaylist(playlist.playlistId, name)) {
                val context = getApplication<Application>()
                ExtensionCalls.cachedLibrary(context, editor.id)?.let { cards ->
                    ExtensionCalls.saveLibrary(context, editor.id, cards.map { if (it.id == playlist.playlistId) it.copy(title = name) else it })
                }
                ExtensionCalls.cachedPage(context, editor.id, playlist.playlistId)?.let {
                    ExtensionCalls.savePage(context, editor.id, playlist.playlistId, it.copy(title = name))
                }
            } else {
                if (old.isNotBlank()) show(old)
                showLibraryNotice(R.string.kilex_spotify_failed)
            }
        }
    }

    /** Kilex: the extension's playlist deleted — gone from the Library and its page closed at once, back if refused. */
    private fun deleteExtensionPlaylist(playlist: UserPlaylist) {
        val editor = ExtensionCalls.editor() ?: return
        val browseId = ExtRef(editor.id, CardKind.PLAYLIST, playlist.playlistId).browseId
        val shelfBefore = (_library.value as? UiState.Success)?.data?.shelves
            ?.firstOrNull { it.title == YtMusicRepository.PLAYLISTS_SHELF }?.items
        editPlaylistShelf { items -> items.filterNot { it.browseId == browseId } }
        _detailStack.value = _detailStack.value.filterNot { it.browseId == browseId }
        navigator.onDetailStackShrunk(_detailStack.value.size)
        viewModelScope.launch {
            if (com.meth.music.extension.KilexSpotify.deletePlaylist(playlist.playlistId)) {
                val context = getApplication<Application>()
                ExtensionCalls.cachedLibrary(context, editor.id)?.let { cards ->
                    ExtensionCalls.saveLibrary(context, editor.id, cards.filterNot { it.id == playlist.playlistId })
                }
                ExtensionCalls.forgetPage(context, editor.id, playlist.playlistId)
            } else {
                shelfBefore?.let { items -> editPlaylistShelf { items } }
                showLibraryNotice(R.string.kilex_spotify_failed)
            }
        }
    }

    /**
     * Kilex: a new playlist [title] on the extension's side (Spotify), holding [songs]. It shows
     * first in the Library as soon as Spotify makes it; [onDone] gets whether it did.
     */
    fun createExtensionPlaylist(title: String, songs: List<Song>, onDone: (Boolean) -> Unit = {}) {
        val editor = ExtensionCalls.editor() ?: return onDone(false)
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            val card = com.meth.music.extension.KilexSpotify.createPlaylist(getApplication(), name, songs)
            if (card == null) {
                showLibraryNotice(R.string.kilex_spotify_failed)
                onDone(false)
                return@launch
            }
            showNewExtensionPlaylist(editor, card)
            android.widget.Toast.makeText(getApplication(), getApplication<Application>().getString(R.string.kilex_spotify_playlist_made, name), android.widget.Toast.LENGTH_SHORT).show()
            onDone(true)
        }
    }

    /**
     * METH: a new playlist friends can add to, made on [onSpotify]'s service, as its own app's
     * "Collaborate" / "Invite collaborators" does. [songs] seed it (a YouTube Music Blend).
     * [onLink] gets the invitation link to share, or null when the service refused.
     */
    fun createSharedPlaylist(
        name: String,
        onSpotify: Boolean,
        songs: List<Song> = emptyList(),
        privacy: PlaylistPrivacy = PlaylistPrivacy.UNLISTED,
        onLink: (String?) -> Unit,
    ) {
        val title = name.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            if (onSpotify) {
                val editor = ExtensionCalls.editor() ?: return@launch onLink(null)
                val link = ExtensionCalls.invite(editor, com.meth.music.extension.InviteKind.SHARED_PLAYLIST, title)
                if (link != null) loadExtensionLibraryAfterSave() else showLibraryNotice(R.string.meth_failed)
                return@launch onLink(link)
            }
            if (!requireSignIn()) return@launch onLink(null)
            // Never private: a private playlist can't be opened from a link, so it can't be shared.
            val shown = if (privacy == PlaylistPrivacy.PRIVATE) PlaylistPrivacy.UNLISTED else privacy
            val made = YtMusicRepository.createPlaylist(title, shown, songs.take(50).map { it.videoId })
            val playlistId = made.getOrNull() ?: run {
                Log.w("MethShare", "create failed", made.exceptionOrNull())
                showLibraryNotice(R.string.meth_failed)
                return@launch onLink(null)
            }
            publishCreatedPlaylist(
                playlistId = playlistId,
                title = title,
                subtitle = if (songs.isEmpty()) "" else getApplication<Application>().resources.getQuantityString(R.plurals.song_count_plural, songs.size.coerceAtMost(50), songs.size.coerceAtMost(50)),
                thumbnailUrl = songs.firstOrNull()?.thumbnailUrl,
            )
            // A playlist made a moment ago is often not ready to be opened up yet; YouTube Music's
            // own app is slow to hand the link over too. Ask often (each second), so the link comes
            // the moment YouTube has it, for up to about 30 seconds before falling back.
            var invite = YtMusicRepository.collaborationInvite(playlistId)
            var attempt = 1
            while (invite.isFailure && attempt < INVITE_ATTEMPTS) {
                kotlinx.coroutines.delay(INVITE_RETRY_MS)
                invite = YtMusicRepository.collaborationInvite(playlistId)
                attempt++
            }
            // YouTube Music sometimes won't make an invitation link for an account (its own app
            // then fails too). The playlist is made and shareable all the same, so its link goes
            // out, and the notice says friends are added from YouTube Music's Invite collaborators.
            val link = invite.getOrNull() ?: run {
                Log.w("MethShare", "invite failed", invite.exceptionOrNull())
                showLibraryNotice(R.string.meth_invite_failed)
                "https://music.youtube.com/playlist?list=${playlistId.removePrefix("VL")}"
            }
            onLink(link)
        }
    }

    /**
     * METH: one of your own playlists opened to friends, and its invite link: Spotify through the
     * extension, YouTube Music by asking until the link comes (it is slow to make one). With no
     * invite from YouTube, the playlist's own link is given, as for a new one.
     */
    fun inviteToPlaylist(playlist: UserPlaylist, onLink: (String?) -> Unit) {
        showLibraryNotice(R.string.meth_working)
        viewModelScope.launch {
            if (playlist.provider == Provider.EXTENSION) {
                val editor = ExtensionCalls.editor() ?: return@launch onLink(null)
                val link = ExtensionCalls.invite(editor, com.meth.music.extension.InviteKind.EXISTING_PLAYLIST, playlist.playlistId)
                if (link == null) showLibraryNotice(R.string.meth_failed)
                return@launch onLink(link)
            }
            var invite = YtMusicRepository.collaborationInvite(playlist.playlistId)
            var attempt = 1
            while (invite.isFailure && attempt < INVITE_ATTEMPTS) {
                kotlinx.coroutines.delay(INVITE_RETRY_MS)
                invite = YtMusicRepository.collaborationInvite(playlist.playlistId)
                attempt++
            }
            onLink(invite.getOrNull() ?: run {
                showLibraryNotice(R.string.meth_invite_failed)
                "https://music.youtube.com/playlist?list=${playlist.playlistId}"
            })
        }
    }

    /** METH: a Spotify Blend invitation to share; null when Spotify refused or isn't in. */
    fun blendInvite(onLink: (String?) -> Unit) {
        val editor = ExtensionCalls.editor() ?: return onLink(null)
        viewModelScope.launch { onLink(ExtensionCalls.invite(editor, com.meth.music.extension.InviteKind.BLEND, "")) }
    }

    /** Kilex: a playlist the extension just made, first among the Library's playlists at once. */
    private fun showNewExtensionPlaylist(editor: InstalledExtension, card: ExtCard) {
        val item = ExtensionContent.card(editor.id, editor.name, card)
        editPlaylistShelf { items -> if (items.any { it.browseId == item.browseId }) items else listOf(item) + items }
    }

    /** Kilex: a short message for an account change on the extension's side. */
    private fun showLibraryNotice(id: Int) {
        android.widget.Toast.makeText(getApplication(), id, android.widget.Toast.LENGTH_SHORT).show()
    }

    /**
     * METH: several Library cards taken away at once (Edit order's Delete): your own playlists
     * deleted, saved playlists and albums taken out of the library (YouTube Music or Spotify),
     * downloaded copies taken off the phone. Off the screen at once; the library is asked again.
     */
    fun removeLibraryItems(items: List<ShelfItem>) {
        val ids = items.mapNotNullTo(HashSet()) { it.browseId }
        if (ids.isEmpty()) return
        (_library.value as? UiState.Success)?.data?.let { page ->
            _library.value = UiState.Success(page.copy(shelves = page.shelves.map { shelf -> shelf.copy(items = shelf.items.filterNot { it.browseId in ids }) }))
        }
        viewModelScope.launch {
            items.forEach { item ->
                val id = item.browseId ?: return@forEach
                runCatching {
                    val download = Downloads.recordIdOf(id)
                    val own = editablePlaylist(id)?.takeIf { id.removePrefix("VL") != YtMusicRepository.LIKED_MUSIC }
                    val ref = ExtRef.parse(id)
                    when {
                        download != null -> Downloads.deleteCollection(getApplication(), download)
                        own != null -> deletePlaylist(own)
                        ref != null -> ExtensionHost.find(ref.extensionId)?.let { editor ->
                            ExtensionCalls.save(editor, ExtCard(ref.cardId, ref.kind, item.title, item.subtitle, item.thumbnailUrl), false)
                        }
                        id.startsWith("VL") -> YtMusicRepository.setSaved(id.removePrefix("VL"), false)
                        else -> Unit
                    }
                }
            }
            libraryStale = true
            showLibraryNotice(R.string.meth_removed)
        }
    }

    // ---- METH: several Library cards at once: download them all, or like all their songs ----

    /** What one card holds: YouTube-playable songs, and (for a Spotify card) Spotify's own song ids. */
    private class CardSongs(val songs: List<Song>, val spotifyIds: List<String> = emptyList(), val extension: com.meth.music.extension.InstalledExtension? = null)

    /** Every song of [item]. A Spotify card's songs are matched to YouTube only when [match] (to download them). */
    private suspend fun songsOfCard(item: ShelfItem, match: Boolean): CardSongs? {
        val id = item.browseId ?: return null
        val ref = ExtRef.parse(id)
        if (ref != null) {
            val extension = ExtensionHost.find(ref.extensionId) ?: return null
            val page = fetchWholeExtensionPage(extension, ExtCard(ref.cardId, ref.kind, item.title, item.subtitle, item.thumbnailUrl)) ?: return null
            val songs = if (!match) emptyList() else {
                val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
                kotlinx.coroutines.coroutineScope {
                    page.songs.map { ext ->
                        async {
                            gate.withPermit {
                                val track = ext.asTrack()
                                runCatching { SpotifyImporter.matchTrack(track) }.getOrNull()?.forSpotifyRow(track)
                            }
                        }
                    }.awaitAll().filterNotNull()
                }
            }
            return CardSongs(songs, page.songs.map { it.id }, extension)
        }
        val songs = when (val local = localPageState(id)) {
            is UiState.Success -> local.data
            null -> YtMusicRepository.allSongs(id).getOrNull() ?: return null
            else -> return null
        }
        return CardSongs(songs.withArtwork(item.thumbnailUrl))
    }

    /**
     * METH: downloads every picked card whole, each under its own name and cover (so it shows
     * with the green mark), through [start]: the app's own download start, which asks for any
     * permission first. Read one after another, so the services aren't flooded.
     */
    fun downloadLibraryItems(items: List<ShelfItem>, start: (List<Song>, com.meth.music.download.DownloadTarget?) -> Unit) {
        val cards = items.filter { it.browseId != null && !it.browseId!!.startsWith("local:") }
        if (cards.isEmpty()) return
        showLibraryNotice(R.string.meth_bulk_downloading)
        viewModelScope.launch {
            var failed = 0
            cards.forEach { item ->
                val songs = runCatching { songsOfCard(item, match = true) }.getOrNull()?.songs.orEmpty()
                if (songs.isEmpty()) {
                    failed++
                    return@forEach
                }
                start(
                    songs,
                    com.meth.music.download.DownloadTarget(
                        id = item.browseId!!,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        playlist = !isAlbumCard(item),
                    ),
                )
            }
            if (failed > 0) {
                android.widget.Toast.makeText(
                    getApplication(),
                    getApplication<Application>().resources.getQuantityString(R.plurals.meth_bulk_download_failed, failed, failed),
                    android.widget.Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun isAlbumCard(item: ShelfItem): Boolean = item.browseId.orEmpty().startsWith("MPRE") ||
        ExtRef.parse(item.browseId)?.kind == CardKind.ALBUM

    /**
     * METH: likes every song of the picked cards, and says at the end how it went: how many
     * were added, how many were liked already, how many failed. Spotify cards are liked on
     * Spotify in one go; YouTube Music's one at a time with a short gap.
     */
    fun likeLibraryItems(items: List<ShelfItem>) {
        val cards = items.filter { it.browseId != null }
        if (cards.isEmpty()) return
        showLibraryNotice(R.string.meth_liking_all)
        viewModelScope.launch {
            var added = 0
            var already = 0
            var failed = 0
            val seen = HashSet<String>()
            cards.forEach { item ->
                val held = runCatching { songsOfCard(item, match = false) }.getOrNull()
                if (held == null) {
                    failed++
                    return@forEach
                }
                val extension = held.extension
                if (extension != null) {
                    val ids = held.spotifyIds.filter { seen.add("sp:$it") }
                    ids.chunked(BULK_LIKE_CHUNK).forEach { chunk ->
                        val liked = runCatching { ExtensionCalls.liked(extension, chunk) }.getOrNull().orEmpty()
                        val todo = chunk.filterIndexed { i, _ -> liked.getOrNull(i) != true }
                        already += chunk.size - todo.size
                        if (todo.isEmpty()) return@forEach
                        if (runCatching { ExtensionCalls.like(extension, todo, true) }.getOrNull() == true) added += todo.size
                        else failed += todo.size
                    }
                } else {
                    held.songs.filter { it.videoId.isNotBlank() && seen.add(it.videoId) }.forEach { song ->
                        if (likeStatusOf(song.videoId) == LikeStatus.LIKE) {
                            already++
                        } else {
                            setLike(song.videoId, LikeStatus.LIKE, song)
                            added++
                            delay(LIKE_ALL_GAP_MS)
                        }
                    }
                }
            }
            android.widget.Toast.makeText(
                getApplication(),
                getApplication<Application>().getString(R.string.meth_bulk_like_done, added, already, failed),
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    /**
     * METH: "Change cover" for one of your own Spotify playlists: the picked picture, cut square
     * and made small enough for Spotify, is sent as its new cover. Null for anything else.
     */
    fun coverSetter(playlist: UserPlaylist?): ((android.net.Uri) -> Unit)? {
        val p = playlist?.takeIf { it.provider == Provider.EXTENSION && com.meth.music.extension.KilexSpotify.ownsPlaylist(it.playlistId) } ?: return null
        return { uri ->
            showLibraryNotice(R.string.meth_working)
            viewModelScope.launch {
                val editor = ExtensionCalls.editor()
                val jpeg = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { com.meth.music.ui.library.CoverImage.base64Jpeg(getApplication(), uri) }.getOrNull()
                }
                val ok = editor != null && jpeg != null && ExtensionCalls.setPlaylistCover(editor, p.playlistId, jpeg)
                if (ok) {
                    libraryStale = true
                    showLibraryNotice(R.string.meth_cover_changed)
                    refreshDetailCover(ExtRef(editor!!.id, CardKind.PLAYLIST, p.playlistId).browseId, uri.toString())
                } else showLibraryNotice(R.string.kilex_spotify_failed)
            }
        }
    }

    /** METH: the open page and Library card of [browseId] drawn with the cover just set. */
    private fun refreshDetailCover(browseId: String, url: String) {
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(thumbnailUrl = url) else it }
        editPlaylistShelf { items -> items.map { if (it.browseId == browseId) it.copy(thumbnailUrl = url) else it } }
    }

    /** Kilex: the Library's extension playlists asked for again after a change there. */
    private fun loadExtensionLibraryAfterSave() {
        libraryStale = true
    }

    private suspend fun addOne(playlist: UserPlaylist, picked: Song): AddOutcome {
        // METH: a Spotify song (Spotify's audio) goes in as its YouTube Music copy, found now.
        val song = if (com.meth.music.data.sources.ExtensionPlayback.isDirect(picked)) youtubeCopy(picked) ?: return AddOutcome.FAILED else picked
        val openSongs = (_detailStack.value.firstOrNull { it.browseId == playlist.browseId }
            ?.songs as? UiState.Success)?.data
        val known = openSongs
            ?: YtMusicRepository.allSongs(playlist.browseId).getOrNull()
        if (known?.any { it.videoId == song.videoId } == true) return AddOutcome.ALREADY_THERE
        return YtMusicRepository.addToPlaylist(playlist.playlistId, listOf(song.videoId)).fold(
            onSuccess = { added ->
                libraryStale = true
                // The playlist's page may be open behind the picker — it is
                // reachable from a row's own menu on it — so the track goes
                // into it for the same reason [addSuggestedSong] does.
                appendToOpenPlaylist(playlist.browseId, song, added[song.videoId])
                AddOutcome.ADDED
            },
            onFailure = { AddOutcome.FAILED },
        )
    }

    /**
     * Creates a playlist, seeded with [song] when the flow started from a
     * track's menu — one request, so it can't half-succeed into an empty
     * playlist the user has to add to again.
     */
    fun createPlaylist(title: String, privacy: PlaylistPrivacy, song: Song? = null) {
        if (!requireSignIn()) return
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            YtMusicRepository.createPlaylist(
                title = name,
                privacy = privacy,
                videoIds = listOfNotNull(song?.videoId),
            ).fold(
                onSuccess = { playlistId ->
                    publishCreatedPlaylist(
                        playlistId = playlistId,
                        title = name,
                        subtitle = if (song != null) "1 song" else "",
                        thumbnailUrl = song?.thumbnailUrl,
                    )
                },
                onFailure = {},
            )
        }
    }

    /** Account-only batch create; never falls back to a different destination. */
    fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        songs: List<Song>,
        onResult: (added: Int, alreadyThere: Int, failed: Int) -> Unit,
    ) {
        if (songs.isEmpty()) {
            onResult(0, 0, 0)
            return
        }
        if (!requireSignIn()) {
            onResult(0, 0, songs.size)
            return
        }
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        val uniqueSongs = songs.distinctBy { it.videoId }
        viewModelScope.launch {
            val initial = uniqueSongs.take(50)
            val playlistId = YtMusicRepository.createPlaylist(
                title = name,
                privacy = privacy,
                videoIds = initial.map { it.videoId },
            ).getOrNull()
            if (playlistId == null) {
                onResult(0, 0, songs.size)
                return@launch
            }
            val accepted = initial.mapTo(HashSet()) { it.videoId }
            // Each later chunk has its own acknowledgement; a rejected chunk
            // cannot be counted merely because the initial create succeeded.
            uniqueSongs.drop(50).chunked(50).forEach { chunk ->
                if (YtMusicRepository.addToPlaylist(playlistId, chunk.map { it.videoId }).isSuccess) {
                    accepted.addAll(chunk.map { it.videoId })
                }
            }
            publishCreatedPlaylist(
                playlistId = playlistId,
                title = name,
                subtitle = getApplication<Application>().resources.getQuantityString(
                    R.plurals.song_count_plural, accepted.size, accepted.size,
                ),
                thumbnailUrl = uniqueSongs.firstOrNull { it.videoId in accepted }?.thumbnailUrl,
            )
            val counted = HashSet<String>()
            var added = 0
            var alreadyThere = 0
            var failed = 0
            songs.forEach { song ->
                when {
                    song.videoId !in accepted -> failed++
                    counted.add(song.videoId) -> added++
                    else -> alreadyThere++
                }
            }
            onResult(added, alreadyThere, failed)
        }
    }

    /** Publish only metadata established by an acknowledged account create. */
    private fun publishCreatedPlaylist(
        playlistId: String,
        title: String,
        subtitle: String,
        thumbnailUrl: String?,
    ) {
        // The account owns a playlist it has just created; no lookup needed.
        setPlaylistOwned("VL$playlistId", true)
        libraryStale = true
        val created = UserPlaylist(
            playlistId = playlistId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
        )
        _playlists.value = listOf(created) +
            _playlists.value.filterNot { it.playlistId == created.playlistId }
        editPlaylistShelf { items ->
            listOf(
                ShelfItem(
                    title = created.title,
                    subtitle = created.subtitle,
                    thumbnailUrl = created.thumbnailUrl,
                    videoId = null,
                    browseId = created.browseId,
                ),
            ) + items.filterNot { it.browseId == created.browseId }
        }
    }

    fun createPlaylistWithVideoIds(
        title: String,
        privacy: PlaylistPrivacy,
        videoIds: List<String>,
        songs: List<Song> = emptyList(),
        /** [savedLocally] is true when the playlist went to this device, not YouTube Music. */
        onResult: ((browseId: String?, title: String, savedLocally: Boolean) -> Unit)? = null,
    ) {
        val name = title.trim().ifBlank { text(R.string.new_playlist) }
        viewModelScope.launch {
            if (authStore.isSignedIn) {
                val initialBatch = videoIds.take(50)
                YtMusicRepository.createPlaylist(
                    title = name,
                    privacy = privacy,
                    videoIds = initialBatch,
                ).fold(
                    onSuccess = { playlistId ->
                        if (videoIds.size > 50) {
                            videoIds.drop(50).chunked(50).forEach { chunk ->
                                YtMusicRepository.addToPlaylist(playlistId, chunk)
                            }
                        }
                        setPlaylistOwned("VL$playlistId", true)
                        libraryStale = true
                        val created = UserPlaylist(
                            playlistId = playlistId,
                            title = name,
                            subtitle = "${videoIds.size} songs",
                            thumbnailUrl = null,
                        )
                        _playlists.value = listOf(created) +
                            _playlists.value.filterNot { it.playlistId == created.playlistId }
                        editPlaylistShelf { items ->
                            listOf(
                                ShelfItem(
                                    title = created.title,
                                    subtitle = created.subtitle,
                                    thumbnailUrl = created.thumbnailUrl,
                                    videoId = null,
                                    browseId = created.browseId,
                                ),
                            ) + items.filterNot { it.browseId == created.browseId }
                        }
                        onResult?.invoke(created.browseId, created.title, false)
                    },
                    onFailure = {
                        val local = com.meth.music.data.spotify.LocalPlaylistStore.savePlaylist(name, songs)
                        onResult?.invoke(local.browseId, local.title, true)
                    },
                )
            } else {
                val local = com.meth.music.data.spotify.LocalPlaylistStore.savePlaylist(name, songs)
                onResult?.invoke(local.browseId, local.title, true)
            }
        }
    }

    /**
     * Drops [song] from the playlist page it is being read on, and takes the
     * row out from under the reader rather than waiting for a re-fetch.
     */
    fun removeFromPlaylist(browseId: String, song: Song) {
        ExtRef.parse(browseId)?.let { ref -> return removeFromExtensionPlaylist(ref, browseId, song) }
        val setVideoId = song.setVideoId ?: return
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        viewModelScope.launch {
            YtMusicRepository.removeFromPlaylist(
                playlistId,
                listOf(setVideoId to song.videoId),
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        val songs = (page.songs as? UiState.Success)?.data
                        if (page.browseId != browseId || songs == null) {
                            page
                        } else {
                            page.copy(
                                songs = UiState.Success(
                                    songs.filterNot { it.setVideoId == setVideoId },
                                ),
                            )
                        }
                    }
                },
                onFailure = {},
            )
        }
    }

    /**
     * Adds one of [DetailPage.suggestedSongs] to the playlist it was suggested
     * for: out of that section, and into the track list above it.
     *
     * Both halves, because either alone is a worse answer than doing nothing.
     * Only removing it — which is what this used to do — reads as the track
     * having been discarded rather than added: it leaves the Suggested list and
     * turns up nowhere, and the playlist it was added to looks unchanged until
     * the page is closed and reopened. Only adding it would leave YouTube still
     * suggesting a track that is now in the playlist.
     *
     * The row goes in complete, per-entry id included, because
     * [YtMusicRepository.addToPlaylist] reports the one it was just filed
     * under — so "Remove from this playlist" works on it immediately rather
     * than after a re-fetch. A response that named no id still adds the row;
     * it just can't offer to take it back out yet.
     */
    fun addSuggestedSong(browseId: String, song: Song) {
        // METH: into a Spotify playlist, through the extension (a YouTube song is found there first).
        // The kept suggestions still hold this song; switching back must not offer it again.
        suggestKept.keys.removeAll { it.startsWith("$browseId|") }
        val own = editablePlaylist(browseId)
        if (own?.provider == Provider.EXTENSION) {
            // METH: in the list at once (Spotify can take a few seconds to say yes), out again if it says no.
            updateDetail(browseId) { page -> page.copy(suggestedSongs = page.suggestedSongs.filterNot { it.videoId == song.videoId }) }
            appendToOpenPlaylist(browseId, song, null)
            addToExtensionPlaylists(listOf(own), listOf(song)) { added, _, _ ->
                if (added == 0) {
                    dropRow(browseId, song)
                    updateDetail(browseId) { page -> page.copy(suggestedSongs = listOf(song) + page.suggestedSongs) }
                }
            }
            return
        }
        if (!requireSignIn()) return
        val playlistId = browseId.removePrefix("VL")
        // METH: in the list at once, as on Spotify; swapped for YouTube's own row once it is in.
        updateDetail(browseId) { page -> page.copy(suggestedSongs = page.suggestedSongs.filterNot { it.videoId == song.videoId }) }
        appendToOpenPlaylist(browseId, song, null)
        val suggested = song
        viewModelScope.launch {
            // METH: a Spotify suggestion goes into a YouTube playlist as its YouTube Music match.
            @Suppress("NAME_SHADOWING")
            val song = youtubeCopy(song)
            if (song == null) {
                dropRow(browseId, suggested)
                updateDetail(browseId) { page -> page.copy(suggestedSongs = listOf(suggested) + page.suggestedSongs) }
                return@launch
            }
            YtMusicRepository.addToPlaylist(playlistId, listOf(song.videoId)).fold(
                onSuccess = { added ->
                    dropRow(browseId, suggested)
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != browseId) {
                            page
                        } else {
                            page.copy(
                                suggestedSongs = page.suggestedSongs
                                    .filterNot { it.videoId == song.videoId || (song.externalId != null && it.externalId == song.externalId) },
                            )
                        }
                    }
                    appendToOpenPlaylist(browseId, song, added[song.videoId])
                },
                onFailure = {
                    dropRow(browseId, suggested)
                    updateDetail(browseId) { page -> page.copy(suggestedSongs = listOf(suggested) + page.suggestedSongs) }
                },
            )
        }
    }

    /**
     * Puts [song] at the end of the playlist page at [browseId], if that page
     * is open — where YouTube itself puts it, so the order survives the next
     * fetch.
     *
     * An empty playlist counts as open: it renders as an empty-state message, and the
     * first track added to one has to replace that message rather than be
     * dropped for want of a list to join. Only that message, though — any other
     * error is a page that failed to load, whose real contents are unknown, and
     * answering it with a one-track listing would be a playlist invented out of
     * a network failure. A page still loading is left alone too: the fetch in
     * flight is newer than this and will land with the addition already in it.
     */
    /**
     * METH: a song added to a playlist that was downloaded whole downloads too, and joins that
     * playlist's download record, so the offline copy stays the same as the playlist.
     */
    private fun keepDownloadedPlaylistInStep(browseId: String, song: Song) {
        val record = com.meth.music.download.Downloads.collections.value[browseId]
            ?: com.meth.music.download.Downloads.collections.value[browseId.removePrefix("VL")]
            ?: com.meth.music.download.Downloads.collections.value["VL$browseId"]
            ?: return
        if (song.videoId.isBlank()) return
        com.meth.music.download.Downloads.rememberCollection(
            com.meth.music.download.DownloadTarget(record.id, record.title, record.subtitle, record.thumbnailUrl, record.playlist),
            listOf(song),
        )
        com.meth.music.download.Downloads.enqueue(getApplication(), song, record.id)
    }

    /** METH: takes [song]'s row (put in ahead of the service's yes) off the open page at [browseId]. */
    private fun dropRow(browseId: String, song: Song) {
        updateDetail(browseId) { page ->
            val songs = (page.songs as? UiState.Success)?.data ?: return@updateDetail page
            page.copy(songs = UiState.Success(songs.filterNot { it.videoId == song.videoId && it.setVideoId == null }))
        }
    }

    private fun appendToOpenPlaylist(browseId: String, song: Song, setVideoId: String?) {
        keepDownloadedPlaylistInStep(browseId, song)
        val added = song.copy(setVideoId = setVideoId)
        _detailStack.value = _detailStack.value.map { page ->
            if (page.browseId != browseId) return@map page
            val songs = when (val state = page.songs) {
                is UiState.Success -> state.data
                is UiState.Error -> if (state.message == text(R.string.no_tracks_here)) emptyList() else return@map page
                UiState.Loading -> return@map page
            }
            // Already there — a track added twice is two real entries on
            // YouTube's side, but a duplicate row from a double tap is not
            // something the user asked for.
            if (songs.any { it.videoId == song.videoId }) return@map page
            page.copy(
                songs = UiState.Success(
                    songs + added.copy(
                        thumbnailUrl = added.thumbnailUrl ?: page.thumbnailUrl,
                    ),
                ),
            )
        }
    }

    /**
     * Renames a playlist, and says so everywhere it is named — see
     * [setPlaylistTitle]. Renaming is nearly always done from the playlist's
     * own page or its card, so there is always something on screen still
     * showing the old name.
     */
    fun renamePlaylist(playlist: UserPlaylist, title: String) {
        val name = title.trim()
        if (name.isBlank() || name == playlist.title) return
        if (playlist.provider == Provider.EXTENSION) return renameExtensionPlaylist(playlist, name)
        if (!requireSignIn()) return
        viewModelScope.launch {
            YtMusicRepository.renamePlaylist(playlist.playlistId, name).fold(
                onSuccess = {
                    setPlaylistTitle(playlist, name)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * The playlist's entries as they stand on YouTube, for the reorder page —
     * see [YtMusicRepository.playlistEntries] for why not the open page's list.
     */
    fun loadPlaylistEntries(playlist: UserPlaylist, onResult: (Result<List<Song>>) -> Unit) {
        if (!requireSignIn()) return onResult(Result.failure(IllegalStateException("signed out")))
        viewModelScope.launch {
            onResult(YtMusicRepository.playlistEntries(playlist.browseId))
        }
    }

    /**
     * Saves a new running order for [playlist], sent as the fewest moves that
     * get from [original] to [reordered], and puts the open page — if this
     * playlist's is — into that order straight away rather than after a
     * re-fetch the feed may answer with the old order.
     */
    fun reorderPlaylist(
        playlist: UserPlaylist,
        original: List<Song>,
        reordered: List<Song>,
        onResult: (Boolean) -> Unit = {},
    ) {
        if (!requireSignIn()) return onResult(false)
        viewModelScope.launch {
            YtMusicRepository.reorderPlaylist(
                playlist.playlistId,
                current = original.mapNotNull { it.setVideoId },
                target = reordered.mapNotNull { it.setVideoId },
            ).fold(
                onSuccess = {
                    libraryStale = true
                    _detailStack.value = _detailStack.value.map { page ->
                        if (page.browseId != playlist.browseId || page.songs !is UiState.Success) {
                            page
                        } else {
                            page.copy(songs = UiState.Success(reordered.withArtwork(page.thumbnailUrl)))
                        }
                    }
                    onResult(true)
                },
                onFailure = { onResult(false) },
            )
        }
    }

    fun deletePlaylist(playlist: UserPlaylist) {
        if (playlist.provider == Provider.EXTENSION) return deleteExtensionPlaylist(playlist)
        if (!requireSignIn()) return
        viewModelScope.launch {
            YtMusicRepository.deletePlaylist(playlist.playlistId).fold(
                onSuccess = {
                    _playlists.value = _playlists.value
                        .filterNot { it.playlistId == playlist.playlistId }
                    // The card in the library tab, which is the surface the
                    // deletion was almost certainly ordered from — and which the
                    // re-fetch that used to stand in for this left in place; see
                    // [editPlaylistShelf].
                    editPlaylistShelf { items ->
                        items.filterNot { it.browseId == playlist.browseId }
                    }
                    // Its page may be the one open; a deleted playlist has
                    // nothing left to show.
                    _detailStack.value = _detailStack.value
                        .filterNot { it.browseId == playlist.browseId }
                    navigator.onDetailStackShrunk(_detailStack.value.size)
                    libraryStale = true
                },
                onFailure = {},
            )
        }
    }

    /**
     * Whether [browseId] is a playlist this account can be asked to edit.
     *
     * Only ever yes for a playlist [playlistOwned] has confirmed the account
     * made. "In this account's library" is not the same thing and cannot stand
     * in for it: `FEmusic_liked_playlists` lists a playlist saved from someone
     * else in exactly the shape it lists one this account created, so a lookup
     * in [playlists] alone called a stranger's playlist editable and the menus
     * offered Rename and Delete on it — neither of which YouTube would have
     * honoured.
     *
     * Strict rather than permissive-until-proven, so that every surface gives
     * the same answer for the same playlist. The permissive version was right on
     * a playlist's own page — where the page load supplies the answer — and
     * wrong on a card until that page had been opened once, which is a menu that
     * changes its mind about what a playlist is depending on where it is held.
     */
    fun editablePlaylist(browseId: String?): UserPlaylist? {
        extensionPlaylist(browseId, withLiked = true)?.let { return it }
        if (browseId == null || _playlistOwned.value[browseId] != true) return null
        return _playlists.value.firstOrNull { it.browseId == browseId }
    }

    /**
     * Which playlists in this account's library the account actually made, by
     * browse id — see
     * [com.meth.music.data.innertube.InnertubeParser.parsePlaylistOwned].
     * An id absent from the map is one nothing has asked about yet, which is not
     * the same as a no.
     *
     * Observable, because the answer routinely arrives after whatever wanted it
     * is already on screen: a card's menu opens with nothing fetched, and the
     * rows that depend on this appear as [resolvePlaylistOwnership] answers.
     */
    private val _playlistOwned = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val playlistOwned: StateFlow<Map<String, Boolean>> = _playlistOwned.asStateFlow()

    /**
     * Finds out who made the playlist at [browseId], if it isn't already known.
     *
     * Only the playlist's own page states this, so a surface that has no page —
     * a card in the library, a search result — has to ask for one. Which is why
     * this is on demand rather than swept up front: the alternative is a request
     * per playlist every time the library loads, for a question most of them
     * will never be asked.
     *
     * Silent about anything that isn't a playlist in this account's library.
     * Nothing else can be renamed or deleted whatever the answer, so asking
     * would be a request spent to rule out what was never on offer.
     */
    fun resolvePlaylistOwnership(browseId: String?) {
        if (!_signedIn.value || browseId == null) return
        if (browseId in _playlistOwned.value || browseId in ownershipInFlight) return
        if (_playlists.value.none { it.browseId == browseId }) return
        ownershipInFlight += browseId
        viewModelScope.launch {
            YtMusicRepository.playlistOwned(browseId).onSuccess { owned ->
                if (owned != null) setPlaylistOwned(browseId, owned)
            }
            // Released either way. A failed lookup that stayed marked would
            // never be retried, leaving Rename off the user's own playlist for
            // the rest of the session over one dropped request.
            ownershipInFlight -= browseId
        }
    }

    /** Guards against a second lookup while the first is still out. */
    private val ownershipInFlight = mutableSetOf<String>()

    private fun setPlaylistOwned(browseId: String, owned: Boolean) {
        _playlistOwned.value = _playlistOwned.value + (browseId to owned)
    }


    /**
     * Guards every account write. All of them are signed-in-only, and the UI
     * hides them for guests — this is the backstop for a session that expired
     * between the menu opening and the tap.
     */
    private fun requireSignIn(): Boolean = _signedIn.value

    /**
     * Whether the library needs re-fetching. Set by every write above and
     * acted on when the tab is next opened, for the same reason [homeStale]
     * exists: rearranging a page under whoever is reading it is worse than
     * showing it a moment out of date.
     */
    private var libraryStale = false

    /** Call when the library tab becomes visible. */
    fun onLibraryShown() {
        loadPlaylists()
        if (!libraryStale) return
        libraryStale = false
        if (_library.value is UiState.Success) refresh(Feed.LIBRARY)
    }

    init {
        startSearchPipeline()
        startSuggestPipeline()
        startExtensionSuggestPipeline()
        startTypeaheadMediaPipeline()
        loadHome()
        viewModelScope.launch { _forgotten.value = loadForgotten() }
        viewModelScope.launch {
            AppSettings.gigCity.collectLatest { city ->
                _nearYou.value = loadNearYou(city)
            }
        }
        // Explore waits for its tab (see [onExploreShown]): its category list
        // and the dozen-odd artwork browses after it went out at launch with
        // Home's own requests, to the same host, for a page not yet opened.
        if (_signedIn.value) {
            loadLibrary()
            loadAccount()
            loadPlaylists()
        } else if (extensionLibraries()) {
            // Kilex: a listener with only an extension's account still has a library.
            loadLibrary()
        }
        viewModelScope.launch {
            // Kilex: choosing what Home shows loads the feeds it now needs. An extension coming
            // or going only reloads extension rows — YouTube Music's Home is never fetched again
            // for it.
            var before = Hub.get().homeProviders()
            combine(AppSettings.sourceSettings, extensionsServing(ExtensionFeature.HOME)) { _, _ -> Hub.get().homeProviders() }
                .distinctUntilChanged()
                .drop(1)
                .collect { providers ->
                    val youtubeChanged = (Provider.YOUTUBE_MUSIC in providers) != (Provider.YOUTUBE_MUSIC in before)
                    before = providers
                    if (youtubeChanged) loadHome() else loadExtensionHome(providers, keepShown = true)
                }
        }
        viewModelScope.launch {
            // METH: saved mixes get their daily new songs, a while after the app opens and once
            // the account's Library (for the liked songs) is in.
            val library = _library.first { it is UiState.Success } as UiState.Success
            delay(LIVING_MIX_DELAY_MS)
            if (_signedIn.value) com.meth.music.dj.LivingMixes.refreshDue(library.data.likedSongs)
        }
        viewModelScope.launch {
            // METH: the Library read again once an extension's library is ready. At start Spotify
            // can finish loading after the Library was first read; that Library then had no
            // Spotify part and no Both / YouTube Music / Spotify switch until it was opened again.
            extensionsServing(ExtensionFeature.LIBRARY).drop(1).collect { ids ->
                if (ids.isNotEmpty()) loadLibrary()
            }
        }
        viewModelScope.launch {
            // Kilex: the extensions' moods, read again when one comes or goes.
            extensionsServing(ExtensionFeature.MOODS).collect { ids ->
                // METH: not wiped when the extension drops for a moment; only read again when it is back.
                if (ids.isNotEmpty()) loadExtensionMoods()
            }
        }
        viewModelScope.launch {
            // Kilex: a mood chosen before Spotify's moods came in (YouTube Music's Workout
            // alone) opens again as the shared one once they do, so both services fill it.
            homeMoods.collect { moods ->
                val chosen = _selectedMood.value ?: return@collect
                val now = moods.firstOrNull { MoodMerge.key(it.title) == MoodMerge.key(chosen.title) } ?: return@collect
                if (now != chosen) selectMood(now)
            }
        }
        viewModelScope.launch {
            // Kilex: an extension's account connected or signed out: the library is read again
            // quietly, with the cards on screen kept until the new ones are in.
            extensionsServing(ExtensionFeature.LIBRARY)
                .drop(1)
                .collect {
                    when {
                        _signedIn.value || extensionLibraries() -> viewModelScope.launch { fetchLibrary(listenerKey()) }
                        else -> _library.value = UiState.Loading
                    }
                }
        }
        // Resume or roll back an account switch that died mid-flight.
        recoverPendingAccountTransition()
        viewModelScope.launch {
            // drop(1): the current value is just the count so far, not a play.
            PlaybackTracker.registeredPlays.drop(1).collect { homeStale = true }
        }
        viewModelScope.launch {
            BoundedContextRequests.snapshot.collect { snapshot ->
                snapshot?.let(::applyBoundedContextSnapshot)
            }
        }
        viewModelScope.launch {
            AppSettings.filterNonMusicAudio.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == "local:all" }) {
                    reloadLocalDetail("local:all")
                }
            }
        }
        viewModelScope.launch {
            // Emptied from Settings while the folder sits open underneath.
            AudioCache.contentsChanged.drop(1).collect {
                if (_detailStack.value.any { page -> page.browseId == CACHE_FOLDER_BROWSE_ID }) {
                    reloadLocalDetail(CACHE_FOLDER_BROWSE_ID)
                }
            }
        }
        viewModelScope.launch {
            AppSettings.webdavUrl.drop(1).collect {
                reloadRemoteDetail(com.meth.music.data.webdav.WebDavConfig.BROWSE_ID)
            }
        }
        viewModelScope.launch {
            combine(
                AppSettings.smbHost,
                AppSettings.smbShare,
                AppSettings.smbBasePath,
                AppSettings.smbUsername,
                AppSettings.smbPassword,
            ) { fields -> fields.toList() }
                .drop(1)
                .debounce(300)
                .collect { reloadRemoteDetail(com.meth.music.data.smb.SmbConfig.BROWSE_ID) }
        }
        viewModelScope.launch {
            // A leftover APK only means "Install Now" for the session that
            // downloaded it — see AppUpdateChecker.clearCache.
            AppUpdateChecker.clearCache(getApplication())
            AppUpdateChecker.check()
        }
        // METH: extensions update themselves once a day, a little after start.
        viewModelScope.launch { announceExtensionUpdates(com.meth.music.extension.ExtensionUpdater.check(getApplication())) }
    }

    /**
     * Whether a play has been registered since the home feed was last fetched.
     *
     * The feed leads with listening history, so it's out of date the moment a
     * track starts — but re-fetching there would rearrange the page under
     * whoever is reading it, and the tab is usually in the background anyway.
     * It's re-fetched when the tab is next opened instead.
     */
    private var homeStale = false

    /**
     * METH: checks the release page on resume so a release or APK asset replaced
     * while METH stayed open is still noticed and announced.
     */
    fun checkForUpdate() {
        viewModelScope.launch { AppUpdateChecker.check() }
    }

    /** Call when the home tab becomes visible. */
    fun onHomeShown() {
        if (!homeStale) return
        homeStale = false
        // A first load already in flight will pick the new play up by itself.
        if (_home.value is UiState.Success) refreshHomeRecents()
    }

    /**
     * Re-fetches only the Recents shelf, swapping it in place. The rest of
     * Home stays exactly as it was, so a shelf someone was eyeing doesn't
     * vanish because a track started playing.
     */
    private fun refreshHomeRecents() {
        if (!_signedIn.value) return
        val identity = listenerKey()
        val generation = homeLoadGeneration.get()
        viewModelScope.launch {
            YtMusicRepository.homeRecentlyPlayed().onSuccess { shelf ->
                // A full load that started meanwhile fetches Recents itself.
                if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                shelf?.let { publishHomeShelves(listOf(it), prepend = true) }
            }
        }
    }

    private fun loadAccount() {
        val identity = listenerKey()
        viewModelScope.launch {
            val account = YtMusicRepository.account().getOrNull()
            if (identity != listenerKey()) return@launch
            _account.value = account
            // A channel picked in the in-app browser arrives as ids and nothing
            // else — the page's `ytcfg` never says what the channel is called.
            // The account menu, asked *as* that channel, answers with its name,
            // which is what the settings row needs to show.
            if (account != null && _selectedChannelKey.value != null) {
                _selectedChannelName.value = account.name
                val accountId = _activeAccountId.value
                val profileId = _activeProfileId.value
                val session = accountId?.let { id -> authStore.sessions.firstOrNull { it.accountId == id } }
                val updated = session?.let { saved -> saved.copy(
                    name = account.name, email = account.email,
                    profiles = saved.profiles.map { profile ->
                        if (profile.profileId == profileId) profile.copy(
                            name = account.name, handle = account.email, avatar = account.thumbnailUrl,
                        ) else profile
                    },
                ) }
                if (updated != null) {
                    authStore.upsertSession(updated, activate = false)
                    _googleAccounts.value = authStore.sessions
                }
            }
        }
    }

    /**
     * A feed that can be pulled down to refresh. Tracked per feed rather than
     * as one flag: a pull on Library while Home is still refreshing in the
     * background shouldn't leave the wrong tab showing a loader.
     */
    enum class Feed { HOME, EXPLORE, LIBRARY, MIXES }

    private val _refreshing = MutableStateFlow(emptySet<Feed>())
    val refreshing: StateFlow<Set<Feed>> = _refreshing.asStateFlow()

    /**
     * Re-fetches [feed] in place. Unlike the `load*` entry points this leaves
     * the current content on screen rather than dropping back to the loading
     * state — a refresh that swapped the page for a spinner would be a worse
     * experience than the stale content it replaces.
     */
    private val REFRESH_SPINNER_LIMIT_MS = 20_000L

    fun refresh(feed: Feed) {
        if (feed in _refreshing.value) return
        if ((feed == Feed.LIBRARY || feed == Feed.MIXES) && !_signedIn.value) return
        val identity = listenerKey()
        _refreshing.value = _refreshing.value + feed
        viewModelScope.launch {
            // METH: the spinner always stops: on an error, and after a time limit on a slow network.
            try {
                withTimeoutOrNull(REFRESH_SPINNER_LIMIT_MS) {
                    when (feed) {
                        Feed.HOME -> refreshHome(identity)
                        Feed.EXPLORE -> fetchExplore()
                        Feed.LIBRARY -> fetchLibrary(identity)
                        Feed.MIXES -> fetchMixes(identity)
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                com.meth.music.data.TrackLog.w("Kilex", "refresh of $feed failed: ${e.message}")
            } finally {
                _refreshing.value = _refreshing.value - feed
            }
        }
    }

    fun loadExplore() {
        exploreRequested = true
        _explore.value = UiState.Loading
        viewModelScope.launch { fetchExplore() }
    }

    private var exploreRequested = false

    /** Call when the Explore tab becomes visible; loads it the first time. */
    fun onExploreShown() {
        if (!exploreRequested) loadExplore()
    }

    /** Whose mixes are on screen, so an account switch loads the new listener's. */
    private var mixesRequestedFor: String? = null
    private var mixesRequested = false

    fun loadMixes() {
        mixesRequested = true
        val identity = listenerKey()
        mixesRequestedFor = identity
        _mixes.value = UiState.Loading
        viewModelScope.launch { fetchMixes(identity) }
    }

    /**
     * Call when the mixes page becomes visible, and again whenever the account
     * may have changed; loads only the first time, or for a different listener.
     */
    fun onMixesShown() {
        if (!_signedIn.value) return
        if (!mixesRequested || mixesRequestedFor != listenerKey()) loadMixes()
    }

    private suspend fun fetchMixes(identity: String?) {
        val state: UiState<List<KeyedMix>> = YtMusicRepository.mixedForYouKeyed().fold(
            onSuccess = { UiState.Success(it) },
            onFailure = { UiState.Error(it.friendly()) },
        )
        // A switch while this was in flight has already asked for the new
        // listener's; this answer is for someone who is no longer here.
        if (identity == listenerKey()) _mixes.value = state
    }

    private suspend fun fetchExplore() {
        val state = YtMusicRepository.moodAndGenres().fold(
            onSuccess = { sections ->
                if (sections.isEmpty()) {
                    UiState.Error(text(R.string.nothing_to_explore))
                } else {
                    UiState.Success(sections)
                }
            },
            onFailure = { UiState.Error(it.friendly()) },
        )
        _explore.value = state
        (state as? UiState.Success)?.data?.let(::loadMoodGenreArtwork)
    }

    /**
     * Category buttons do not carry thumbnails themselves. Resolve a small
     * number at a time from the shelves they open, so the grid gains real art
     * without saturating the browse client or delaying the category list.
     */
    private fun loadMoodGenreArtwork(sections: List<MoodGenreSection>) {
        viewModelScope.launch {
            val limiter = Semaphore(4)
            coroutineScope {
                sections.flatMap(MoodGenreSection::items).forEach { item ->
                    launch {
                        val artwork = limiter.withPermit {
                            YtMusicRepository.moodGenreArtwork(item.browseId, item.params).getOrNull()
                        } ?: return@launch
                        val current = (_explore.value as? UiState.Success)?.data ?: return@launch
                        _explore.value = UiState.Success(current.map { section ->
                            section.copy(items = section.items.map { currentItem ->
                                if (currentItem.browseId == item.browseId && currentItem.params == item.params) {
                                    currentItem.copy(thumbnailUrl = artwork)
                                } else {
                                    currentItem
                                }
                            })
                        })
                    }
                }
            }
        }
    }

    fun openMoodGenre(item: MoodGenre) {
        _selectedMoodGenre.value = item
        _moodGenreShelves.value = UiState.Loading
        if (item.browseId.startsWith(EXTENSION_GENRE_PREFIX)) {
            val (extensionId, moodId) = item.browseId.removePrefix(EXTENSION_GENRE_PREFIX).split(EXTENSION_GENRE_SPLIT, limit = 2)
                .let { it.first() to it.getOrElse(1) { "" } }
            viewModelScope.launch {
                val extension = ExtensionHost.find(extensionId)
                val rows = extension?.let { ExtensionCalls.mood(it, moodId) }.orEmpty()
                _moodGenreShelves.value = if (extension == null || rows.isEmpty()) {
                    UiState.Error(text(R.string.nothing_to_explore))
                } else {
                    UiState.Success(rows.map { ExtensionContent.row(extension.id, extension.name, it) })
                }
            }
            return
        }
        viewModelScope.launch {
            _moodGenreShelves.value = YtMusicRepository.moodGenreShelves(item.browseId, item.params).fold(
                onSuccess = { shelves ->
                    if (shelves.isEmpty()) UiState.Error(text(R.string.nothing_to_explore))
                    else UiState.Success(shelves)
                },
                onFailure = { UiState.Error(it.friendly()) },
            )
        }
    }

    fun closeMoodGenre(): Boolean {
        if (_selectedMoodGenre.value == null) return false
        _selectedMoodGenre.value = null
        return true
    }

    /** Tapping a tab should leave any pushed page behind. */
    fun clearDetail() {
        if (_detailStack.value.isNotEmpty()) _detailStack.value = emptyList()
        navigator.onDetailStackShrunk(0)
    }

    fun loadHome() {
        val identity = listenerKey()
        val generation = homeLoadGeneration.incrementAndGet()
        // Kilex: the same listener's Home stays on screen while it is loaded again, and the
        // fresh rows take the old ones' places when they come — no blank page, no rows that
        // vanish and come back, no Speed dial jumping about.
        val keep = (_home.value as? UiState.Success)?.data.orEmpty().takeIf { identity == homeShownIdentity && it.isNotEmpty() }
        homeShownIdentity = identity
        _home.value = if (keep != null) UiState.Success(keep) else UiState.Loading
        homeContinuation = null
        homeSeenTitles.clear()
        dropHomePage()
        if (keep == null) {
            selectMood(null)
            quickPicksJob?.cancel()
            _quickPicks.value = null
        }
        _homeRecentlyPlayedLoading.value = _signedIn.value
        // Kilex: the extensions' Home loads alongside; YouTube Music's only when Home shows it.
        val providers = Hub.get().homeProviders()
        loadExtensionHome(providers, keepShown = false)
        if (Provider.YOUTUBE_MUSIC !in providers) {
            _homeRecentlyPlayedLoading.value = false
            _homePendingShelves.value = 0
            _home.value = UiState.Success(emptyList())
            return
        }
        // The core feed plus one browse per supplement. Recently played is left
        // out: it has its own skeleton at the head of the page rather than the
        // one at the tail.
        _homePendingShelves.value = 1 + YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.size
        loadTopPicks(identity, rebuild = false)
        val app = getApplication<Application>()
        homeFromDisk = keep.orEmpty()
        viewModelScope.launch {
            // Kilex: last time's Home at once, while the fresh one loads; it gives way when that comes.
            launch {
                val saved = HomeDisk.read(app, identity) ?: return@launch
                if (!isCurrentHomeLoad(identity, generation) || _home.value !is UiState.Loading) return@launch
                homeFromDisk = saved.shelves
                if (_homeMoods.value.isEmpty()) publishHomeMoods(saved)
                _home.value = UiState.Success(saved.shelves)
            }
            launch {
                try {
                    YtMusicRepository.home()
                        .onSuccess { feed ->
                            if (!isCurrentHomeLoad(identity, generation)) return@onSuccess
                            launch { HomeDisk.write(app, identity, feed) }
                            homeContinuation = feed.continuation
                            publishHomeMoods(feed)
                            if (homeFromDisk.isNotEmpty()) {
                                // The fresh rows go where the old ones were, in one change.
                                val stale = homeFromDisk
                                homeFromDisk = emptyList()
                                val shown = (_home.value as? UiState.Success)?.data.orEmpty()
                                    .filterNot { shelf -> stale.any { it === shelf } }
                                val (recent, rest) = shown.partition { it.title == YtMusicRepository.RECENT_TITLE }
                                rest.forEach { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                                recent.forEach { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                                val core = feed.shelves.withoutRepeatsOf(recent + rest)
                                    .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                                _home.value = UiState.Success(recent + core + rest)
                            } else {
                                publishHomeShelves(feed.shelves)
                            }
                            // Signed out there are no Recents to start from: Home's own songs are.
                            if (!_signedIn.value) loadQuickPicks(feed.shelves, identity)
                        }
                        .onFailure { failure ->
                            if (isCurrentHomeLoad(identity, generation) && _home.value !is UiState.Success) {
                                _home.value = UiState.Error(failure.friendly())
                            }
                        }
                } finally {
                    homeShelfRequestSettled(identity, generation)
                }
            }
            if (_signedIn.value) {
                launch {
                    YtMusicRepository.homeRecentlyPlayed()
                        .onSuccess { shelf ->
                            if (isCurrentHomeLoad(identity, generation)) {
                                _homeRecentlyPlayedLoading.value = false
                                shelf?.let {
                                    publishHomeShelves(listOf(it), prepend = true)
                                    loadQuickPicks((_home.value as? UiState.Success)?.data ?: listOf(it), identity)
                                }
                            }
                        }
                        .onFailure {
                            if (isCurrentHomeLoad(identity, generation)) _homeRecentlyPlayedLoading.value = false
                        }
                }
            }
            YtMusicRepository.HOME_SUPPLEMENT_BROWSE_IDS.forEach { browseId ->
                launch {
                    try {
                        YtMusicRepository.homeSupplement(browseId).onSuccess { shelves ->
                            if (isCurrentHomeLoad(identity, generation)) publishHomeShelves(shelves)
                        }
                    } finally {
                        homeShelfRequestSettled(identity, generation)
                    }
                }
            }
        }
    }

    /**
     * Puts the Top Picks row on screen. A row lasts one hour of the clock —
     * 3:00 to 4:00, not sixty minutes from whenever it was first built — and
     * the first open in a new hour builds the next one. Until that's ready the
     * last row stays up, so Home never waits on it; within the hour an open
     * makes no requests for it at all. [rebuild] builds one regardless.
     */
    private fun loadTopPicks(identity: String?, rebuild: Boolean) {
        topPicksJob?.cancel()
        val file = File(getApplication<Application>().filesDir, TOP_PICKS_FILE)
        val slot = topPicksSlot()
        topPicksJob = viewModelScope.launch {
            val stored = withContext(Dispatchers.IO) {
                runCatching { file.takeIf { it.exists() }?.readText() }.getOrNull()?.let(TopPicks::decode)
            }?.takeIf { it.listener == identity && it.picks.isNotEmpty() }
            stored?.let { AppleArtistPhotos.seed(it.photos) }
            if (stored != null) {
                _topPicks.value = stored.picks
                topPicksSlotShown = stored.day
            } else if (!rebuild) {
                _topPicks.value = null
            }
            if (!rebuild && stored?.day == slot) {
                _topPicksLoading.value = false
                return@launch
            }
            _topPicksLoading.value = _topPicks.value == null
            val picks = buildTopPicks()?.takeIf { it.isNotEmpty() }
            if (identity != listenerKey()) return@launch
            _topPicksLoading.value = false
            if (picks == null) {
                if (_topPicks.value == null) _topPicks.value = emptyList()
                return@launch
            }
            _topPicks.value = picks
            topPicksSlotShown = slot
            withContext(Dispatchers.IO) {
                runCatching {
                    file.writeText(TopPicks.encode(TopPicks.Stored(identity, slot, picks, AppleArtistPhotos.snapshot())))
                }
            }
        }
    }

    /** The hour the row on screen was built in, e.g. `2026-10-21T15`. */
    private var topPicksSlotShown: String? = null

    /**
     * Called when the app comes back to the foreground: if the clock has
     * crossed into a new hour since the row on screen was built, build the
     * next one. A no-op otherwise, and while one is building.
     */
    fun refreshTopPicksIfStale() {
        if (topPicksJob?.isActive == true) return
        if (topPicksSlotShown == null || topPicksSlotShown == topPicksSlot()) return
        loadTopPicks(listenerKey(), rebuild = false)
    }

    /** Which hour of the clock [now] falls in: the date and the hour, 00 to 23. */
    private fun topPicksSlot(now: LocalDateTime = LocalDateTime.now()): String =
        "${now.toLocalDate()}T%02d".format(now.hour)

    private suspend fun buildTopPicks(): List<TopPick>? {
        // Home's first page may already hold the account's mixes; give it a
        // moment to land so the builder reads them off it instead of asking.
        val shelves = withTimeoutOrNull(8_000L) { _home.first { it !is UiState.Loading } }
            .let { (it as? UiState.Success)?.data.orEmpty() }
        return try {
            TopPicks.build(shelves, localTaste())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("METH", "topPicks failed: ${e.message}")
            null
        }
    }

    /** This app's own Replay chart for the month — Top Picks' second opinion, and all it has signed out. */
    private suspend fun localTaste(): TopPicks.LocalTaste {
        val month = runCatching { ListeningStats.summary(ReplayPeriod.THIS_MONTH) }.getOrNull()
            ?: return TopPicks.LocalTaste()
        return TopPicks.LocalTaste(
            artists = month.artists.take(10).map { ArtistRef(name = it.title, browseId = it.browseId) },
            songs = month.songs.take(5).map { it.song },
            genres = month.genres.take(3).map { it.title },
        )
    }

    /**
     * One of the parallel first-page requests has finished. Ignored once a newer
     * load has taken over, which has already reset the count for its own fan-out.
     */
    private fun homeShelfRequestSettled(identity: String?, generation: Long) {
        if (!isCurrentHomeLoad(identity, generation)) return
        _homePendingShelves.value = (_homePendingShelves.value - 1).coerceAtLeast(0)
    }

    private fun isCurrentHomeLoad(identity: String?, generation: Long) =
        identity == listenerKey() && generation == homeLoadGeneration.get()

    private fun publishHomeShelves(shelves: List<HomeShelf>, prepend: Boolean = false) {
        val existing = (_home.value as? UiState.Success)?.data.orEmpty()
        // Kilex: while last time's rows are shown, a fresh row takes the place of its old one.
        if (!prepend && homeFromDisk.isNotEmpty()) {
            val list = existing.toMutableList()
            shelves.forEach { fresh ->
                val at = list.indexOfFirst { old -> old.title.equals(fresh.title, ignoreCase = true) && homeFromDisk.any { it === old } }
                if (at >= 0) {
                    val old = list[at]
                    homeFromDisk = homeFromDisk.filterNot { it === old }
                    list[at] = fresh
                    homeSeenTitles.add(fresh.title.lowercase(Locale.ROOT))
                } else if (homeSeenTitles.add(fresh.title.lowercase(Locale.ROOT))) {
                    list += fresh
                }
            }
            _home.value = UiState.Success(list)
            return
        }
        if (prepend) {
            // YouTube's core home can also contain a stale "Recently played"
            // shelf. The dedicated history endpoint wins and replaces it.
            val replacing = shelves.map { it.title.lowercase(Locale.ROOT) }.toSet()
            homeSeenTitles.addAll(replacing)
            _home.value = UiState.Success(shelves + existing.filterNot {
                it.title.lowercase(Locale.ROOT) in replacing
            })
            return
        }
        val added = shelves.withoutRepeatsOf(existing)
            .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
        if (added.isNotEmpty()) _home.value = UiState.Success(existing + added)
    }

    /**
     * Kilex: the extensions' Home rows, when Home shows them.
     *
     * Fast first: the rows each extension gave last time come straight off the disk, then fresh
     * ones replace them when every extension has answered (each within its own time limit).
     * [keepShown]: a refresh, so the rows on screen stay until the new ones are in, and stay if
     * they never come.
     */
    private fun loadExtensionHome(providers: List<Provider>, keepShown: Boolean, attempt: Int = 0) {
        extensionHomeJob?.cancel()
        val serving = ExtensionHost.serving(ExtensionFeature.HOME)
        if (Provider.EXTENSION !in providers || serving.isEmpty()) {
            _extensionHome.value = UiState.Success(emptyList())
            return
        }
        val context = getApplication<Application>()
        val identity = listenerKey()
        extensionHomeJob = viewModelScope.launch {
            fun rowsOf(rows: Map<String, List<com.meth.music.extension.ExtRow>>) = serving.flatMap { extension ->
                rows[extension.id].orEmpty().map { ExtensionContent.row(extension.id, extension.name, it) }
            }
            val shown = (_extensionHome.value as? UiState.Success)?.data.orEmpty()
            val saved = serving.associate { it.id to ExtensionCalls.cachedHome(context, it.id) }
            if (!keepShown || shown.isEmpty()) {
                val cached = rowsOf(saved)
                _extensionHome.value = if (cached.isNotEmpty()) UiState.Success(cached) else UiState.Loading
            }
            val fresh = ExtensionCalls.home().mapKeys { it.key.id }
            if (identity != listenerKey()) return@launch
            // Kilex: right after the app opens the extension may still be starting (its code
            // loading, its sign-in being read), and its first answer can run out of time. Ask
            // again a little later rather than leave Home without it until a pull to refresh.
            if (fresh.values.all { it.isEmpty() } && attempt < EXTENSION_RETRIES) {
                val shownNow = (_extensionHome.value as? UiState.Success)?.data.orEmpty()
                if (shownNow.isEmpty()) {
                    val cached = rowsOf(saved)
                    if (cached.isNotEmpty()) _extensionHome.value = UiState.Success(cached)
                }
                delay(EXTENSION_RETRY_MS * (attempt + 1))
                loadExtensionHome(Hub.get().homeProviders(), keepShown = true, attempt = attempt + 1)
                return@launch
            }
            fresh.forEach { (id, rows) -> ExtensionCalls.saveHome(context, id, rows) }
            // METH: the extension answers now, so its moods can be had too: Home's chips get
            // their Spotify marks without a reload when the first ask came too early.
            // The saved moods are only what shows while the app opens; Spotify's own fresh ones
            // replace them once per run and after 6 hours, so new moods it offers still come.
            if (fresh.values.any { it.isNotEmpty() } && moodsStale()) loadExtensionMoods()
            val rows = rowsOf(saved + fresh)
            val current = (_extensionHome.value as? UiState.Success)?.data.orEmpty()
            _extensionHome.value = when {
                rows.isNotEmpty() -> UiState.Success(rows)
                current.isNotEmpty() -> UiState.Success(current)
                else -> UiState.Error(text(R.string.kilex_extension_home_failed))
            }
        }
    }

    /** Kilex: [ExtensionHost]'s connected extensions for [feature], by id: changes only when one comes or goes. */
    private fun extensionsServing(feature: ExtensionFeature) =
        ExtensionHost.extensions.map { list -> list.filter { it.connected && it.has(feature) }.map { it.id } }.distinctUntilChanged()

    /** Kilex: whether any connected extension fills the Library. */
    private fun extensionLibraries(): Boolean = ExtensionHost.serving(ExtensionFeature.LIBRARY).isNotEmpty()

    /**
     * Kilex: one Home from the services in [providers]. It shows as soon as any of them has
     * rows; it only waits, or fails, when none has.
     */
    private fun mixHome(
        youtube: UiState<List<HomeShelf>>,
        extensions: UiState<List<HomeShelf>>,
        providers: List<Provider>,
    ): UiState<List<HomeShelf>> {
        val states = mapOf(Provider.YOUTUBE_MUSIC to youtube, Provider.EXTENSION to extensions)
        val mixed = HomeMix.mix(states.mapValues { (it.value as? UiState.Success)?.data }, providers)
        val wanted = providers.mapNotNull { states[it] }
        return when {
            mixed.isNotEmpty() -> UiState.Success(mixed)
            wanted.any { it is UiState.Loading } -> UiState.Loading
            else -> wanted.firstOrNull { it is UiState.Error } ?: UiState.Success(emptyList())
        }
    }

    /** Kilex: Customise Home's changes, saved as they're made. */
    fun setHomeLayout(layout: HomeLayout) = AppSettings.setHomeLayout(layout)

    /**
     * Kilex: an extension's song card was tapped. Its saved match plays at once; otherwise the
     * extension is asked for the full song and it is matched on YouTube Music first. Null when
     * it has no YouTube Music version.
     */
    suspend fun resolveExtensionSong(item: ShelfItem): Song? {
        val ref = ExtRef.parse(item.browseId ?: return null)?.takeIf { it.kind == CardKind.SONG } ?: return null
        val card = ExtSong(id = ref.cardId, title = item.title, artist = item.subtitle, imageUrl = item.thumbnailUrl).asTrack()
        when (val saved = SpotifyMatchCache.lookup(card.id)) {
            is SpotifyMatchCache.Lookup.Found -> return saved.song.forSpotifyRow(card)
            SpotifyMatchCache.Lookup.Missing -> return null
            SpotifyMatchCache.Lookup.Unknown -> Unit
        }
        // The card has a title and artists but no length; the full song matches better.
        val full = ExtensionHost.find(ref.extensionId)?.let { ExtensionCalls.song(it, ref.cardId) }?.asTrack() ?: card
        val match = runCatching { SpotifyImporter.matchTrack(full) }.getOrNull()?.forSpotifyRow(full)
        // METH: which YouTube copy a Spotify song became, for Copy log.
        com.meth.music.data.TrackLog.i(
            "Kilex",
            "Spotify \"${full.title}\" (${ref.cardId}, ${full.durationMs / 1000}s) -> " +
                (match?.let { "${it.videoId} \"${it.title}\" ${it.durationText ?: "?"}${if (it.isVideo) " video" else ""}" } ?: "no match"),
            about = match?.videoId,
        )
        return match
    }

    /**
     * METH: [resolveExtensionSong], and when YouTube Music has no copy, the song played from the
     * extension's own audio (when "Play songs YouTube doesn't have" is on); null leaves it to Spotify.
     */
    suspend fun playableExtensionSong(item: ShelfItem): Song? {
        val ref = ExtRef.parse(item.browseId ?: return null)?.takeIf { it.kind == CardKind.SONG } ?: return null
        // METH: Spotify's song plays Spotify's audio at once: no YouTube Music search first.
        if (com.meth.music.data.sources.ExtensionPlayback.playsDirect()) {
            com.meth.music.data.sources.ExtensionPlayback.prepare(ref.cardId)
            val card = Song(
                videoId = SPOTIFY_MISSING_PREFIX + ref.cardId,
                title = item.title,
                artist = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                externalId = ref.cardId,
                origin = Provider.EXTENSION,
            )
            com.meth.music.data.sources.ExtensionPlayback.direct(card)?.let { return it }
        }
        resolveExtensionSong(item)?.let { return it }
        val full = ExtensionHost.find(ref.extensionId)?.let { ExtensionCalls.song(it, ref.cardId) }
        val song = Song(
            videoId = SPOTIFY_MISSING_PREFIX + ref.cardId,
            title = full?.title ?: item.title,
            artist = full?.artist ?: item.subtitle,
            thumbnailUrl = full?.imageUrl ?: item.thumbnailUrl,
            durationText = full?.durationMs?.takeIf { it > 0 }?.let { ms -> "%d:%02d".format(ms / 60000, ms / 1000 % 60) },
            albumName = full?.album,
            externalId = ref.cardId,
            origin = Provider.EXTENSION,
        )
        return com.meth.music.data.sources.ExtensionPlayback.playable(song)
    }

    /** An extension's song, in the shape the YouTube Music matcher reads. */
    private fun ExtSong.asTrack() = SpotifyTrack(id, title, artist, album, durationMs, imageUrl)

    /** Refreshes the core feed without blanking the current Play page first. */
    private suspend fun refreshHome(identity: String?) = coroutineScope {
        dropHomePage()
        val providers = Hub.get().homeProviders()
        loadExtensionHome(providers, keepShown = true)
        if (ExtensionHost.serving(ExtensionFeature.MOODS).isNotEmpty()) loadExtensionMoods()
        if (Provider.YOUTUBE_MUSIC !in providers) return@coroutineScope
        val recent = if (_signedIn.value) async { YtMusicRepository.homeRecentlyPlayed() } else null
        // Top Picks keeps to its hour; a pull refreshes the feed, not the
        // picks, unless the hour has already turned over.
        if (topPicksJob?.isActive != true) loadTopPicks(identity, rebuild = false)
        YtMusicRepository.forgetMoodHomes()
        // The chosen mood's page loads on its own: the pull's spinner doesn't wait for it.
        _selectedMood.value?.let { mood -> viewModelScope.launch { fetchMoodHome(mood) } }
        YtMusicRepository.home().onSuccess { feed ->
            if (identity != listenerKey()) return@onSuccess
            homeContinuation = feed.continuation
            publishHomeMoods(feed)
            homeSeenTitles.clear()
            val shelves = feed.shelves.withoutRepeatsOf(emptyList())
                .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
            if (shelves.isNotEmpty()) _home.value = UiState.Success(shelves)
        }
        recent?.await()?.onSuccess { shelf ->
            if (identity == listenerKey()) shelf?.let {
                publishHomeShelves(listOf(it), prepend = true)
                quickPicksJob?.cancel()
                loadQuickPicks((_home.value as? UiState.Success)?.data ?: listOf(it), identity)
            }
        }
    }

    /**
     * Called as the Home list nears its end. A no-op while a page is already
     * in flight, once the feed is exhausted, or before the first page has
     * loaded — [homeContinuation] covers all three by construction.
     */
    fun loadMoreHome() {
        _selectedMood.value?.let { mood -> loadMoreMoodHome(mood); return }
        val token = homeContinuation ?: return
        val identity = listenerKey()
        loadHomePage {
            YtMusicRepository.moreHome(token).onSuccess { feed ->
                if (identity != listenerKey() || homeContinuation != token) return@onSuccess
                val existing = (_home.value as? UiState.Success)?.data ?: emptyList()
                val added = feed.shelves.withoutRepeatsOf(existing)
                    .filter { homeSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                // A page with nothing new signals the feed has looped back on
                // itself rather than run dry with a token still attached —
                // treat it the same as exhausted so scrolling can't spin here.
                homeContinuation = feed.continuation.takeIf { it != token && added.isNotEmpty() }
                if (added.isNotEmpty()) _home.value = UiState.Success(existing + added)
            }
        }
    }

    // ---- Kilex: the song's story ----

    private val _songStory = MutableStateFlow<SongStory?>(null)
    /** The story of the song last opened: Related, its details, and Genius's meaning. */
    val songStory: StateFlow<SongStory?> = _songStory.asStateFlow()
    private var songStoryJob: Job? = null

    private val _songMeaning = MutableStateFlow<Pair<String, GeniusMeaning.Meaning?>?>(null)
    /** Genius's meaning of the song playing, by video id: its lyric lines are marked from it. */
    val songMeaning: StateFlow<Pair<String, GeniusMeaning.Meaning?>?> = _songMeaning.asStateFlow()
    private var meaningJob: Job? = null

    /**
     * The song playing changed: Genius is asked what it means (three small requests, once per
     * song), so its explained lines are marked the moment the lyrics open. Not at all when off.
     */
    fun prefetchMeaning(song: Song) {
        if (!AppSettings.geniusMeanings.value || song.localUri != null) {
            meaningJob?.cancel()
            _songMeaning.value = null
            return
        }
        if (_songMeaning.value?.first == song.videoId || (meaningJob?.isActive == true && meaningFor == song.videoId)) return
        meaningJob?.cancel()
        meaningFor = song.videoId
        meaningJob = viewModelScope.launch {
            val meaning = runCatching { GeniusMeaning.find(song.title, song.artist) }.getOrNull()
            _songMeaning.value = song.videoId to meaning
            updateStory(song.videoId) { it.copy(meaning = meaning, meaningLoading = false) }
        }
    }
    @Volatile private var meaningFor: String? = null

    /** Opens [song]'s story: Related, its details and its meaning, asked side by side. */
    fun loadSongStory(song: Song, force: Boolean = false) {
        val shown = _songStory.value
        if (!force && shown?.videoId == song.videoId && shown.related !is UiState.Error) return
        songStoryJob?.cancel()
        val known = _songMeaning.value?.takeIf { it.first == song.videoId }
        val genius = AppSettings.geniusMeanings.value
        _songStory.value = SongStory(
            videoId = song.videoId,
            meaning = known?.second,
            meaningLoading = genius && known == null,
        )
        if (genius && known == null) prefetchMeaning(song)
        songStoryJob = viewModelScope.launch {
            // METH: Related and the details are YouTube Music's. A Spotify song (it plays from
            // Spotify, with a Spotify id) is asked about with its YouTube Music copy, looked up
            // once here; the song itself keeps playing from Spotify.
            val youtube = async {
                // Any Spotify row without a YouTube id: played direct, still pending ("sp:") or
                // missed before ("sp-miss:"). A YouTube id is 11 letters, digits, - or _.
                val youTubeId = Regex("[A-Za-z0-9_-]{11}").matches(song.videoId)
                if (com.meth.music.data.sources.ExtensionPlayback.isDirect(song) || (!youTubeId && song.externalId != null)) {
                    runCatching { com.meth.music.data.sources.ExtensionPlayback.youtubeCopy(song) }.getOrNull()
                } else song
            }
            launch {
                val ytId = youtube.await()?.videoId
                val related = if (ytId == null) UiState.Success(com.meth.music.data.model.RelatedPage(emptyList()))
                else YtMusicRepository.related(ytId).fold({ UiState.Success(it) }, { UiState.Error(it.friendly()) })
                updateStory(song.videoId) { it.copy(related = related) }
            }
            launch {
                val info = runCatching { SongInfoRepository.load(youtube.await() ?: song) }.getOrNull()
                updateStory(song.videoId) { it.copy(info = info) }
            }
            // METH: the song's play count on the extension's service, when it is matched there.
            val spotifyId = song.externalId
            val service = ExtensionHost.serving(ExtensionFeature.RADIO).firstOrNull { it.connected }
            if (spotifyId != null && service != null) launch {
                val plays = ExtensionCalls.plays(service, listOf(spotifyId)).firstOrNull()?.takeIf { it >= 0 }
                if (plays != null) updateStory(song.videoId) { it.copy(servicePlays = plays, serviceName = service.name) }
            }
        }
    }

    private inline fun updateStory(videoId: String, change: (SongStory) -> SongStory) {
        _songStory.update { story -> if (story?.videoId == videoId) change(story) else story }
    }

    /** Kilex: the next page of a mood's Home, the way [loadMoreHome] pages the main one. */
    private fun loadMoreMoodHome(mood: HomeMood) {
        val token = moodContinuation ?: return
        loadHomePage {
            YtMusicRepository.moreHome(token).onSuccess { feed ->
                if (_selectedMood.value != mood || moodContinuation != token) return@onSuccess
                val existing = (_moodHome.value as? UiState.Success)?.data.orEmpty()
                val added = feed.shelves.withoutRepeatsOf(existing)
                    .filter { moodSeenTitles.add(it.title.lowercase(Locale.ROOT)) }
                moodContinuation = feed.continuation.takeIf { it != token && added.isNotEmpty() }
                if (added.isNotEmpty()) _moodHome.value = UiState.Success(existing + added)
            }
        }
    }

    fun loadLibrary() {
        if (!_signedIn.value && !extensionLibraries()) return
        val identity = listenerKey()
        if (_library.value !is UiState.Success) _library.value = UiState.Loading
        viewModelScope.launch {
            // Kilex: the extensions' saved cards show at once while everything is asked again.
            if (_library.value !is UiState.Success) {
                val context = getApplication<Application>()
                val saved = ExtensionHost.serving(ExtensionFeature.LIBRARY).flatMap { extension ->
                    ExtensionCalls.cachedLibrary(context, extension.id).orEmpty()
                        .map { ExtensionContent.card(extension.id, extension.name, it) }
                }
                if (saved.isNotEmpty() && identity == listenerKey() && _library.value !is UiState.Success) {
                    LibraryMerge.merge(null, saved, Hub.get().mainAccount())?.let { _library.value = UiState.Success(it.withMixLabels()) }
                }
            }
            fetchLibrary(identity)
        }
    }

    /**
     * Kilex: one library from YouTube Music and the extensions. The extensions are asked
     * alongside YouTube Music's library, not after it, so they add no waiting; any of them can
     * fail without taking the others' cards with it (see [LibraryMerge]).
     */
    private suspend fun fetchLibrary(identity: String?) = coroutineScope {
        val extensions = async { extensionLibraryCards() }
        val youtube = if (_signedIn.value) YtMusicRepository.library() else null
        val youtubePage = youtube?.getOrNull()
        // Liked Music is published with just its first page on the tab;
        // the rest of the collection is synced into LikeState here, in
        // this ViewModel's scope, so it is cancelled with the screen and
        // a liked track past the first page still reads as liked.
        youtubePage?.likedContinuation?.let { token -> syncLikedMusic(identity, token) }
        val merged = LibraryMerge.merge(
            youtube = youtubePage?.copy(likedContinuation = null),
            extensionCards = extensions.await(),
            mainAccount = Hub.get().mainAccount(),
        )
        val next = when {
            merged != null -> UiState.Success(merged.withMixLabels())
            youtube != null && youtube.isFailure -> UiState.Error(youtube.exceptionOrNull()!!.friendly())
            else -> UiState.Error(text(R.string.library_empty))
        }
        if (identity == listenerKey()) _library.value = next
    }

    /**
     * METH: a mix in the Library reads as a Mix, not a playlist: YouTube Music's own mixes saved
     * from New → Mix (`RDAT…`) and our daily-rebuilt ones ([com.meth.music.dj.LivingMixes]).
     */
    private fun LibraryPage.withMixLabels(): LibraryPage {
        val label = text(R.string.meth_mix_label)
        fun isMix(id: String?) = id != null &&
            (com.meth.music.dj.YouTubeMix.isYouTubeMix(id) || com.meth.music.dj.LivingMixes.isMix(id))
        return copy(
            shelves = shelves.map { shelf ->
                shelf.copy(
                    items = shelf.items.map { item ->
                        if (!isMix(item.browseId)) item
                        else item.copy(subtitle = listOf(label, item.subtitle.substringAfter(" • ", "")).filter { it.isNotBlank() }.joinToString(" • "))
                    },
                )
            },
        )
    }

    /** The extensions' playlists and albums as Library cards; none from one that's signed out or slow. */
    private suspend fun extensionLibraryCards(): List<ShelfItem> {
        val library = ExtensionCalls.libraryOrSaved(getApplication())
        prefetchExtensionPages(library)
        // Kilex: which of these the listener made, and the hearts of Spotify's liked songs.
        ExtensionCalls.editor()?.let { editor -> library[editor]?.let(com.meth.music.extension.KilexSpotify::rememberLibrary) }
        viewModelScope.launch(Dispatchers.IO) { com.meth.music.extension.ExtensionLikes.refresh() }
        return library.flatMap { (extension, cards) ->
            cards.map { ExtensionContent.card(extension.id, extension.name, it) }
        }
    }

    private var extensionPrefetchJob: Job? = null

    /**
     * Kilex: the Library's Spotify playlists (Liked Songs first) read ahead, once a session, in the
     * background, and kept on the phone — so one opens at once even the first time. Liked
     * Songs' first songs are matched ahead too, so they play straight away.
     */
    private fun prefetchExtensionPages(library: Map<InstalledExtension, List<ExtCard>>) {
        if (extensionPrefetchJob != null) return
        val context = getApplication<Application>()
        extensionPrefetchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(PREFETCH_START_DELAY_MS)
            library.forEach { (extension, cards) ->
                cards.filter { it.kind == CardKind.PLAYLIST || it.kind == CardKind.ALBUM }
                    .sortedByDescending { it.id == com.meth.music.extension.KilexSpotify.LIKED_ID }
                    .take(PREFETCH_PAGES)
                    .forEach { card ->
                        val saved = ExtensionCalls.cachedPage(context, extension.id, card.id)
                        val page = saved ?: fetchWholeExtensionPage(extension, card)?.also { ExtensionCalls.savePage(context, extension.id, card.id, it) }
                        if (page != null && card.id == com.meth.music.extension.KilexSpotify.LIKED_ID) {
                            val gate = Semaphore(PREFETCH_MATCH_PARALLELISM)
                            coroutineScope {
                                page.songs.take(PREFETCH_MATCHES).forEach { song ->
                                    launch { gate.withPermit { runCatching { SpotifyImporter.matchTrack(song.asTrack()) } } }
                                }
                            }
                        }
                    }
            }
        }
    }

    /**
     * Follows Liked Music's continuation chain to exhaustion, seeding each
     * page's ids into [LikeState] so every liked track reads as liked.
     *
     * Scoped to [viewModelScope] — a re-fetch of the library cancels and
     * replaces it, and it dies with the screen. It only ever seeds ids, never
     * retaining the full songs for pages already behind the tab.
     *
     * [identity] is the listener this token belongs to, checked before every
     * page: [LikeState] is a single shared map, not scoped per account, so a
     * sync still in flight when the listener switches must stop rather than
     * go on seeding the old account's likes into the new one's session.
     */
    private fun syncLikedMusic(identity: String?, token: String) {
        likedSyncJob?.cancel()
        likedSyncJob = viewModelScope.launch {
            YtMusicRepository.syncLikedMusic(token) { next ->
                if (identity != listenerKey()) null else YtMusicRepository.moreSongs(next).getOrNull()
            }
        }
    }

    /**
     * What the listener has been playing, most recent first.
     *
     * Signed-in YouTube Music and a connected extension's Spotify history are
     * merged newest-first into one online feed; when neither answers, the
     * songs played on this device stand in. Loaded on each visit rather than
     * cached: it is a page whose whole subject is what happened most recently.
     */
    fun setHistoryFilter(filter: HistoryFilter) {
        if (_historyFilter.value == filter) return
        _historyFilter.value = filter
        loadHistory()
    }

    fun loadHistory() {
        val identity = listenerKey()
        val filter = _historyFilter.value
        _history.value = UiState.Loading
        viewModelScope.launch {
            val signedIn = _signedIn.value
            val (youtube, extensionHistory) = coroutineScope {
                val wantYoutube = filter == HistoryFilter.BOTH || filter == HistoryFilter.YOUTUBE
                val wantSpotify = filter == HistoryFilter.BOTH || filter == HistoryFilter.SPOTIFY
                val youtubeCall = if (signedIn && wantYoutube) async { YtMusicRepository.history().getOrNull() } else null
                val extensionCall = if (wantSpotify) async { runCatching { ExtensionCalls.history() }.getOrNull() } else null
                youtubeCall?.await() to extensionCall?.await()
            }
            val spotifySongs = extensionHistory?.second.orEmpty().map { song ->
                // METH: Spotify history rows play Spotify's audio when direct playback is on,
                // rather than carrying the unavailable "no YouTube match" prefix and looking greyed out.
                KilexSpotify.directSong(song) ?: Song(
                    videoId = SPOTIFY_MISSING_PREFIX + song.id,
                    title = song.title,
                    artist = song.artist,
                    thumbnailUrl = song.imageUrl,
                    durationText = song.durationMs.takeIf { it > 0 }?.let { ms ->
                        "%d:%02d".format(ms / 60000, ms / 1000 % 60)
                    },
                    albumName = song.album,
                    externalId = song.id,
                    origin = Provider.EXTENSION,
                )
            }
            val sources = buildList {
                if (youtube != null) add("YouTube Music")
                extensionHistory?.let { add(it.first.name) }
            }
            // Always read while History loads: it supplies the local fallback and
            // the phone's own newest-first play order for online rows.
            val local = withContext(Dispatchers.IO) { ListenHistory.recent() }
            val next = if (sources.isNotEmpty()) {
                val feed = HistoryFeed.Online(
                    mergeHistory(youtube.orEmpty(), spotifySongs, localRecent = local),
                    sources,
                )
                if (feed.songs.isEmpty()) UiState.Error(text(R.string.history_empty)) else UiState.Success(feed)
            } else {
                val feed = HistoryFeed.Offline(
                    local,
                    signedIn = signedIn || ExtensionHost.serving(ExtensionFeature.LIBRARY).isNotEmpty(),
                )
                if (feed.songs.isEmpty()) UiState.Error(text(R.string.history_empty)) else UiState.Success(feed)
            }
            if (identity == listenerKey() && filter == _historyFilter.value) _history.value = next
        }
    }

    /** Removes a track from the account's listening history via its feedback token. Optimistically removes it from the in-memory list on success; leaves the list untouched on failure. */
    fun removeFromHistory(token: String, onSuccess: () -> Unit = {}, onFailure: (Throwable) -> Unit = {}) {
        viewModelScope.launch {
            YtMusicRepository.removeFromHistory(token).onSuccess {
                // Optimistically remove only the first entry whose feedbackToken matches, so the list updates immediately without a loading flash
                val current = _history.value
                if (current is UiState.Success) {
                    val feed = current.data
                    val remaining = feed.songs.filterNot { it.feedbackToken == token }
                    _history.value = current.copy(
                        data = when (feed) {
                            is HistoryFeed.Online -> feed.copy(songs = remaining)
                            is HistoryFeed.Offline -> feed.copy(songs = remaining)
                        },
                    )
                }
                // Invalidate the in-memory history cache so the next load fetches fresh data from YouTube
                YtMusicRepository.invalidateHistoryCache()
                onSuccess()
            }.onFailure {
                // Keep the existing history list untouched — do NOT replace it with an error
                Log.w("METH", "removeFromHistory failed: ${it.message}")
                onFailure(it)
            }
        }
    }

    /** Recent searches, kept on device as rich entity records. */
    val searchHistory: StateFlow<List<SearchHistoryEntity>> = SearchHistory.recent

    /**
     * Records a full entity payload in the history — used when the user taps
     * a suggestion, result row, or typeahead card so the recents list shows
     * real artwork and metadata instead of raw text.
     */
    fun recordEntity(entity: SearchHistoryEntity) = SearchHistory.record(entity)

    /**
     * Runs a term the user picked out of a list rather than typed — a recent
     * search, or one of [suggestions] — and floats it to the top of the
     * history. Picking is as deliberate as submitting, so it searches on the
     * spot.
     *
     * Recording happens downstream via [recordSearch] when the user actually
     * interacts with a result (taps a song, album, or artist card), which
     * ensures the saved entity carries real artwork and metadata instead of
     * a blank placeholder.
     */
    fun searchFor(term: String) {
        _query.value = term
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        if (_searchSource.value != SearchSource.LIBRARY && _searchSource.value != SearchSource.ADDONS) {
            recordSearchQuery(term)
        }
        if (_searchSource.value == SearchSource.EXTENSION) {
            runExtensionSearch(term)
            return
        }
        // Signed in, like any search the user commits to: an anonymous search
        // ranks by what is popular, not by what this account listens to. A
        // term picked here is a whole query, the same one YouTube Music's own
        // app files in history when its suggestion is tapped.
        runSearch()
    }

    /**
     * METH: a Spotify link pasted in Search opens what it points at, in place of the old
     * import screen. Playlists and albums open as pages; a song is searched by its name.
     */
    private fun openSpotifyLink(text: String): Boolean {
        val link = com.meth.music.data.spotify.SpotifyLink.parse(text) ?: return false
        val extension = ExtensionHost.serving(ExtensionFeature.EDIT).firstOrNull()
            ?: ExtensionHost.extensions.value.firstOrNull()
        when (link.kind) {
            com.meth.music.data.spotify.SpotifyLink.Kind.PLAYLIST ->
                openDetail(SPOTIFY_PAGE_PREFIX + link.id, title = "")
            com.meth.music.data.spotify.SpotifyLink.Kind.ALBUM -> {
                if (extension == null) return false
                openExtensionPage(ExtRef(extension.id, CardKind.ALBUM, link.id), "", "", null)
            }
            com.meth.music.data.spotify.SpotifyLink.Kind.TRACK -> {
                if (extension == null) return false
                viewModelScope.launch {
                    val song = ExtensionCalls.song(extension, link.id) ?: return@launch
                    searchFor(listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" "))
                }
            }
            com.meth.music.data.spotify.SpotifyLink.Kind.ARTIST -> {
                if (extension == null) return false
                openExtensionPage(ExtRef(extension.id, CardKind.ARTIST, link.id), "", "", null)
            }
        }
        return true
    }

    /** Meth: the link last opened straight from the field, so the same paste never opens twice. */
    private var openedLink: String? = null

    /**
     * Meth: a Spotify, YouTube or YouTube Music link in the field opens the moment it is
     * pasted, with no need to press search. The field is cleared behind it.
     */
    private fun openPastedLink(text: String): Boolean {
        val t = text.trim()
        if (!t.contains("://") && !t.startsWith("spotify:")) return false
        if (t == openedLink) return false
        val opened = openSpotifyLink(t) || com.meth.music.playback.MusicLink.openPasted(t)
        if (opened) {
            openedLink = t
            onQueryChange("")
        }
        return opened
    }

    fun removeSearch(id: String) = SearchHistory.remove(id)

    fun clearSearchHistory() = SearchHistory.clear()

    fun onQueryChange(newValue: String) {
        _query.value = newValue
        if (newValue.isBlank()) {
            searchSubmitted = false
            _suggestions.value = emptyList()
            _typeaheadResults.value = emptyList()
            _results.value = null
            addonSearchJob?.cancel()
            _addonResults.value = null
            extensionSearchJob?.cancel()
            _extensionResults.value = null
            // The list is about to switch from search results to recent
            // searches (or the empty state) — without this it can keep
            // whatever scroll offset the results list was left at, landing
            // the new, much shorter list somewhere other than the top.
            _searchScrollReset.value += 1
            return
        }
        if (openPastedLink(newValue)) return
        // Reset the submission gate so typeahead pipelines fire again.
        searchSubmitted = false
        // The Library source answers from the device on every keystroke (see
        // [libraryResults]); YouTube's completions have nothing to add to it.
        // METH: the Spotify tab asks Spotify for its own suggestions.
        if (_searchSource.value == SearchSource.EXTENSION) {
            extensionSuggestRequests.tryEmit(newValue)
            return
        }
        if (_searchSource.value != SearchSource.YOUTUBE) return
        // While typing, surface text completions — the pipeline already feeds
        // them through [suggestRequests] and publishes results via typeahead.
        suggestRequests.tryEmit(newValue)
    }

    /**
     * Commits the current query text: clears suggestions/typeahead, runs the
     * full search, and records the term in history for future recall.
     */
    fun submitSearch() {
        val q = _query.value.trim()
        if (q.isEmpty() || _searchSource.value == SearchSource.LIBRARY) return
        openedLink = null
        if (openPastedLink(q)) return
        searchSubmitted = true
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        if (_searchSource.value == SearchSource.ADDONS) {
            runAddonSearch(q)
            return
        }
        recordSearchQuery(q)
        if (_searchSource.value == SearchSource.EXTENSION) {
            runExtensionSearch(q)
            return
        }
        runSearch(refresh = true)
    }

    /** Saves a submitted query as a plain-text recent search; tapping it runs the search again. */
    private fun recordSearchQuery(query: String) {
        val term = query.trim()
        if (term.isEmpty()) return
        SearchHistory.record(
            SearchHistoryEntity(
                id = "q:" + term.lowercase(Locale.ROOT),
                title = term,
                subtitle = "",
                artworkUrl = null,
                entityType = EntityType.OTHER,
            ),
        )
    }

    /**
     * Kilex: asks the search extension (Spotify) for [q], narrowed by the filter chosen. Its
     * songs and cards come back as the rows Search draws for YouTube Music, each addressed to
     * the extension, so a tap plays its YouTube Music match or opens its page.
     */
    private fun runExtensionSearch(q: String) {
        val extension = ExtensionHost.serving(ExtensionFeature.SEARCH).firstOrNull()
        if (extension == null) {
            _extensionResults.value = UiState.Error(text(R.string.kilex_search_extension_none))
            return
        }
        val kind = when (_filter.value) {
            SearchFilter.SONGS -> SearchKind.SONGS
            SearchFilter.ALBUMS -> SearchKind.ALBUMS
            SearchFilter.ARTISTS -> SearchKind.ARTISTS
            SearchFilter.PLAYLISTS -> SearchKind.PLAYLISTS
            SearchFilter.PROFILES -> SearchKind.PROFILES
            else -> null
        }
        val cacheKey = q.lowercase(Locale.ROOT) + "|" + kind
        extensionSearchJob?.cancel()
        _searchScrollReset.value += 1
        extensionSearchCache[cacheKey]?.let {
            _extensionResults.value = UiState.Success(it)
            return
        }
        _extensionResults.value = UiState.Loading
        extensionSearchJob = viewModelScope.launch {
            val found = ExtensionCalls.searchOne(extension, q, kind)
            if (found == null) {
                _extensionResults.value = UiState.Error(getApplication<Application>().getString(R.string.kilex_search_extension_failed, extension.name))
                return@launch
            }
            // METH: on All, Spotify's first song is the Top result card, as on YouTube Music.
            val rows = extensionRows(extension.id, found, topResult = kind == null)
            extensionSearchCache[cacheKey] = rows
            _extensionResults.value = UiState.Success(rows)
        }
    }

    /**
     * Asks every enabled addon for [q] in parallel. A slow or failing addon
     * only costs its own rows; the list is the rest of them, round-robin so
     * no single catalogue buries the others.
     */
    private fun runAddonSearch(q: String) {
        SearchHistory.recordAddonQuery(q)
        addonSearchJob?.cancel()
        _searchScrollReset.value += 1
        // Every enabled addon, including ones the connection's quality setting
        // skips for playback: their rows are still worth seeing, and the
        // search page dims them and says why on a tap — see `isBlocked` there.
        val addons = SourceRegistry.active().filterIsInstance<AddonSource>()
        if (addons.isEmpty()) {
            _addonResults.value = UiState.Error(text(R.string.search_addons_none))
            return
        }
        _addonResults.value = UiState.Loading
        addonSearchJob = viewModelScope.launch {
            val perAddon = coroutineScope {
                addons.map { addon ->
                    async {
                        withTimeoutOrNull(ADDON_SEARCH_TIMEOUT_MS) {
                            runCatching { addon.search(q, limit = ADDON_SEARCH_LIMIT) }.getOrDefault(emptyList())
                        } ?: emptyList()
                    }
                }.map { it.await() }
            }
            val merged = buildList {
                val longest = perAddon.maxOfOrNull { it.size } ?: 0
                for (i in 0 until longest) perAddon.forEach { rows -> rows.getOrNull(i)?.let(::add) }
            }
            _addonResults.value = UiState.Success(merged)
        }
    }

    /**
     * Points the Search tab at YouTube Music or at the Local Music folder.
     *
     * The query carries over: whatever is in the field is answered again by
     * the source just picked, so flipping is a way to compare the two rather
     * than a reset.
     */
    fun setSearchSource(source: SearchSource) {
        if (_searchSource.value == source) return
        _searchSource.value = source
        // METH: Profiles only exist on the search extension; YouTube has no such filter.
        if (source != SearchSource.EXTENSION && _filter.value == SearchFilter.PROFILES) {
            _filter.value = SearchFilter.ALL
        }
        _suggestions.value = emptyList()
        _typeaheadResults.value = emptyList()
        _searchScrollReset.value += 1
        when (source) {
            SearchSource.LIBRARY -> loadLibrarySongs()
            SearchSource.YOUTUBE -> submitSearch()
            SearchSource.ADDONS, SearchSource.EXTENSION -> if (_query.value.isNotBlank()) submitSearch()
        }
    }

    /**
     * Reads the Local Music folder for the Library source. Re-read on every
     * switch to it, so files added since — or a permission granted since —
     * are in the next answer; the last list stays up meanwhile.
     */
    fun loadLibrarySongs() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            _librarySongs.value = if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                runCatching { LocalMediaRepository.getLocalMusic(context) }.fold(
                    onSuccess = { songs ->
                        if (songs.isEmpty()) UiState.Error(text(R.string.no_local_audio_found))
                        else UiState.Success(songs)
                    },
                    onFailure = { UiState.Error(text(R.string.no_local_audio_found)) },
                )
            }
        }
    }

    fun onFilterChange(value: SearchFilter) {
        if (_filter.value == value) return
        _filter.value = value
        searchSubmitted = true
        // Kilex: the Spotify tab narrows its own search by the same chips.
        if (_searchSource.value == SearchSource.EXTENSION) {
            _query.value.trim().takeIf { it.isNotEmpty() }?.let(::runExtensionSearch)
            return
        }
        // A tab already fetched for this query is shown from the cache rather
        // than asked again; one that has not been is fetched signed in, so its
        // ranking is the account's like the rest of the search.
        runSearch()
    }

    /**
     * A search asked for, as a request the pipeline below decides what to do
     * with.
     *
     * [requestId] is what makes a late answer harmless: a response is only
     * written to the screen if its id is still the newest one asked for.
     *
     * [refresh] sends the request even when this exact query is cached: an
     * explicit submit is what files the query in the account's history, and
     * what the user reaches for to get a fresh answer.
     */
    private data class SearchRequest(
        val query: String,
        val filter: SearchFilter,
        val requestId: Long,
        val refresh: Boolean = false,
    )

    private fun cacheKey(query: String, filter: SearchFilter) = "${filter.name}:$query"

    /**
     * The results of the longest earlier query this one starts with — near
     * enough to leave up while the narrower search runs.
     */
    private fun prefixMatch(query: String, filter: SearchFilter): List<SearchResult>? {
        val prefix = "${filter.name}:"
        return searchCache.snapshot()
            .filterKeys { it.startsWith(prefix) && query.startsWith(it.removePrefix(prefix), true) }
            .maxByOrNull { it.key.length }
            ?.value
            ?.rows
    }

    private fun runSearch(refresh: Boolean = false) {
        val query = _query.value
        if (query.isBlank()) {
            // Nothing in flight can still be waiting to overwrite this: the
            // id it would be checked against has already moved past it.
            newestRequestId.incrementAndGet()
            searchSession = null
            _searchLoadingMore.value = false
            _results.value = null
            return
        }
        val id = newestRequestId.incrementAndGet()
        _searchScrollReset.value += 1
        searchSession = null
        _searchLoadingMore.value = false
        searchRequests.tryEmit(SearchRequest(query, _filter.value, id, refresh))
    }

    /**
     * The search pipeline, started once and left running for the lifetime of
     * the view model.
     *
     * The point of it being one long-lived collector is that a new search no
     * longer cancels the request before it out of a fresh coroutine.
     * Cancelling a call mid-flight tears down its socket, and on a pooled HTTP
     * client that is felt by whatever picks that connection up next — which is
     * how one search could end in "Software caused connection abort" for a
     * request that was never itself in any trouble.
     *
     * There is no debounce here any more, and nothing to absorb: a search is
     * only ever asked for by a deliberate act — the search button, a
     * suggestion or history row, a filter tab — so the request that arrives is
     * already the one the user meant, and making them wait out a timer for it
     * would be a delay with nothing behind it. Typing asks
     * [startSuggestPipeline] for completions instead and leaves the results
     * alone.
     */
    private fun startSearchPipeline() = viewModelScope.launch {
        searchRequests
            .collectLatest { request ->
                val key = cacheKey(request.query, request.filter)
                // Something to look at immediately: the exact answer if this
                // query has been run before, otherwise the closest earlier
                // one. Only fall back to a spinner with neither.
                val exact = searchCache.get(key)
                val cached = exact?.rows ?: prefixMatch(request.query, request.filter)
                _results.value = cached?.let { UiState.Success(it) } ?: UiState.Loading
                // An explicit submit still has to reach the server even when
                // the same query is cached: that call is what records it in
                // the account's history.
                if (exact != null && !request.refresh) {
                    searchSession = SearchSession(key, request.requestId, request.filter, exact.continuation)
                    return@collectLatest
                }

                if (request.filter.requiresAuth && !_signedIn.value) {
                    _results.value = UiState.Error(text(R.string.library_sign_in_description))
                    return@collectLatest
                }

                // Search is YouTube's alone. A module is a *substitution*
                // layer, not a catalogue to browse: it never has cover art,
                // radio, related tracks or an album page, so its rows arrived
                // in the results list looking like YouTube's and then behaved
                // nothing like them. Every track found here takes the ordinary
                // YouTube path and is handed to the module at playback time —
                // see [SourceResolver.substituteForYouTube] — which upgrades
                // the ones it holds without any of them having to be a
                // separate row to pick between.
                // Signed in whenever there is an account: YouTube ranks a
                // search by the listener's history, and an anonymous one is
                // what filled results with songs the user never plays.
                val result = YtMusicRepository.searchPage(request.query, request.filter, anonymous = false)
                // A search that has been superseded shouldn't land on screen,
                // whether it succeeded or failed.
                if (request.requestId != newestRequestId.get()) return@collectLatest
                _results.value = result.fold(
                    onSuccess = { page -> published(page, key, request.requestId) },
                    onFailure = { failure -> UiState.Error(failure.friendly()) },
                )
            }
    }

    /**
     * Continues the visible search only when the list reaches its end. This is
     * deliberately separate from the first-page request: waiting for every
     * continuation was the reason a search sat on a spinner for seconds.
     */
    fun loadMoreSearchResults() {
        val session = searchSession ?: return
        val token = session.continuation ?: return
        if (_searchLoadingMore.value) return
        _searchLoadingMore.value = true
        viewModelScope.launch {
            try {
                val next = YtMusicRepository.searchContinuation(token, session.filter)
                if (searchSession != session || session.requestId != newestRequestId.get()) return@launch
                next.onSuccess { page ->
                    val current = (_results.value as? UiState.Success)?.data.orEmpty()
                    val merged = (current + page.rows).distinctBy(::searchResultKey)
                    val continuation = page.continuation?.takeUnless { it == token }
                    searchCache.put(session.key, SearchCacheEntry(merged, continuation))
                    searchSession = session.copy(continuation = continuation)
                    _results.value = UiState.Success(merged)
                }
            } finally {
                if (searchSession?.requestId == session.requestId && session.requestId == newestRequestId.get()) {
                    _searchLoadingMore.value = false
                }
            }
        }
    }

    /** METH: an extension's search answer as Search's rows; the first song promoted when [topResult]. */
    /**
     * METH: a Spotify search song as the song menu, the queue and the like button know it (the
     * same form as a Spotify playlist's row: its saved YouTube match, or still to be matched).
     * Any other song is itself.
     */
    fun menuSong(song: Song): Song {
        val ref = ExtRef.parse(song.videoId)?.takeIf { it.kind == CardKind.SONG } ?: return song
        val seconds = song.durationText?.split(':')?.mapNotNull { it.toIntOrNull() }
            ?.fold(0) { total, part -> total * 60 + part } ?: 0
        return SpotifyTrack(ref.cardId, song.title, song.artist, song.albumName, seconds * 1000, song.thumbnailUrl)
            .asCachedOrPendingSong()
    }

    private fun extensionRows(extensionId: String, found: com.meth.music.extension.ExtSearch, topResult: Boolean): List<SearchResult> {
        val songs = found.songs.map { song ->
            Song(
                videoId = ExtRef(extensionId, CardKind.SONG, song.id).browseId,
                title = song.title,
                artist = song.artist,
                thumbnailUrl = song.imageUrl,
                durationText = song.durationMs.takeIf { it > 0 }?.let { ms ->
                    val seconds = ms / 1000
                    "%d:%02d".format(seconds / 60, seconds % 60)
                },
            )
        }
        val songRows = songs.mapIndexed { index, song ->
            if (topResult && index == 0) SearchResult.TopTrack(song) else SearchResult.Track(song)
        }
        return songRows + found.cards.filter { it.kind != CardKind.SONG }.map { card ->
            SearchResult.Browse(
                BrowseItem(
                    browseId = ExtRef.of(extensionId, card).browseId,
                    title = card.title,
                    // METH: a person reads "Profile", never "Artist".
                    subtitle = if (card.kind == CardKind.PROFILE) {
                        listOf(text(R.string.meth_profile), card.subtitle).filter { it.isNotBlank() }.joinToString(" · ")
                    } else card.subtitle,
                    thumbnailUrl = card.imageUrl,
                    type = when (card.kind) {
                        CardKind.ALBUM -> BrowseType.ALBUM
                        CardKind.ARTIST -> BrowseType.ARTIST
                        CardKind.PLAYLIST -> BrowseType.PLAYLIST
                        CardKind.SONG, CardKind.SHOW -> BrowseType.OTHER
                        CardKind.PROFILE -> BrowseType.ARTIST
                    },
                    provider = Provider.EXTENSION,
                ),
            )
        }
    }

    /** METH: Spotify's own search suggestions while typing in the Spotify tab. */
    @OptIn(FlowPreview::class)
    private fun startExtensionSuggestPipeline() = viewModelScope.launch {
        fun stillWanted(input: String) =
            _query.value == input && !searchSubmitted && _searchSource.value == SearchSource.EXTENSION
        extensionSuggestRequests
            .debounce(SUGGEST_DEBOUNCE_MS)
            .collectLatest { input ->
                if (!stillWanted(input)) return@collectLatest
                if (input.isBlank()) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                kotlinx.coroutines.coroutineScope {
                    // METH: the words and the things themselves are asked at the same time, so the
                    // songs show while the next letter is still being typed.
                    val extension = ExtensionHost.serving(ExtensionFeature.SEARCH).firstOrNull()
                    val media = extension?.let { async { ExtensionCalls.searchOne(it, input.trim(), null) } }
                    val fetched = com.meth.music.extension.ExtensionCalls.suggestions(input.trim())
                    if (!stillWanted(input)) return@coroutineScope
                    _suggestions.value = listOf(input) + fetched.filterNot { it.equals(input.trim(), ignoreCase = true) }
                    // Under the words, the songs, artists, playlists and albums themselves (covers and
                    // all), as Spotify's own search box shows them; a tap plays or opens one at once.
                    val found = media?.await() ?: return@coroutineScope
                    if (!stillWanted(input)) return@coroutineScope
                    val rows = extensionRows(extension.id, found, topResult = false)
                    fun browse(type: BrowseType, n: Int) = rows.filter { (it as? SearchResult.Browse)?.item?.type == type }.take(n)
                    val artists = browse(BrowseType.ARTIST, 2)
                    val tracks = rows.filterIsInstance<SearchResult.Track>().take(SPOTIFY_TYPEAHEAD_TRACKS)
                    val lists = browse(BrowseType.PLAYLIST, 2) + browse(BrowseType.ALBUM, 2)
                    // Like Spotify: the best artist first, then songs, then playlists and albums.
                    _typeaheadResults.value = (artists.take(1) + tracks + artists.drop(1) + lists).take(TYPEAHEAD_MAX_RESULTS)
                }
            }
    }

    /**
     * The typeahead pipeline, alongside [startSearchPipeline] and for the same
     * structural reason — one long-lived collector rather than a coroutine per
     * keystroke, so a lookup the user has typed past doesn't take a pooled
     * socket down with it.
     *
     * This one *does* debounce, and that isn't the timer that was taken off the
     * search. It's two orders of magnitude shorter, and it's paid for by the
     * request behind it being a few hundred bytes rather than a full page of
     * results — a burst of keystrokes shouldn't each cost a round trip, but the
     * gap has to be short enough that the list is up before the next letter is
     * typed. Nothing is waiting on it either way: the row the user typed is
     * already on screen from the keystroke itself.
     *
     * A failure is left on the floor. There is no worthwhile way to report
     * "couldn't suggest anything" in a list of suggestions, and the typed text
     * is standing there as a working first row regardless.
     */
    @OptIn(FlowPreview::class)
    private fun startSuggestPipeline() = viewModelScope.launch {
        // Whether a list for [input] is still wanted. False once the field has
        // moved on: typed further, or searched — which empties [_suggestions],
        // and a late answer writing to it would reopen the suggestions over
        // the results the user is by then reading.
        fun stillWanted(input: String) = _query.value == input && !searchSubmitted

        suggestRequests
            .debounce(SUGGEST_DEBOUNCE_MS)
            .collectLatest { input ->
                if (!stillWanted(input)) return@collectLatest
                val fetched = YtMusicRepository.searchSuggestions(input).getOrNull()
                    ?: return@collectLatest
                // Asked again on the way back; the field is live throughout.
                if (!stillWanted(input)) return@collectLatest
                _suggestions.value = listOf(input) +
                    fetched.filterNot { it.equals(input, ignoreCase = true) }
            }
    }

    /**
     * Parallel pipeline that fetches live media results (tracks, artists,
     * albums) for the current query text. Runs alongside [startSuggestPipeline]
     * with its own debounce so a fast typist doesn't saturate the network.
     */
    @OptIn(FlowPreview::class)
    private fun startTypeaheadMediaPipeline() = viewModelScope.launch {
        suggestRequests
            .debounce(TYPEAHEAD_MEDIA_DEBOUNCE_MS)
            .collectLatest { input ->
                if (input.isBlank()) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Only show media results while the user is still typing — not
                // reading committed search results. The query-text check on its
                // own isn't enough: a late suggestion callback can repopulate
                // _suggestions after submission, and we must not re-open the
                // typeahead dropdown under an already-committed search.
                if (searchSubmitted) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                val result = YtMusicRepository.searchTypeahead(input).getOrNull()
                // If the field moved on, drop the result silently.
                if (_query.value != input) {
                    _typeaheadResults.value = emptyList()
                    return@collectLatest
                }
                // Cap results so the dropdown doesn't grow unbounded.
                _typeaheadResults.value = result?.rows.orEmpty().take(TYPEAHEAD_MAX_RESULTS)
            }
    }

    /** Caches and publishes the initial result page without waiting for later pages. */
    private fun published(
        page: YtMusicRepository.SearchPage,
        key: String,
        requestId: Long,
    ): UiState<List<SearchResult>> {
        val rows = page.rows
        if (rows.isEmpty()) return UiState.Error(text(R.string.no_results))
        searchCache.put(key, SearchCacheEntry(rows, page.continuation))
        searchSession = SearchSession(key, requestId, _filter.value, page.continuation)
        prefetchTopResult(rows)
        return UiState.Success(rows)
    }

    private fun searchResultKey(row: SearchResult): String = when (row) {
        is SearchResult.TopTrack -> "v:${row.song.videoId}"
        is SearchResult.Track -> "v:${row.song.videoId}"
        is SearchResult.Browse -> "b:${row.item.browseId}"
    }

    /**
     * Warms the stream URL for the top song result the instant results land,
     * not when it's tapped. [AudioCache] gives a head start to whatever's
     * already queued; a fresh search has nothing queued yet, and the top
     * result is overwhelmingly what gets tapped — see [play][MainActivity.play].
     * The exact search result is warmed because video tracks now play their
     * own audio by default; catalogue matching is only requested manually.
     */
    private fun prefetchTopResult(rows: List<SearchResult>) {
        val song = rows.firstNotNullOfOrNull {
            when (it) {
                is SearchResult.TopTrack -> it.song
                is SearchResult.Track -> it.song
                is SearchResult.Browse -> null
            }
        } ?: return
        // METH: a Spotify row is matched to YouTube only when tapped; its own id has no stream.
        if (ExtRef.parse(song.videoId) != null) return
        // Direct Source Stream fetches nothing before it is played. Warming
        // here would also pin JioSaavn's quick answer ahead of the addon.
        if (DirectSourceGate.isActive()) return
        viewModelScope.launch {
            runCatching {
                val audio = song
                // A source-backed row resolves through its own source already
                // and never takes the YouTube path — warming either half of
                // this for one would be work nothing asks for.
                if (SourceRegistry.parseTrackKey(audio.videoId) != null) return@runCatching
                // JioSaavn first, on the same reasoning as the queue's
                // read-ahead: it is the copy that will actually be played if it
                // has the track, so warming YouTube's URL instead warms the one
                // that loses. Pinned through [StreamChoice] so playback opens
                // this very stream rather than racing for it again — see
                // [SourceResolver.prefetchSubstitute], which requires it.
                val warmed = SourceResolver.prefetchSubstitute(
                    TrackMatcher.Target(
                        title = audio.title,
                        artist = audio.artist,
                        durationSec = TrackMatcher.secondsOf(audio.durationText),
                        album = audio.albumName,
                        isExplicit = audio.isExplicit,
                        isVideo = audio.isVideo,
                    ),
                )
                if (warmed != null) {
                    StreamChoice.remember(audio.videoId, warmed, substituted = true)
                    return@runCatching
                }
                // Disabled, or hasn't got it: the tap path falls back to
                // YouTube, so that is what is worth having ready.
                StreamResolver.resolve(audio.videoId)
            }
        }
    }

    companion object {
        /** METH: a playlist shows this many suggestions at a time, from this many of its songs. */
        private const val SUGGEST_COUNT = 10
        private const val SUGGEST_SEEDS = 3
        private const val SUGGEST_PER_SEED = 8
        /** METH: how long suggestions wait for the playlist's own songs to load. */
        private const val SUGGEST_WAIT_MS = 8_000L
        /** METH: the longest one service's suggestions are waited for. */
        private const val SUGGEST_SERVICE_MS = 12_000L
        /** METH: when the other service starts too, if the chosen one hasn't answered. */
        private const val SUGGEST_BACKUP_AFTER_MS = 4_000L
        /** METH: how long a page's suggestions are shown again at once on switching back. */
        private const val SUGGEST_KEEP_MS = 10 * 60_000L
        private const val SPOTIFY_ID_LENGTH = 22

        /** METH: a podcast page reads at most this many slices of episodes (50 each). */
        private const val SHOW_EPISODE_SLICES = 4

        /** Kilex: how many of the Library's cards a search shows above its songs. */
        private const val LIBRARY_CARD_RESULTS = 12
        /** METH: the pause between likes in [likeAll]. */
        private const val LIKE_ALL_GAP_MS = 350L
        private const val BULK_LIKE_CHUNK = 50
        /** Meth: the wait before asking YouTube Music a second time for a new playlist's invite link. */
        private const val INVITE_RETRY_MS = 1_000L
        private const val INVITE_ATTEMPTS = 30
        /** Kilex: an extension's Browse category on Explore, as a MoodGenre browse id. */
        private const val EXTENSION_GENRE_PREFIX = "kilex-genre:"
        private const val EXTENSION_GENRE_SPLIT = "|"
        /** Kilex: the names of the extension's cards Radio shows: its mixes and stations. */
        private val MIX_WORDS = Regex("""\b(mix|radio|daylist|discover weekly|release radar|on repeat|repeat rewind|time capsule|blend)\b""", RegexOption.IGNORE_CASE)
        /** Kilex: how often an extension that answered nothing (still starting) is asked again. */
        private const val EXTENSION_RETRIES = 3
        private const val MOOD_TRIES = 12
        private const val LIVING_MIX_DELAY_MS = 30_000L
        private const val MOODS_FRESH_MS = 6L * 60 * 60 * 1000
        private const val MOOD_RETRY_MAX_MS = 30_000L
        private const val EXTENSION_RETRY_MS = 4_000L
        /** Today's Top Picks row, kept so the next launch paints it before any request. */
        private const val TOP_PICKS_FILE = "top_picks_v4.json"

        /** Per-addon budget for the Addons search tab; a slow addon is left out, not waited on. */
        private const val ADDON_SEARCH_TIMEOUT_MS = 12_000L
        private const val ADDON_SEARCH_LIMIT = 20

        /** How many Spotify tracks are looked up on YouTube Music at once. */
        private const val SPOTIFY_MATCH_PARALLELISM = 6

        /** How often a matching Spotify page redraws its rows (Kilex batching). */
        private const val SPOTIFY_ROW_PUBLISH_MS = 150L

        /** Kilex: how many slices of one extension page are read at most (300 songs each). */
        private const val EXTENSION_PAGE_MAX_SLICES = 40
        private const val PREFETCH_START_DELAY_MS = 4_000L
        private const val PREFETCH_PAGES = 15
        private const val PREFETCH_MATCHES = 60
        private const val PREFETCH_MATCH_PARALLELISM = 3

        /**
         * How long a keystroke waits before the typeahead is asked about it.
         *
         * Not the search's timer — searches aren't on a timer any more. This
         * one only stops a fast typist spending a round trip per letter, so it
         * wants to be as short as it can be while still collapsing a burst:
         * long enough that "cold" isn't four lookups, short enough that the
         * list is up by the time the thumb has left the key.
         */
        const val SUGGEST_DEBOUNCE_MS = 180L

        /**
         * Debounce for the parallel media-search pipeline. Slightly longer than
         * text suggestions so it doesn't fire on every single keystroke — a
         * full search is heavier than a suggestion request, and the UI only
         * needs a few results to fill the dropdown.
         */
        const val TYPEAHEAD_MEDIA_DEBOUNCE_MS = 350L

        /**
         * Maximum number of live media results shown in the typeahead dropdown.
         * Enough to give variety without making the list unscrollable.
         */
        const val TYPEAHEAD_MAX_RESULTS = 15

        /** METH: songs in the Spotify tab's live list while typing (artists, playlists and albums join them). */
        const val SPOTIFY_TYPEAHEAD_TRACKS = 8

        const val SEARCH_CACHE_ENTRIES = 100

        /**
         * What a page with an empty listing says.
         *
         * Named because it is a state one can be got *out* of, not just a
         * message: an own playlist with nothing in it lands here, and adding the
         * first track to it has to be able to tell "this page is empty" apart
         * from "this page failed to load" — see [appendToOpenPlaylist].
         */

        /**
         * What a downloaded playlist's page says once the files under it are
         * gone.
         *
         * A record here outlives the folder it names — the user is expected to
         * manage Downloads with a file manager — so this is a state its page has
         * to be able to reach, not an error. Named because three places say it:
         * the page, its refresh, and the long-press menu that queues it without
         * opening it.
         */

        fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType = when {
            // Built for playlists, but an album downloaded whole opens through
            // the same prefix, and its page should read as the album it is.
            browseId.startsWith(Downloads.PLAYLIST_PREFIX) ->
                Downloads.recordIdOf(browseId)
                    ?.let { Downloads.collections.value[it] }
                    ?.takeIf { !it.playlist }
                    ?.let { BrowseType.ALBUM }
                    ?: BrowseType.PLAYLIST
            browseId.startsWith(LocalGroups.PREFIX) -> LocalGroups.typeOf(browseId) ?: fallback
            browseId.startsWith(OfflinePlaylists.PREFIX) -> BrowseType.PLAYLIST
            browseId.startsWith("UC") -> BrowseType.ARTIST
            browseId.startsWith("MPREb") || browseId.startsWith("VLOLAK") || browseId.startsWith("OLAK") -> BrowseType.ALBUM
            browseId.startsWith("VL") || browseId.startsWith("PL") -> BrowseType.PLAYLIST
            else -> fallback
        }
    }

    /**
     * A remote file library behind a `local:` page: how to list it and what
     * an empty listing says. One entry per library keeps the detail loader,
     * the refresher and the queue collector from each repeating the switch —
     * a third library adds one line here and nothing anywhere else.
     */
    private data class RemoteLibrary(
        val emptyRes: Int,
        val songs: suspend () -> List<Song>,
    )

    private fun remoteLibrary(browseId: String): RemoteLibrary? = when (browseId) {
        com.meth.music.data.webdav.WebDavConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.webdav_empty,
                com.meth.music.data.webdav.WebDavRepository::getSongs,
            )
        com.meth.music.data.smb.SmbConfig.BROWSE_ID ->
            RemoteLibrary(
                R.string.smb_empty,
                com.meth.music.data.smb.SmbRepository::getSongs,
            )
        else -> null
    }

    private suspend fun remoteSongsState(remote: RemoteLibrary): UiState<List<Song>> =
        com.meth.music.data.remote.RemoteListing.state(runCatching { remote.songs() }, text(remote.emptyRes))

    /**
     * Re-reads an open remote-library page after its server settings change.
     * A no-op when the page isn't open — the next visit lists fresh anyway.
     */
    private fun reloadRemoteDetail(browseId: String) {
        if (_detailStack.value.any { page -> page.browseId == browseId }) {
            reloadLocalDetail(browseId)
        }
    }

    fun openDetail(
        browseId: String,
        title: String,
        subtitle: String = "",
        thumbnailUrl: String? = null,
        type: BrowseType = BrowseType.OTHER,
        /** METH: songs already known (a playlist just made): shown at once, the real listing replaces them. */
        knownSongs: List<Song> = emptyList(),
    ) {
        // METH: an artist with no id (tapped on a Spotify album): found by name, on the
        // service the album came from (Settings → Artist pages), else on YouTube Music.
        if (browseId.isBlank() && type == BrowseType.ARTIST) {
            if (title.isBlank()) return
            val song = (_detailStack.value.lastOrNull()?.songs as? UiState.Success)?.data?.firstOrNull()
            if (song != null && openServiceArtistIfFrom(song, title)) return
            viewModelScope.launch {
                val pageId = YtMusicRepository.findArtistPageId(title).getOrNull() ?: return@launch
                openDetail(pageId, title, text(R.string.artist), null, BrowseType.ARTIST)
            }
            return
        }
        // METH: the artist page's "Liked songs" card (see ServiceArtistExtras).
        if (browseId.startsWith(SERVICE_LIKED_PREFIX)) {
            _detailStack.value.lastOrNull { it.serviceArtist?.artistId == browseId.removePrefix(SERVICE_LIKED_PREFIX) }
                ?.let(::openServiceLiked)
            return
        }
        // A fast double tap used to push two identical loading pages and launch
        // two identical browse requests. Besides wasting the connection, both
        // completions then raced to update every matching browse id in the
        // stack. The page is pushed synchronously, so this closes that window
        // without suppressing a deliberate revisit after the first page loads.
        if (_detailStack.value.lastOrNull()?.let {
                it.browseId == browseId && it.songs is UiState.Loading
            } == true
        ) return
        if (browseId.startsWith(SPOTIFY_PAGE_PREFIX)) {
            // Kilex: with the Spotify extension added, a Spotify playlist is its page, with its
            // save button and edit menus; the old read-only page is only for when it isn't there.
            val editor = ExtensionCalls.editor()
            if (editor != null) {
                val ref = ExtRef(editor.id, CardKind.PLAYLIST, browseId.removePrefix(SPOTIFY_PAGE_PREFIX))
                if (_detailStack.value.lastOrNull()?.let { it.browseId == ref.browseId && it.songs is UiState.Loading } == true) return
                openExtensionPage(ref, title, subtitle, thumbnailUrl)
            } else {
                openSpotifyPage(browseId, title, subtitle, thumbnailUrl)
            }
            return
        }
        ExtRef.parse(browseId)?.let { ref ->
            when (ref.kind) {
                CardKind.PLAYLIST, CardKind.ALBUM, CardKind.SHOW -> openExtensionPage(ref, title, subtitle, thumbnailUrl)
                // METH: an artist opens as its service shows it (Spotify's badges, discography and
                // popular songs); YouTube Music's page is the fallback when the service can't say.
                CardKind.ARTIST -> openExtensionArtist(ref, title, subtitle, thumbnailUrl)
                CardKind.PROFILE -> openExtensionProfile(ref.extensionId, ref.cardId.takeUnless { it == "me" })
                CardKind.SONG -> Unit // Played, not opened: see resolveExtensionSong.
            }
            return
        }
        val resolved = browseTypeOf(browseId, type)
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = resolved,
        )
        viewModelScope.launch {
            var sections = emptyList<HomeShelf>()
            // Callers that open an artist from a track — the player, the
            // long-press menu — only have that track's cover art and its full
            // credit ("A, B & C") to hand, so the page swaps in the artist's
            // own picture and name once they arrive.
            var artwork: String? = null
            var name: String? = null
            /**
             * The credit line, when the page had to supply its own.
             *
             * Only a link tapped outside the app arrives with neither — see
             * [com.meth.music.playback.MusicLink]. Every other caller was
             * looking at a card that already said this.
             */
            var credit: String? = null
            /** Set when the track list carries on past its first response. */
            var more: String? = null
            /** Tracks YouTube offers to round the playlist out — see [DetailPage.suggestedSongs]. */
            var suggested: List<Song> = emptyList()
            /** Whether this release is already saved — see [DetailPage.library]. */
            var library: LibraryState? = null
            /** YouTube's own "About" blurb — see [DetailPage.description]. */
            var description: String? = null
            /** Artist header stats — see [DetailPage.subscriberCountText]. */
            var subscriberCountText: String? = null
            var monthlyListenerCount: String? = null
            /** Whether this artist is subscribed to — see [DetailPage.subscription]. */
            var subscription: SubscriptionState? = null
            val localPlaylist = com.meth.music.data.spotify.LocalPlaylistStore.getPlaylist(browseId)
            val remote = remoteLibrary(browseId)
            // A release downloaded whole and opened by its YouTube id — the
            // Playlists shelf, a search hit — used to wait on the network for
            // tracks already on the device, and showed an error with no
            // connection at all. Its downloaded copy goes up first; the
            // online listing replaces it if and when that arrives.
            val onDevice = if (localPlaylist == null && remote == null && !browseId.startsWith("local:")) {
                downloadedCopyOf(browseId)
            } else {
                emptyList()
            }.ifEmpty { knownSongs }
            if (onDevice.isNotEmpty()) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId && it.songs is UiState.Loading) it.copy(songs = UiState.Success(onDevice)) else it
                }
            }
            if (localPlaylist != null) {
                name = localPlaylist.title
                credit = getApplication<Application>().getString(R.string.local_playlist_subtitle, localPlaylist.songs.size)
                artwork = localPlaylist.songs.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            }
            // Named by the store rather than by whatever opened it, which
            // may be a "Playing from" label from before a rename.
            OfflinePlaylists.get(browseId)?.let { name = it.title }
            val local = localPageState(browseId)
            // Reopened by id alone — the player's "Playing from" — a page off
            // the device arrives with only its title, and offline nothing from
            // YouTube or Apple ever lends it a cover. It takes the cover and
            // credit its own card had instead.
            if (local is UiState.Success) {
                val record = Downloads.recordIdOf(browseId)?.let { Downloads.collections.value[it] }
                val group = LocalGroups.groupOf(browseId, local.data)
                if (thumbnailUrl == null) artwork = record?.thumbnailUrl ?: group?.thumbnailUrl
                if (subtitle.isBlank()) credit = (record?.subtitle ?: group?.subtitle)?.ifBlank { null }
            }
            val state = when {
                local != null -> local
                resolved == BrowseType.ARTIST -> {
                    YtMusicRepository.artistPage(browseId).fold(
                        onSuccess = { page ->
                            sections = page.sections
                            artwork = page.thumbnailUrl
                            name = page.name
                            description = page.description
                            subscriberCountText = page.subscriberCountText
                            monthlyListenerCount = page.monthlyListenerCount
                            subscription = page.subscription
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here))
                            } else {
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
                else -> {
                    YtMusicRepository.browseSongs(browseId).fold(
                        onSuccess = { page ->
                            // Free here — the page that returned these rows is
                            // the one thing that states who made the playlist,
                            // so its own menu never has to go and ask. Recorded
                            // even when the listing came back empty.
                            page.owned?.let { setPlaylistOwned(browseId, it) }
                            if (page.faces.size > 1) updateDetail(browseId) { it.copy(collaborators = page.faces) }
                            // Only for the caller that had nothing: a card's own
                            // title is what the user just tapped, and must not
                            // be swapped for the header's wording underneath them.
                            page.header?.let { header ->
                                if (title.isBlank()) name = header.title
                                // Album cards often only carry the artist, while
                                // the page header also carries the release year.
                                // Prefer that richer line so the year appears
                                // directly below the artist on the album page.
                                if (resolved == BrowseType.ALBUM && header.subtitle.isNotBlank()) {
                                    credit = header.subtitle
                                } else if (subtitle.isBlank()) {
                                    credit = header.subtitle
                                }
                                if (thumbnailUrl == null) artwork = header.thumbnailUrl
                            }
                            description = page.description
                            if (page.songs.isEmpty()) {
                                UiState.Error(text(R.string.no_tracks_here))
                            } else {
                                more = page.continuation
                                suggested = page.suggested.withArtwork(thumbnailUrl ?: artwork)
                                library = page.library
                                UiState.Success(page.songs.withArtwork(thumbnailUrl ?: artwork))
                            }
                        },
                        onFailure = { UiState.Error(it.friendly()) },
                    )
                }
            }
            // Update by id — the user may have pushed another page meanwhile.
            // A page showing its downloaded copy takes only a real listing: a
            // failed or empty fetch leaves the downloaded tracks up.
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId &&
                    (it.songs is UiState.Loading || (onDevice.isNotEmpty() && state is UiState.Success))
                ) {
                    it.copy(
                        songs = state,
                        sections = sections,
                        thumbnailUrl = artwork ?: it.thumbnailUrl,
                        title = name ?: it.title,
                        subtitle = credit ?: it.subtitle,
                        suggestedSongs = suggested,
                        suggestedFrom = null,
                        continuation = more,
                        library = library,
                        description = description,
                        subscriberCountText = subscriberCountText,
                        monthlyListenerCount = monthlyListenerCount,
                        subscription = subscription,
                    )
                } else {
                    it
                }
            }
            // Only once the first page is on screen: [fillIn] appends to it,
            // and has nothing to append to before this.
            more?.let { fillIn(browseId, it, thumbnailUrl ?: artwork) }
        }
    }

    /**
     * A Spotify playlist opened as an ordinary playlist page.
     *
     * Spotify's rows go up as soon as they are read, each marked as still
     * waiting on its YouTube Music version (see [isMatchPending]); the matches
     * then arrive in order and swap the rows in place, so the page is usable
     * before the last song has been found.
     */
    private fun openSpotifyPage(browseId: String, title: String, subtitle: String, thumbnailUrl: String?) {
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = BrowseType.PLAYLIST,
        )
        viewModelScope.launch {
            val playlistId = browseId.removePrefix(SPOTIFY_PAGE_PREFIX)
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun setSongs(songs: UiState<List<Song>>) {
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(songs = songs) else it
                }
            }
            // The list only had a thumbnail; the full-size cover replaces it
            // once this page has asked for it.
            launch {
                val cover = runCatching { SpotifyLibrary.cover(playlistId) }.getOrNull() ?: return@launch
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(thumbnailUrl = cover) else it
                }
            }
            // Kilex: rows already matched before (SpotifyMatchCache) arrive filled in,
            // with no search; only the rest are matched below.
            val tracks = runCatching {
                SpotifyLibrary.tracks(playlistId) { soFar ->
                    setSongs(UiState.Success(soFar.map { it.asCachedOrPendingSong() }))
                }
            }.getOrElse {
                setSongs(UiState.Error(it.message ?: text(R.string.failed)))
                return@launch
            }
            if (tracks.isEmpty()) {
                setSongs(UiState.Error(text(R.string.spotify_empty_tracks)))
                return@launch
            }
            matchSpotifyRows(tracks, ::open) { rows -> setSongs(UiState.Success(rows)) }
        }
    }

    /**
     * Kilex: Spotify's [tracks] as rows, matched to their YouTube Music versions. Saved
     * matches fill in at once; the rest are searched a few at a time. [publish] gets the whole
     * list now, then in batches as matches land (a 500-row playlist redraws a few times a
     * second, not 500 times), then once more at the end. Stops searching once [open] is false.
     */
    private suspend fun matchSpotifyRows(
        tracks: List<SpotifyTrack>,
        open: () -> Boolean,
        publish: (List<Song>) -> Unit,
    ) {
        // Edited on the main thread only.
        val rows = tracks.map { it.asCachedOrPendingSong() }.toMutableList()
        publish(rows.toList())
        // METH: Spotify's own songs play from Spotify, so there is nothing to search; the first
        // song's file is looked up now, so a tap on Play starts it at once.
        rows.firstOrNull { com.meth.music.data.sources.ExtensionPlayback.isDirect(it) }?.externalId
            ?.let(com.meth.music.data.sources.ExtensionPlayback::prepare)
        val unmatched = rows.indices.filter { rows[it].isMatchPending }
        if (unmatched.isEmpty()) return
        var publishQueued = false
        fun publishSoon() {
            if (publishQueued) return
            publishQueued = true
            viewModelScope.launch {
                delay(SPOTIFY_ROW_PUBLISH_MS)
                publishQueued = false
                if (open()) publish(rows.toList())
            }
        }
        val gate = Semaphore(SPOTIFY_MATCH_PARALLELISM)
        coroutineScope {
            unmatched.forEach { index ->
                val track = tracks[index]
                launch {
                    gate.withPermit {
                        if (!open()) return@withPermit
                        val match = runCatching { SpotifyImporter.matchTrack(track) }.getOrNull()
                        rows[index] = match?.forSpotifyRow(track) ?: track.asMissingSong()
                        publishSoon()
                    }
                }
            }
        }
        if (open()) publish(rows.toList())
    }

    /**
     * Kilex: a playlist or album an extension gave. Its songs come over in slices (one answer
     * between two apps is kept small), each slice drawn as it lands, then they're matched to
     * their YouTube Music versions exactly like a Spotify playlist's rows ([matchSpotifyRows]).
     */
    /**
     * METH: an extension's artist page, drawn by the existing artist page: popular songs (matched to
     * play), discography shelves, About, and [ServiceArtistInfo]'s badges. When the extension
     * doesn't answer, the YouTube Music artist page of that name opens instead, as before.
     */
    private fun openExtensionArtist(ref: ExtRef, title: String, subtitle: String, thumbnailUrl: String?) {
        val browseId = ref.browseId
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = BrowseType.ARTIST,
            provider = Provider.EXTENSION,
        )
        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun update(change: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) change(it) else it }
            }
            val extension = ExtensionHost.find(ref.extensionId)
            val info = extension?.let { ExtensionCalls.artist(it, ref.cardId) }
            if (!open()) return@launch
            if (extension == null || info == null) {
                _detailStack.value = _detailStack.value.filterNot { it.browseId == browseId }
                val pageId = YtMusicRepository.findArtistPageId(title).getOrNull() ?: return@launch
                openDetail(pageId, title, subtitle, thumbnailUrl, BrowseType.ARTIST)
                return@launch
            }
            fun shelf(key: String, heading: String, cards: List<com.meth.music.extension.ExtCard>, round: Boolean = false) =
                cards.takeIf { it.isNotEmpty() }?.let { list ->
                    HomeShelf(
                        title = heading,
                        items = list.map { com.meth.music.extension.ExtensionContent.card(extension.id, extension.name, it) },
                        layout = if (round) ShelfLayout.ROUND else ShelfLayout.CARDS,
                        provider = Provider.EXTENSION,
                        sourceName = extension.name,
                        id = "${extension.id}/artist/$key",
                    )
                }
            val sections = listOfNotNull(
                shelf("latest", text(R.string.meth_latest_release), listOfNotNull(info.latest)),
                shelf("albums", text(R.string.albums), info.albums),
                shelf("singles", text(R.string.meth_singles_eps), info.singles),
                shelf("compilations", text(R.string.meth_compilations), info.compilations),
                shelf("appears", text(R.string.meth_appears_on), info.appearsOn),
                shelf("related", text(R.string.meth_fans_also_like), info.related, round = true),
            )
            val liked = likedOnService(extension, info.name)
            update {
                it.copy(
                    title = info.name,
                    thumbnailUrl = info.imageUrl ?: it.thumbnailUrl,
                    description = info.about,
                    sections = sections,
                    subscription = SubscriptionState(info.id, info.following),
                    serviceArtist = ServiceArtistInfo(
                        serviceName = extension.name,
                        verified = info.verified,
                        monthlyListeners = info.monthlyListeners,
                        rank = info.rank,
                        rankWindow = info.rankWindow,
                        likedSongs = liked,
                        artistId = info.id,
                    ),
                    plays = info.topSongs.map { s -> s.id }.zip(info.plays).filter { (_, n) -> n >= 0 }.toMap(),
                )
            }
            matchSpotifyRows(info.topSongs.map { it.asTrack() }, ::open) { rows -> update { it.copy(songs = UiState.Success(rows)) } }
        }
    }

    // ---- METH: actions that follow the source (a Spotify song gets Spotify's radio, artist and link) ----

    /** The extension whose service a song came from, when it has the song's id there. */
    private fun serviceOf(song: Song): com.meth.music.extension.InstalledExtension? =
        if (song.externalId == null || song.origin != Provider.EXTENSION) null
        else ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO).firstOrNull { it.connected }

    /** The service's name for a song that came from it ("Spotify"), else null: the menu then keeps YouTube Music's actions. */
    fun serviceNameOf(song: Song): String? = serviceOf(song)?.name

    /** Spotify's "Go to radio": opens the service's own radio playlist for a song or an artist. */
    fun goToServiceRadio(kind: CardKind, id: String, extensionId: String? = null) {
        viewModelScope.launch {
            val extension = extensionId?.let(ExtensionHost::find)
                ?: ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO).firstOrNull { it.connected }
                ?: return@launch
            val card = ExtensionCalls.radioCard(extension, kind, id)
            if (card == null) {
                android.widget.Toast.makeText(getApplication(), getApplication<Application>().getString(R.string.meth_radio_failed, extension.name), android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            openExtensionPage(ExtRef(extension.id, CardKind.PLAYLIST, card.id), card.title, card.subtitle, card.imageUrl)
        }
    }

    fun goToServiceRadio(song: Song) {
        val id = song.externalId ?: return
        goToServiceRadio(CardKind.SONG, id, serviceOf(song)?.id)
    }

    /**
     * METH: "Go to album" for a song from the service: its album there, found by name and artist.
     * Not found: YouTube Music's album ([fallback]) if the song has one.
     */
    fun openServiceAlbumOf(song: Song, fallback: (() -> Unit)?) {
        val extension = serviceOf(song)
        val album = song.albumName?.takeIf { it.isNotBlank() }
        if (extension == null || album == null) { fallback?.invoke(); return }
        val artist = song.artists.firstOrNull()?.name ?: song.artist.split(",", "&").first().trim()
        viewModelScope.launch {
            val cards = ExtensionCalls.searchOne(extension, "$album $artist", com.meth.music.extension.SearchKind.ALBUMS)
                ?.cards.orEmpty().filter { it.kind == CardKind.ALBUM }
            val found = cards.firstOrNull { it.title.equals(album, ignoreCase = true) && it.subtitle.contains(artist, ignoreCase = true) }
                ?: cards.firstOrNull { it.title.equals(album, ignoreCase = true) }
            if (found != null) openExtensionPage(ExtRef(extension.id, CardKind.ALBUM, found.id), found.title, found.subtitle, found.imageUrl)
            else fallback?.invoke()
        }
    }

    /** Opens a song's artist as its service shows it: [name] (else the first artist), found by name there. */
    fun openServiceArtistOf(song: Song, name: String? = null, service: com.meth.music.extension.InstalledExtension? = null) {
        val extension = service ?: serviceOf(song) ?: return
        val wanted = name?.takeIf { it.isNotBlank() } ?: song.artists.firstOrNull()?.name ?: song.artist.split(",", "&").first().trim()
        viewModelScope.launch {
            val found = ExtensionCalls.searchOne(extension, wanted, com.meth.music.extension.SearchKind.ARTISTS)
                ?.cards?.let { cards -> cards.firstOrNull { it.title.equals(wanted, ignoreCase = true) } ?: cards.firstOrNull() }
            if (found != null) {
                openExtensionArtist(ExtRef(extension.id, CardKind.ARTIST, found.id), found.title, "", found.imageUrl)
                return@launch
            }
            // The service didn't answer: YouTube Music's page for the name, rather than nothing.
            val pageId = YtMusicRepository.findArtistPageId(wanted).getOrNull() ?: return@launch
            openDetail(pageId, wanted, text(R.string.artist), null, BrowseType.ARTIST)
        }
    }

    /**
     * METH: the artist follows the song: a song that came from the extension's service (a
     * Spotify playlist's) opens the artist's page there, and true is returned; any other song
     * returns false and the caller opens YouTube Music's page as before.
     */
    fun openServiceArtistIfFrom(song: Song?, name: String? = null): Boolean {
        if (song == null) return false
        val fromService = serviceOf(song) != null
        // METH: Settings → Sources → "Artist pages open on".
        when (AppSettings.sourceSettings.value.artistPages) {
            com.meth.music.data.settings.ArtistPages.FOLLOW_SONG -> {
                if (!fromService) return false
                openServiceArtistOf(song, name)
            }
            com.meth.music.data.settings.ArtistPages.EXTENSION -> {
                val service = ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.RADIO).firstOrNull { it.connected }
                    ?: return false
                openServiceArtistOf(song, name, service)
            }
            com.meth.music.data.settings.ArtistPages.YOUTUBE_MUSIC -> {
                // A YouTube song: the caller opens YouTube Music's page as before.
                if (!fromService) return false
                val wanted = name?.takeIf { it.isNotBlank() } ?: song.artists.firstOrNull()?.name ?: song.artist.split(",", "&").first().trim()
                viewModelScope.launch {
                    val pageId = YtMusicRepository.findArtistPageId(wanted).getOrNull() ?: return@launch
                    openDetail(pageId, wanted, text(R.string.artist), null, BrowseType.ARTIST)
                }
            }
        }
        return true
    }

    /** The service's link for a song that came from it, else null (YouTube Music's link is used). */
    suspend fun serviceLinkOf(song: Song): String? {
        val extension = serviceOf(song) ?: return null
        return ExtensionCalls.link(extension, CardKind.SONG, song.externalId ?: return null)
    }

    /** The service's link for an extension page (playlist, album, artist, profile), else null. */
    suspend fun serviceLinkOf(browseId: String): String? {
        val ref = ExtRef.parse(browseId) ?: return null
        val extension = ExtensionHost.find(ref.extensionId) ?: return null
        return ExtensionCalls.link(extension, ref.kind, ref.cardId)
    }

    /** METH: "Spotify updated to 1.15", after an extension updated itself. */
    fun announceExtensionUpdates(updated: List<String>) {
        if (updated.isEmpty()) return
        val app = getApplication<Application>()
        android.widget.Toast.makeText(app, app.getString(R.string.meth_extension_updated, updated.joinToString(", ")), android.widget.Toast.LENGTH_LONG).show()
    }

    // ---- METH: people's profiles on the extension's service ----

    /**
     * Opens a person's profile ([userId] null: the listener's own) on the artist page's layout:
     * their picture and name, counts with Follow and Block, public playlists, who they follow and
     * who follows them; on the listener's own, their top songs and artists this month.
     */
    fun openExtensionProfile(extensionId: String? = null, userId: String? = null) {
        val extension = extensionId?.let(ExtensionHost::find)
            ?: ExtensionHost.serving(ExtensionFeature.RADIO).firstOrNull { it.connected }
            ?: return
        val browseId = ExtRef(extension.id, CardKind.PROFILE, userId ?: "me").browseId
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = if (userId == null) text(R.string.meth_your_profile) else "",
            subtitle = "",
            thumbnailUrl = null,
            songs = UiState.Loading,
            type = BrowseType.ARTIST,
            provider = Provider.EXTENSION,
        )
        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun update(change: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) change(it) else it }
            }
            val profile = ExtensionCalls.profile(extension, userId)
            if (!open()) return@launch
            if (profile == null) {
                update { it.copy(songs = UiState.Error(text(R.string.meth_profile_failed))) }
                return@launch
            }
            fun shelf(key: String, heading: String, cards: List<com.meth.music.extension.ExtCard>) =
                cards.takeIf { it.isNotEmpty() }?.let { list ->
                    HomeShelf(
                        title = heading,
                        items = list.map { ExtensionContent.card(extension.id, extension.name, it) },
                        layout = ShelfLayout.CARDS,
                        provider = Provider.EXTENSION,
                        sourceName = extension.name,
                        id = "${extension.id}/profile/$key",
                    )
                }
            val people = kotlinx.coroutines.coroutineScope {
                val following = async { ExtensionCalls.people(extension, profile.id, followers = false) }
                val followers = async { ExtensionCalls.people(extension, profile.id, followers = true) }
                following.await() to followers.await()
            }
            if (!open()) return@launch
            update {
                it.copy(
                    title = profile.name,
                    thumbnailUrl = profile.imageUrl,
                    sections = listOfNotNull(
                        shelf("top-artists", text(R.string.meth_top_artists_month), profile.topArtists),
                        shelf("playlists", text(R.string.meth_public_playlists), profile.playlists),
                        shelf("following", text(R.string.meth_following), people.first),
                        shelf("followers", text(R.string.meth_followers), people.second),
                    ),
                    serviceProfile = ServiceProfileInfo(
                        serviceName = extension.name,
                        userId = profile.id,
                        followers = profile.followers,
                        following = profile.following,
                        me = profile.me,
                        followed = profile.followed,
                        blocked = profile.blocked,
                    ),
                    songs = if (profile.topSongs.isEmpty()) UiState.Success(emptyList()) else it.songs,
                )
            }
            if (profile.topSongs.isNotEmpty()) {
                matchSpotifyRows(profile.topSongs.map { s -> s.asTrack() }, ::open) { rows -> update { it.copy(songs = UiState.Success(rows)) } }
            }
        }
    }

    /** Follows or stops following the person on the page [browseId]; put back if the service refuses. */
    fun toggleProfileFollow(browseId: String) = changeProfile(browseId, { it.copy(followed = !it.followed) }) { extension, info ->
        ExtensionCalls.follow(extension, com.meth.music.extension.ExtCard(info.userId, CardKind.PROFILE, ""), !info.followed)
    }

    /** Blocks or unblocks the person on the page [browseId] (the screen asks first). */
    fun toggleProfileBlock(browseId: String) = changeProfile(browseId, { it.copy(blocked = !it.blocked, followed = false) }) { extension, info ->
        ExtensionCalls.block(extension, info.userId, !info.blocked)
    }

    private fun changeProfile(
        browseId: String,
        change: (ServiceProfileInfo) -> ServiceProfileInfo,
        send: suspend (com.meth.music.extension.InstalledExtension, ServiceProfileInfo) -> Boolean,
    ) {
        val ref = ExtRef.parse(browseId) ?: return
        val before = _detailStack.value.firstOrNull { it.browseId == browseId }?.serviceProfile ?: return
        fun set(info: ServiceProfileInfo) {
            _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(serviceProfile = info) else it }
        }
        set(change(before))
        viewModelScope.launch {
            val extension = ExtensionHost.find(ref.extensionId)
            if (extension == null || !send(extension, before)) set(before)
        }
    }

    /** METH: the listener's liked songs on [extension] by [artist], from the copy of Liked Songs on the phone. */
    private suspend fun likedOnService(extension: com.meth.music.extension.InstalledExtension, artist: String): List<Song> {
        val liked = ExtensionCalls.cachedPage(getApplication(), extension.id, com.meth.music.extension.KilexSpotify.LIKED_ID)?.songs.orEmpty()
        val name = artist.trim()
        return liked.filter { song -> song.artist.split(",", "&").any { it.trim().equals(name, ignoreCase = true) } }
            .map { it.asTrack().asCachedOrPendingSong() }
    }

    /** METH: the artist page's "Liked songs" card: those songs as a page of their own, matched to play. */
    fun openServiceLiked(artistPage: DetailPage) {
        val info = artistPage.serviceArtist ?: return
        val browseId = "meth:liked-page:" + info.artistId
        if (_detailStack.value.any { it.browseId == browseId }) return
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = text(R.string.meth_liked_songs),
            subtitle = artistPage.title,
            thumbnailUrl = artistPage.thumbnailUrl,
            songs = UiState.Success(info.likedSongs),
            type = BrowseType.PLAYLIST,
            provider = Provider.EXTENSION,
        )
        viewModelScope.launch {
            val tracks = info.likedSongs.mapNotNull { s -> s.externalId?.let { id -> SpotifyTrack(id, s.title, s.artist, s.albumName, 0, s.thumbnailUrl) } }
            matchSpotifyRows(tracks, { _detailStack.value.any { it.browseId == browseId } }) { rows ->
                _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(songs = UiState.Success(rows)) else it }
            }
        }
    }

    private fun openExtensionPage(ref: ExtRef, title: String, subtitle: String, thumbnailUrl: String?) {
        val browseId = ref.browseId
        // METH: tapped twice (Go to song radio), the page is already on top: don't stack a copy.
        if (_detailStack.value.lastOrNull()?.browseId == browseId) return
        val saves = ref.kind == CardKind.ALBUM || ref.kind == CardKind.PLAYLIST
        _detailStack.value += DetailPage(
            browseId = browseId,
            title = title,
            subtitle = subtitle,
            thumbnailUrl = thumbnailUrl,
            songs = UiState.Loading,
            type = if (ref.kind == CardKind.ALBUM) BrowseType.ALBUM else BrowseType.PLAYLIST,
            provider = Provider.EXTENSION,
            // An extension release is saveable on its service; the cached library below
            // only fills in whether it is already saved. Waiting for that read (or for
            // the extension to be found) left the save button greyed out.
            library = if (saves && ref.cardId != com.meth.music.extension.KilexSpotify.LIKED_ID) {
                LibraryState(ref.cardId, false)
            } else null,
        )
        viewModelScope.launch {
            if (saves && ref.cardId != com.meth.music.extension.KilexSpotify.LIKED_ID) {
                val cached = ExtensionCalls.cachedLibrary(getApplication(), ref.extensionId).orEmpty()
                com.meth.music.extension.KilexSpotify.rememberLibrary(cached)
                val inLibrary = cached.any { it.id == ref.cardId }
                _detailStack.value = _detailStack.value.map {
                    if (it.browseId == browseId) it.copy(library = LibraryState(ref.cardId, inLibrary)) else it
                }
            }
        }
        viewModelScope.launch {
            fun open() = _detailStack.value.any { it.browseId == browseId }
            fun update(change: (DetailPage) -> DetailPage) {
                _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) change(it) else it }
            }
            fun setSongs(songs: UiState<List<Song>>) = update { it.copy(songs = songs) }
            val extension = ExtensionHost.find(ref.extensionId)
            if (extension == null) {
                setSongs(UiState.Error(text(R.string.kilex_extension_missing)))
                return@launch
            }
            if (ref.kind == CardKind.SHOW) {
                loadShowEpisodes(extension, ExtCard(ref.cardId, ref.kind, title, subtitle, thumbnailUrl), ::open, ::setSongs)
                return@launch
            }
            val card = ExtCard(ref.cardId, ref.kind, title, subtitle, thumbnailUrl)
            val context = getApplication<Application>()
            // METH: a shared Spotify playlist shows its people's faces, as YouTube's do.
            if (ref.kind == CardKind.PLAYLIST) launch {
                val faces = ExtensionCalls.playlistFaces(extension, ref.cardId)
                if (faces.size > 1 && open()) update { it.copy(collaborators = faces) }
            }
            // Opened before: drawn at once from the copy on the phone, matched from the saved
            // matches, while the extension is asked again quietly; it's only redrawn if it changed.
            val saved = ExtensionCalls.cachedPage(context, extension.id, ref.cardId)?.takeIf { it.songs.isNotEmpty() }
            if (saved != null) {
                saved.imageUrl?.let { cover -> update { it.copy(thumbnailUrl = cover) } }
                val savedTracks = saved.songs.map { it.asTrack() }
                val matching = launch { matchSpotifyRows(savedTracks, ::open) { rows -> setSongs(UiState.Success(rows)) } }
                val fresh = fetchWholeExtensionPage(extension, card) ?: return@launch
                if (!open()) return@launch
                ExtensionCalls.savePage(context, extension.id, ref.cardId, fresh)
                if (fresh.songs.map { it.id } == saved.songs.map { it.id }) return@launch
                matching.cancel()
                fresh.imageUrl?.let { cover -> update { it.copy(thumbnailUrl = cover) } }
                matchSpotifyRows(fresh.songs.map { it.asTrack() }, ::open) { rows -> setSongs(UiState.Success(rows)) }
                return@launch
            }
            val songsSeen = mutableListOf<com.meth.music.extension.ExtSong>()
            var coverSeen: String? = null
            val tracks = mutableListOf<SpotifyTrack>()
            var cursor: String? = null
            var slices = 0
            var failed = false
            do {
                val page = ExtensionCalls.page(extension, card, cursor)
                if (page == null) {
                    failed = tracks.isEmpty()
                    break
                }
                if (slices == 0) page.imageUrl?.let { cover -> coverSeen = cover; update { it.copy(thumbnailUrl = cover) } }
                songsSeen += page.songs
                tracks += page.songs.map { it.asTrack() }
                if (!open()) return@launch
                setSongs(UiState.Success(tracks.map { it.asCachedOrPendingSong() }))
                cursor = page.next
            } while (cursor != null && ++slices < EXTENSION_PAGE_MAX_SLICES)
            if (tracks.isEmpty()) {
                setSongs(UiState.Error(text(if (failed) R.string.kilex_extension_page_failed else R.string.spotify_empty_tracks)))
                return@launch
            }
            // Kept only when whole, so a later open never shows half a playlist as all of it.
            if (cursor == null) ExtensionCalls.savePage(context, extension.id, ref.cardId, ExtPage(title, subtitle, coverSeen, songsSeen.toList()))
            matchSpotifyRows(tracks, ::open) { rows -> setSongs(UiState.Success(rows)) }
        }
    }

    /**
     * METH: a podcast's episodes, slice by slice as they come. They play from the extension's
     * own audio ([ExtensionAudio]), so there is nothing to match on YouTube Music.
     */
    private suspend fun loadShowEpisodes(
        extension: InstalledExtension,
        card: ExtCard,
        open: () -> Boolean,
        setSongs: (UiState<List<Song>>) -> Unit,
    ) {
        val episodes = mutableListOf<Song>()
        var cursor: String? = null
        var slices = 0
        do {
            val page = ExtensionCalls.page(extension, card, cursor)
            if (page == null) {
                if (episodes.isEmpty()) setSongs(UiState.Error(text(R.string.kilex_extension_page_failed)))
                return
            }
            episodes += page.songs.map { episode ->
                Song(
                    videoId = com.meth.music.extension.ExtensionAudio.songId(extension.id, episode.id),
                    title = episode.title,
                    artist = episode.artist.ifBlank { card.title },
                    thumbnailUrl = episode.imageUrl ?: card.imageUrl,
                    durationText = episode.durationMs.takeIf { it > 0 }?.let { ms ->
                        val minutes = ms / 60000
                        if (minutes >= 60) "%d:%02d:%02d".format(minutes / 60, minutes % 60, ms / 1000 % 60)
                        else "%d:%02d".format(minutes, ms / 1000 % 60)
                    },
                    albumName = card.title,
                    origin = Provider.EXTENSION,
                )
            }
            if (!open()) return
            setSongs(if (episodes.isEmpty()) UiState.Error(text(R.string.spotify_empty_tracks)) else UiState.Success(episodes.toList()))
            cursor = page.next
        } while (cursor != null && ++slices < SHOW_EPISODE_SLICES)
    }

    /** Kilex: every slice of [card]'s songs as one page; null when the extension doesn't answer or it's cut short. */
    private suspend fun fetchWholeExtensionPage(extension: InstalledExtension, card: ExtCard): ExtPage? {
        val songs = mutableListOf<com.meth.music.extension.ExtSong>()
        var cover: String? = null
        var cursor: String? = null
        var slices = 0
        do {
            val page = ExtensionCalls.page(extension, card, cursor) ?: return null
            if (slices == 0) cover = page.imageUrl
            songs += page.songs
            cursor = page.next
        } while (cursor != null && ++slices < EXTENSION_PAGE_MAX_SLICES)
        if (cursor != null || songs.isEmpty()) return null
        return ExtPage(card.title, card.subtitle, cover, songs)
    }

    /**
     * The row for [this] Spotify track. METH: Spotify's own audio when it can play (no YouTube
     * search: Spotify songs play from Spotify); without it, its saved match, "no match", or
     * still matching.
     */
    private fun SpotifyTrack.asCachedOrPendingSong(): Song =
        com.meth.music.data.sources.ExtensionPlayback.direct(asPendingSong()) ?: when (val saved = SpotifyMatchCache.lookup(id)) {
            is SpotifyMatchCache.Lookup.Found -> saved.song.forSpotifyRow(this)
            SpotifyMatchCache.Lookup.Missing -> asMissingSong()
            SpotifyMatchCache.Lookup.Unknown -> asPendingSong()
        }

    // METH: the album stays Spotify's. The YouTube match can sit on another release (an a cappella
    // or live upload), so its album link is kept only when the names agree.
    private fun Song.forSpotifyRow(track: SpotifyTrack) =
        copy(
            thumbnailUrl = thumbnailUrl ?: track.imageUrl,
            externalId = track.id,
            origin = Provider.EXTENSION,
            albumName = track.album?.takeIf { it.isNotBlank() } ?: albumName,
            albumId = albumId?.takeIf { track.album.isNullOrBlank() || albumName.equals(track.album, ignoreCase = true) },
        )

    private fun SpotifyTrack.asMissingSong() =
        asPendingSong().copy(videoId = SPOTIFY_MISSING_PREFIX + id)

    private fun SpotifyTrack.asPendingSong() = Song(
        videoId = SPOTIFY_PENDING_PREFIX + id,
        title = title,
        artist = artist,
        thumbnailUrl = imageUrl,
        durationText = durationMs.takeIf { it > 0 }?.let { ms ->
            "%d:%02d".format(ms / 60000, ms / 1000 % 60)
        },
        albumName = album,
        externalId = id,
        origin = Provider.EXTENSION,
    )

    /**
     * Pushes one album, playlist or artist out of a device folder as a page of
     * its own, with the rows the folder already had in hand — so it opens on
     * its tracks rather than on a skeleton while the folder is read again.
     * [reloadLocalDetail] keeps it current from there, like any `local:` page.
     */
    fun openLocalGroup(group: LocalGroup) {
        if (_detailStack.value.lastOrNull()?.browseId == group.browseId) return
        _detailStack.value += DetailPage(
            browseId = group.browseId,
            title = group.title,
            subtitle = group.subtitle,
            thumbnailUrl = group.thumbnailUrl,
            songs = if (group.songs.isEmpty()) UiState.Error(text(R.string.no_tracks_here)) else UiState.Success(group.songs),
            type = group.type,
        )
    }

    /** Renames an open page in place — a device playlist, whose title is the store's. */
    fun retitleDetail(browseId: String, title: String) {
        if (title.isBlank()) return
        _detailStack.value = _detailStack.value.map { if (it.browseId == browseId) it.copy(title = title) else it }
    }

    fun reloadLocalDetail(browseId: String) {
        viewModelScope.launch {
            val state = localPageState(browseId) ?: return@launch
            _detailStack.value = _detailStack.value.map {
                if (it.browseId == browseId) {
                    it.copy(songs = state)
                } else it
            }
        }
    }

    /**
     * The listing behind a page whose tracks come from this device or a file
     * server rather than YouTube — a device folder, a release downloaded whole,
     * a playlist in the app's own store, a remote library, or one album or
     * artist grouped out of a folder — or null for every other page.
     *
     * The one place each of those is read, so opening a page, refreshing it
     * and queueing it from a menu can't disagree about what is on it.
     */
    private suspend fun localPageState(browseId: String): UiState<List<Song>>? {
        val context = getApplication<Application>()
        fun nonEmpty(songs: List<Song>, empty: () -> String): UiState<List<Song>> =
            if (songs.isEmpty()) UiState.Error(empty()) else UiState.Success(songs)

        if (OfflinePlaylists.isOfflinePlaylist(browseId)) {
            // A playlist deleted while its page was still reachable — from
            // "Playing from", say — is an empty page, not a YouTube lookup.
            val playlist = OfflinePlaylists.get(browseId) ?: return UiState.Error(text(R.string.no_tracks_here))
            return nonEmpty(LocalMediaRepository.present(context, playlist.songs)) {
                text(if (playlist.isLiked) R.string.offline_liked_empty else R.string.offline_playlist_empty)
            }
        }
        com.meth.music.data.spotify.LocalPlaylistStore.getPlaylist(browseId)?.let { playlist ->
            return nonEmpty(playlist.songs) { text(R.string.spotify_import_empty_playlist) }
        }
        remoteLibrary(browseId)?.let { return remoteSongsState(it) }
        LocalGroups.folderOf(browseId)?.let { folderId ->
            // Read off a fresh listing of the folder it came from: a grouping
            // has nothing of its own to read, and whatever the folder says
            // when it can't be listed is what this page says too.
            return when (val folder = localPageState(folderId)) {
                is UiState.Success -> nonEmpty(LocalGroups.songsOf(browseId, folder.data)) { text(R.string.no_tracks_here) }
                null -> UiState.Error(text(R.string.no_tracks_here))
                else -> folder
            }
        }
        return when {
            Downloads.recordIdOf(browseId) != null ->
                nonEmpty(downloadedPlaylist(browseId)) { text(R.string.downloaded_playlist_empty) }
            browseId == "local:downloads" ->
                nonEmpty(Downloads.getDownloadedSongs(context)) { "No downloaded tracks" }
            browseId == CACHE_FOLDER_BROWSE_ID -> cachedSongsState()
            browseId == "local:all" -> if (!LocalMediaRepository.hasStoragePermission(context)) {
                UiState.Error(text(R.string.storage_required_read))
            } else {
                nonEmpty(LocalMediaRepository.getLocalMusic(context)) { text(R.string.no_local_audio_found) }
            }
            else -> null
        }
    }

    /**
     * The tracks of the downloaded playlist [browseId] names that are still on
     * disk, in the order the playlist had.
     *
     * The download record already names those files, so opening this page must
     * not scan every unrelated download first. [Downloads.getCollectionSongs]
     * verifies only this collection and still collapses aliases that point to
     * the same saved file.
     *
     * Empty is the honest answer for a record whose files have all been deleted
     * from under it, and callers turn that into an empty-state message rather than
     * into a blank page.
     */
    private suspend fun downloadedPlaylist(browseId: String): List<Song> {
        val id = Downloads.recordIdOf(browseId) ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The downloaded copy of the release YouTube calls [browseId], if there
     * is one. A playlist is filed under whichever id it was downloaded from,
     * which may or may not carry the `VL` its page id does.
     */
    private suspend fun downloadedCopyOf(browseId: String): List<Song> {
        val bare = browseId.removePrefix("VL")
        val id = Downloads.collections.value.keys.firstOrNull { it.removePrefix("VL") == bare } ?: return emptyList()
        return Downloads.getCollectionSongs(getApplication(), id)
    }

    /**
     * The Cached songs folder: the YouTube tracks the song cache
     * is holding, most recently played first. See [AudioCache.cachedSongs].
     */
    private suspend fun cachedSongsState(): UiState<List<Song>> {
        val songs = AudioCache.cachedSongs().map { it.song }
        return if (songs.isEmpty()) UiState.Error(text(R.string.cached_songs_empty)) else UiState.Success(songs)
    }

    /**
     * Follows a detail page's continuations in the background, appending each
     * page to what is already being read.
     *
     * A playlist of a few hundred tracks is several round trips, and taking
     * them before showing anything meant a spinner for all of them. Growing
     * the list underneath the reader is also what makes it safe to keep
     * following continuations however deep the playlist runs — nobody is
     * waiting on the last one — so a playlist past YouTube's ~1000-track,
     * ten-page shelf still loads to the end instead of stopping there.
     *
     * Stops the moment the page leaves the stack: there is no one to append
     * for. A page that adds nothing new (below) is the other exit, for a feed
     * that loops back on itself instead of running dry.
     */
    private fun fillIn(browseId: String, token: String, artworkFallback: String?) {
        fillInJobs[browseId]?.cancel()
        fillInJobs[browseId] = viewModelScope.launch {
            // Publish and draw the first response before spending the shared
            // connection on page two. On a long playlist the continuation can
            // otherwise start in the same main-loop turn as the state update,
            // making a ready first screen feel as if it were still loading.
            delay(150)
            var next: String? = token
            while (next != null) {
                val token = next
                // One dropped request used to end the walk for good, leaving a
                // long playlist cut short on screen and in its menu (#1178).
                val fetched = retryingOrNull(FILL_IN_RETRIES_MS) {
                    YtMusicRepository.moreSongs(token).getOrNull()
                } ?: return@launch
                // Repository calls may finish after cancellation. Do not let
                // an in-flight UI page append after the playback service has
                // taken the continuation over.
                currentCoroutineContext().ensureActive()
                // The same page can be on the stack twice (opened again from
                // inside itself). One walk per browseId grows every copy; a
                // second walk replaces the first, so each copy merges by key
                // and only takes a token from a page that taught it something.
                val stack = _detailStack.value
                if (stack.none { it.browseId == browseId }) return@launch
                var progressed = false
                val updated = stack.map { current ->
                    if (current.browseId != browseId) return@map current
                    val existing = (current.songs as? UiState.Success)?.data ?: return@map current
                    val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
                    val added = fetched.songs
                        .filter { known.add(it.contextEntryKey()) }
                        .withArtwork(artworkFallback)
                    val knownVideoIds = (existing + added).mapTo(HashSet()) { it.videoId }
                    // Suggestions can arrive on a later page than the real
                    // tracks, once the playlist's own continuation runs dry —
                    // see parsePlaylistShelf — so they're tracked separately
                    // rather than folded into [known].
                    val knownSuggested = current.suggestedSongs.mapTo(HashSet()) { it.videoId }
                    val addedSuggested = fetched.suggested
                        .filter { it.videoId !in knownVideoIds && knownSuggested.add(it.videoId) }
                        .withArtwork(artworkFallback)
                    if (added.isEmpty() && addedSuggested.isEmpty()) return@map current
                    progressed = true
                    current.copy(
                        songs = UiState.Success(existing + added),
                        suggestedSongs = current.suggestedSongs + addedSuggested,
                        continuation = fetched.continuation,
                    )
                }
                // A page with nothing new for any copy means the feed has looped
                // back rather than run dry with a token still attached.
                if (!progressed) return@launch
                _detailStack.value = updated
                next = fetched.continuation
            }
        }.also { job ->
            job.invokeOnCompletion {
                if (fillInJobs[browseId] === job) fillInJobs.remove(browseId)
            }
        }
    }

    /**
     * Applies the service-owned canonical context to its matching open page.
     *
     * The service only materialises a small queue window, while its registry
     * keeps the complete canonical list. Mirroring that registry here avoids a
     * page that appears to stop growing as soon as playback starts.
     */
    private fun applyBoundedContextSnapshot(snapshot: BoundedContextRequests.Snapshot) {
        val browseId = snapshot.request.source.id ?: return
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return
        val page = stack[index]
        if (page.type != BrowseType.ALBUM && page.type != BrowseType.PLAYLIST) return
        // Exactly one loader walks the continuation. While the service owns
        // it the page's own fill-in stops; when the service gives up (or never
        // took it — a party, a Cast race) the page resumes from the newest token.
        if (snapshot.serviceOwned) {
            if (snapshot.continuationToken != null) fillInJobs.remove(browseId)?.cancel()
        } else if (snapshot.released && snapshot.continuationToken != null &&
            fillInJobs[browseId]?.isActive != true
        ) {
            fillIn(browseId, snapshot.continuationToken, page.thumbnailUrl)
        }
        val existing = (page.songs as? UiState.Success)?.data ?: return
        val known = existing.mapTo(HashSet()) { it.contextEntryKey() }
        val added = snapshot.songs
            .filter { known.add(it.contextEntryKey()) }
            .withArtwork(page.thumbnailUrl)
        // Never move the page's token backwards: a page whose own fill-in is
        // ahead of the service would otherwise hand a later tap a token for
        // songs it already has, which the registry rejects as a duplicate page.
        val continuation = if (snapshot.songs.size >= existing.size) snapshot.continuationToken else page.continuation
        if (added.isEmpty() && page.continuation == continuation) return
        _detailStack.value = stack.toMutableList().also {
            it[index] = page.copy(
                songs = UiState.Success(existing + added),
                continuation = continuation,
            )
        }
    }

    /**
     * Returns the newest page snapshot for a bounded playback handoff. The
     * page's own fill-in keeps running until the service reports that it has
     * taken the continuation over (see [applyBoundedContextSnapshot]); the
     * tap may yet go down another path, and cancelling here left the page
     * permanently cut short whenever it did.
     */
    fun takePlaybackContext(browseId: String): DetailPage? {
        val stack = _detailStack.value
        val index = stack.indexOfLast { it.browseId == browseId }
        if (index < 0) return null
        val mirrored = BoundedContextRequests.snapshot.value
            ?.takeIf { it.request.source.id == browseId }
        if (mirrored != null) {
            applyBoundedContextSnapshot(mirrored)
            return _detailStack.value.getOrNull(index)
        }
        return stack[index]
    }

    /**
     * An album's track listing doesn't repeat the cover on every row — the
     * page carries it once — so rows arrive with no artwork and stay blank
     * through to the queue and the notification. Fall back to the page's.
     */
    private fun List<Song>.withArtwork(fallback: String?): List<Song> {
        if (fallback == null) return this
        return map { if (it.thumbnailUrl == null) it.copy(thumbnailUrl = fallback) else it }
    }

    /**
     * Home and Explore cards don't say what they point at, and an artist
     * fetched as an album only yields the five songs on its landing page.
     * YouTube's browse ids are prefixed by kind, so use that.
     *
     * Public because the long-press menus ask the same question of a card
     * before offering to queue what is behind it — an artist is not a running
     * order, so it gets no queue actions.
     */
    fun browseTypeOf(browseId: String, fallback: BrowseType = BrowseType.OTHER): BrowseType =
        Companion.browseTypeOf(browseId, fallback)

    /**
     * Every track behind an album or playlist, handed to [onResult] once it is
     * all in.
     *
     * What a long-press on a card is acting on. A card has nothing but a browse
     * id — its page was never opened, so there is no track list anywhere to
     * read — and "add this album to the queue" means the whole album, so this
     * follows continuations to the end rather than taking the first page.
     *
     * Runs in [viewModelScope], not the caller's: the sheet the tap came from
     * closes immediately, and a three-hundred-track playlist must not be
     * abandoned halfway because of it.
     */
    fun collectSongs(
        browseId: String,
        artworkFallback: String? = null,
        title: String = "",
        subtitle: String = "",
        onResult: (Result<List<Song>>) -> Unit,
    ) {
        viewModelScope.launch {
            val result = if (ExtRef.parse(browseId) != null) {
                // Extension cards (Spotify playlists/albums) have no YouTube browse id; read their
                // rows from the extension and match them to YouTube copies the same way bulk download does.
                val item = ShelfItem(title, subtitle, artworkFallback, videoId = null, browseId = browseId)
                val songs = runCatching { songsOfCard(item, match = true) }.getOrNull()?.songs.orEmpty()
                if (songs.isNotEmpty()) Result.success(songs)
                else Result.failure(IllegalStateException(text(R.string.no_tracks_here)))
            } else when (val local = localPageState(browseId)) {
                is UiState.Success -> Result.success(local.data)
                is UiState.Error -> Result.failure(IllegalStateException(local.message))
                UiState.Loading -> Result.failure(IllegalStateException(text(R.string.no_tracks_here)))
                null -> YtMusicRepository.allSongs(browseId)
            }
            onResult(result.map { it.withArtwork(artworkFallback) })
        }
    }

    /** Pops one page; returns false when there was nothing to pop. */
    fun closeDetail(): Boolean {
        val stack = _detailStack.value
        if (stack.isEmpty()) return false
        _detailStack.value = stack.dropLast(1)
        navigator.onDetailStackShrunk(_detailStack.value.size)
        return true
    }

    /**
     * Loads the channel list, unless it is already in hand.
     *
     * @param force refetch even if it is — after a switch, since the list
     *   itself reports which channel is active.
     */
    fun loadChannels(force: Boolean = false) {
        if (!_signedIn.value) return
        if (_channelsLoading.value) return
        if (!force && _channels.value.isNotEmpty()) return
        viewModelScope.launch {
            _channelsLoading.value = true
            YtMusicRepository.accountChannels()
                .onSuccess {
                    _channels.value = it
                    persistDetectedProfiles(it)
                }
            _channelsLoading.value = false
        }
    }

    /**
     * Acts as [channel] from here on.
     *
     * Everything already on screen belongs to the channel being left — its
     * library, its hearts, its playlists — so the switch clears them and
     * refetches rather than letting the new identity's pages arrive one at a
     * time on top of the old one's.
     */
    fun selectChannel(channel: AccountChannel) {
        val accountId = _activeAccountId.value ?: return
        val profile = YouTubeProfile(
            profileId = profileId(channel.pageId, channel.dataSyncId, channel.name),
            name = channel.name, handle = channel.subtitle, avatar = channel.thumbnailUrl,
            pageId = channel.pageId, dataSyncId = channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        )
        selectProfile(accountId, profile.profileId, profile)
    }

    /**
     * A session lifted out of the in-app browser — a fresh sign-in, or the same
     * login now pointed at a different channel.
     *
     * One path for both because they differ in exactly one thing: whether the
     * cookie is new. What follows — adopt the identity the captured page
     * reported, remember it, and refetch everything that belongs to a listener
     * — is the same work either way.
     */
    fun onWebSession(
        session: CapturedSession,
        mode: WebSessionMode,
        onComplete: (Boolean) -> Unit = {},
    ) {
        if (!session.loggedIn) {
            onComplete(false)
            return
        }
        val oldAccountId = _activeAccountId.value
        val oldProfileId = _activeProfileId.value
        viewModelScope.launch {
            // Validate the exact cookie/profile pair before writing any of it.
            // The old implementation persisted first and unconditionally set
            // signedIn=true; a half-finished channel chooser therefore became
            // a durable broken "Personal" account.
            Innertube.cookie = session.cookie
            Innertube.adoptSessionScope(
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                visitorData = session.visitorData,
                clientVersion = session.clientVersion,
                loggedIn = true,
            )
            Innertube.selectChannel(session.pageId, session.dataSyncId, session.authUser)

            val account = withTimeoutOrNull(20_000L) {
                var result = YtMusicRepository.account()
                if (result.isFailure) {
                    delay(750L)
                    result = YtMusicRepository.account()
                }
                result.getOrNull()
            }
            if (account == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }

            // A channel switch is another identity under the same Google
            // login, never a new Google account. For a fresh sign-in, matching
            // a non-empty email upgrades the existing entry instead of adding
            // a duplicate after cookies rotate.
            val accountId = when (mode) {
                WebSessionMode.SWITCH_CHANNEL -> oldAccountId
                WebSessionMode.SIGN_IN -> authStore.sessions.firstOrNull {
                    account.email.isNotBlank() && it.email.equals(account.email, ignoreCase = true)
                }?.accountId ?: sessionId(session.cookie, null)
            }
            if (accountId == null) {
                restoreActiveSession(oldAccountId, oldProfileId)
                onComplete(false)
                return@launch
            }
            val previous = authStore.sessions.firstOrNull { it.accountId == accountId }
            val selectedProfileId = profileId(session.pageId, session.dataSyncId, account.name)
            val profile = YouTubeProfile(
                profileId = selectedProfileId,
                name = account.name,
                handle = account.email,
                avatar = account.thumbnailUrl,
                pageId = session.pageId,
                dataSyncId = session.dataSyncId,
                authUser = session.authUser,
                isBrandAccount = session.pageId != null,
            )
            val hasRealIdentity = profile.pageId != null || profile.dataSyncId != null
            val profiles = previous?.profiles.orEmpty().filterNot { known ->
                known.profileId == profile.profileId ||
                    (hasRealIdentity && known.profileId.startsWith("profile:"))
            } + profile
            val stored = GoogleAccountSession(
                accountId = accountId,
                cookie = session.cookie,
                name = account.name,
                email = account.email,
                profiles = profiles,
                activeProfileId = profile.profileId,
            )

            val wasSignedIn = _signedIn.value
            if (wasSignedIn) cacheCurrentListener()
            authStore.upsertSession(stored)
            authStore.cookie = session.cookie // legacy compatibility only
            _googleAccounts.value = authStore.sessions
            _activeAccountId.value = accountId
            _activeProfileId.value = profile.profileId
            _selectedChannelKey.value = profile.profileId
            _selectedChannelName.value = account.name
            _account.value = account
            _channels.value = emptyList()
            _signedIn.value = true

            // Every resolver verdict and personalised page belongs to the
            // identity that was active before validation succeeded.
            StreamResolver.onSessionChanged()
            if (wasSignedIn) clearListenerState()
            reloadForAccount()
            loadChannels(force = true)
            onComplete(true)
        }
    }

    /** Put request signing back exactly as it was after a rejected candidate. */
    private fun restoreActiveSession(accountId: String?, selectedProfileId: String?) {
        val account = authStore.sessions.firstOrNull { it.accountId == accountId }
        val profile = account?.profiles?.firstOrNull { it.profileId == selectedProfileId }
        Innertube.cookie = account?.cookie
        Innertube.selectChannel(profile?.pageId, profile?.dataSyncId, profile?.authUser)
    }

    /** Selects an identity without ever allowing a response to replace it. */
    fun selectProfile(accountId: String, selectedProfileId: String, supplied: YouTubeProfile? = null) {
        val source = _googleAccounts.value.firstOrNull { it.accountId == accountId } ?: return
        val profile = supplied ?: source.profiles.firstOrNull { it.profileId == selectedProfileId } ?: return
        if (accountId == _activeAccountId.value && profile.profileId == _activeProfileId.value) return
        cacheCurrentListener()
        val index = source.profiles.indexOfFirst { it.profileId == profile.profileId }
        val updatedProfiles = if (index >= 0) {
            source.profiles.toMutableList().apply { set(index, profile) }
        } else {
            source.profiles + profile
        }
        val updated = source.copy(
            profiles = updatedProfiles,
            activeProfileId = profile.profileId,
        )
        authStore.upsertSession(updated)
        authStore.select(accountId, profile.profileId)
        _googleAccounts.value = authStore.sessions
        _activeAccountId.value = accountId
        _activeProfileId.value = profile.profileId
        authStore.cookie = updated.cookie
        Innertube.cookie = updated.cookie
        Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
        _selectedChannelKey.value = profile.profileId
        _selectedChannelName.value = profile.name
        StreamResolver.onSessionChanged()
        clearListenerState(restoreCached = true)
        reloadForAccount()
    }

    /** Returns false at an edge, allowing the avatar to play its elastic cue. */
    fun stepProfile(forward: Boolean): Boolean {
        val target = adjacentProfile(_googleAccounts.value, _activeAccountId.value, _activeProfileId.value, forward)
            ?: return false
        selectProfile(target.first, target.second)
        return true
    }

    fun removeAccount(accountId: String) {
        val fallback = authStore.removeAccount(accountId)
        forgetListenerCache(accountId)
        _googleAccounts.value = authStore.sessions
        if (fallback == null) { signOut(); return }
        selectProfile(fallback.accountId, fallback.activeProfileId ?: fallback.profiles.firstOrNull()?.profileId ?: return)
    }

    /**
     * Switches the active account without deleting the one being left.
     *
     * Account A's credentials and persisted data stay in A's encrypted namespace;
     * A's volatile session (WebView cookies, listener cache, UI state, party
     * membership) is detached before B is activated, so B can never read or use
     * A's session. The transition is persisted so a process death in the middle
     * can be resumed on the next launch instead of leaving both accounts'
     * state interleaved.
     */
    fun switchAccount(targetAccountId: String) {
        if (targetAccountId.isBlank() || targetAccountId == _activeAccountId.value) return
        val target = authStore.sessions.firstOrNull { it.accountId == targetAccountId } ?: return
        // Checked before anything is detached: finding out there is no profile
        // to activate only after A's party, listener state and Google cookies
        // are gone would leave A half torn down and the journal replaying a
        // switch that can never complete.
        if (target.profiles.isEmpty()) return
        viewModelScope.launch {
            _accountSwitching.value = true
            val from = _activeAccountId.value
            authStore.beginTransition(from, targetAccountId)
            try {
                // Detach the account being left. Party membership is released
                // first so a switch cannot carry A's party into B's session.
                if (from != null) {
                    runCatching { com.meth.music.data.listentogether.ListenTogether.leaveParty() }
                    // Preserve A's cache under A's key so it restores on return;
                    // B cannot read it (different key) and the screen is cleared below.
                    cacheCurrentListener()
                    clearListenerState()
                    BrowserSession.clearGoogleCookies()
                }
                // Activate the target from its own stored state only.
                val session = authStore.sessions.first { it.accountId == targetAccountId }
                val profile = session.profiles.firstOrNull { it.profileId == session.activeProfileId }
                    ?: session.profiles.firstOrNull()
                if (profile == null) {
                    // Nothing to activate under; leave the transition recorded
                    // for recovery and bail out rather than half-activating.
                    return@launch
                }
                authStore.upsertSession(session.copy(activeProfileId = profile.profileId), activate = false)
                authStore.select(targetAccountId, profile.profileId)
                _googleAccounts.value = authStore.sessions
                _activeAccountId.value = targetAccountId
                _activeProfileId.value = profile.profileId
                authStore.cookie = session.cookie
                Innertube.cookie = session.cookie
                Innertube.selectChannel(profile.pageId, profile.dataSyncId, profile.authUser)
                _selectedChannelKey.value = profile.profileId
                _selectedChannelName.value = profile.name
                _signedIn.value = AuthStore.hasApiSid(session.cookie)
                StreamResolver.onSessionChanged()
                clearListenerState(restoreCached = true)
                reloadForAccount()
                authStore.clearTransition()
            } catch (e: Throwable) {
                // Transition stays recorded; recovery will resume or roll back.
                android.util.Log.e("METH", "account switch to $targetAccountId failed: ${e.message}")
            } finally {
                _accountSwitching.value = false
            }
        }
    }

    private fun recoverPendingAccountTransition() {
        val transition = authStore.pendingTransition() ?: return
        // Died after the target was activated but before the journal was
        // cleared: the switch is done. Without this, switchAccount(target)
        // returns early (already active) and the journal replays every launch.
        if (com.meth.music.auth.AccountTransitionRules.shouldClear(transition, _activeAccountId.value)) {
            authStore.clearTransition()
            return
        }
        val available = authStore.sessions.map { it.accountId }.toSet()
        viewModelScope.launch {
            when {
                com.meth.music.auth.AccountTransitionRules.isRecoverable(transition, available) -> {
                    // Resume activating the target; detach state was already cleared.
                    switchAccount(transition.to)
                }
                com.meth.music.auth.AccountTransitionRules.rollbackTarget(transition, available) != null -> {
                    val source = transition.from
                    authStore.clearTransition()
                    if (source != null && source in available) switchAccount(source)
                }
                else -> authStore.clearTransition()
            }
        }
    }

    private fun persistDetectedProfiles(channels: List<AccountChannel>) {
        val accountId = _activeAccountId.value ?: return
        val current = authStore.sessions.firstOrNull { it.accountId == accountId } ?: return
        val detected = channels.map { channel -> YouTubeProfile(
            profileId(channel.pageId, channel.dataSyncId, channel.name), channel.name, channel.subtitle,
            channel.thumbnailUrl, channel.pageId, channel.dataSyncId,
            isBrandAccount = channel.pageId != null,
        ) }
        // A profile captured before its channel existed carries a provisional,
        // name-hash id (see profileId()) rather than the pageId/dataSyncId Google
        // reports here once the channel is live. Once Google actually reports a
        // channel, that placeholder is stale — it would have been listed here
        // too if it still lacked real ids — and it's dropped rather than kept
        // alongside the identity it was standing in for. An empty response
        // (channel not created yet, or a transient miss) must never drop it.
        val stalePlaceholder = if (detected.isEmpty()) emptySet() else current.profiles
            .filter { it.profileId.startsWith("profile:") }
            .map { it.profileId }
            .toSet()
        // Keep the captured active identity if Google's endpoint temporarily
        // omits it; an empty/partial response must never erase a selection.
        val profiles = (current.profiles.filter { known ->
            known.profileId !in stalePlaceholder && detected.none { it.profileId == known.profileId }
        } + detected)
        val selected = when {
            current.activeProfileId != null && current.activeProfileId !in stalePlaceholder -> current.activeProfileId
            current.activeProfileId in stalePlaceholder -> detected.singleOrNull()?.profileId
            else -> null
        } ?: profiles.firstOrNull()?.profileId
        authStore.upsertSession(current.copy(profiles = profiles, activeProfileId = selected), activate = false)
        _googleAccounts.value = authStore.sessions
    }

    /**
     * Drops everything on screen that belongs to the identity being left.
     *
     * The hearts, the playlists and the library are all answers to "who is
     * asking", so keeping them across a switch shows the new channel the old
     * one's music until each page happens to be refetched.
     */
    private fun cacheCurrentListener() {
        val key = listenerKey() ?: return
        listenerCache[key] = ListenerSnapshot(
            _account.value, _library.value, _history.value, _playlists.value, _playlistOwned.value,
        )
    }

    private fun listenerKey(): String? = _activeAccountId.value?.let { accountId ->
        _activeProfileId.value?.let { profileId -> listenerCacheKey(accountId, profileId) }
    }

    /**
     * Drops what is cached for an account that is no longer signed in.
     *
     * The cache is in memory only, so this is not about the disk — it is about a
     * removed login's library, history and playlists staying readable in the
     * process after the account itself is gone. Removing an account is a
     * lifecycle boundary; the data behind it leaves with it.
     */
    private fun forgetListenerCache(accountId: String) {
        listenerCache.keys -= listenerCacheKeysOf(listenerCache.keys, accountId)
    }

    private fun clearListenerState(restoreCached: Boolean = false) {
        _account.value = null
        likedSyncJob?.cancel()
        LikeState.clear()
        _playlistsLoading.value = false
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        _library.value = UiState.Loading
        _history.value = UiState.Loading
        if (restoreCached) listenerCache[listenerKey()]?.let { cached ->
            _account.value = cached.account
            _library.value = cached.library
            _history.value = cached.history
            _playlists.value = cached.playlists
            _playlistOwned.value = cached.owned
        }
    }

    /**
     * Everything that is "the signed-in listener's", refetched.
     *
     * The scope comes first, and inside one coroutine rather than beside them:
     * which channel the session acts as decides what "the library" and "the
     * history" even refer to, so loading them first and scoping second shows
     * the listener the wrong account's music and then silently disagrees with
     * itself.
     */
    private fun reloadForAccount() {
        viewModelScope.launch {
            Innertube.ensureSessionScope()
            loadHome()
            loadLibrary()
            loadAccount()
            loadPlaylists()
        }
    }

    fun signOut() {
        // In a multi-account install, sign out removes only the current Google
        // session and restores another one. A legacy single-account install
        // retains the familiar full sign-out behaviour.
        val current = _activeAccountId.value
        if (current != null && authStore.sessions.size > 1) {
            removeAccount(current)
            return
        }
        viewModelScope.launch { runCatching { com.meth.music.data.listentogether.ListenTogether.leaveParty() } }
        authStore.signOut()
        listenerCache.clear()
        Innertube.cookie = null
        // The mirror image: verdicts reached with a session in hand say nothing
        // about what an anonymous walk will be told, and the clients stood down
        // for refusing the session deserve a fresh hearing without it.
        StreamResolver.onSessionChanged()
        _signedIn.value = false
        _account.value = null
        Innertube.selectChannel(null, null)
        _channels.value = emptyList()
        _selectedChannelKey.value = null
        _selectedChannelName.value = null
        _googleAccounts.value = emptyList()
        _activeAccountId.value = null
        _activeProfileId.value = null
        _library.value = UiState.Loading
        // Ratings and playlists belong to the account that just left; keeping
        // them would show the next signed-in user someone else's hearts.
        likedSyncJob?.cancel()
        LikeState.clear()
        _playlists.value = emptyList()
        _playlistOwned.value = emptyMap()
        ownershipInFlight.clear()
        _songMenu.value = null
        loadHome()
    }

    private fun Throwable.friendly(): String = when {
        message?.contains("resolve host", true) == true ||
            message?.contains("Unable to resolve", true) == true -> text(R.string.no_internet_connection)
        message?.contains("401") == true || message?.contains("403") == true ->
            text(R.string.youtube_request_rejected)
        else -> message ?: text(R.string.something_went_wrong)
    }

    private fun text(id: Int): String = getApplication<Application>().getString(id)
}

/** Waits before each retry of a page's fill-in, as the service's own loader waits. */
private val FILL_IN_RETRIES_MS = longArrayOf(2_000L, 5_000L, 15_000L)

/** [attempt], then again after each of [waitsMs] while it answers null; null if it never answers. */
internal suspend fun <T : Any> retryingOrNull(waitsMs: LongArray, attempt: suspend () -> T?): T? {
    attempt()?.let { return it }
    for (wait in waitsMs) {
        delay(wait)
        attempt()?.let { return it }
    }
    return null
}

/**
 * What one lyrics lookup for the playing track was made under. The order and
 * the syllable preference pick a different answer from the same providers, so
 * a change in either is a new lookup, as switching a source on or off is.
 */
/**
 * The in-memory listener cache is partitioned by identity.
 *
 * The account id comes first and the profile after it, so an account's entries are
 * exactly the keys carrying its `"<accountId>:"` prefix — which is what makes it
 * possible to drop one account's cached library without touching another's.
 */
internal fun listenerCacheKey(accountId: String, profileId: String): String = "$accountId:$profileId"

/** Every cache key still holding [accountId]'s listener data. */
internal fun listenerCacheKeysOf(keys: Collection<String>, accountId: String): List<String> =
    keys.filter { key -> key.startsWith("$accountId:") }

internal fun lyricsLookupKey(
    videoId: String,
    sources: Set<LyricsSource>,
    order: List<LyricsSource>,
    prioritizeSyllableSync: Boolean,
): List<Any> = listOf(videoId, sources, order, prioritizeSyllableSync)
