package com.meth.music.data.sources

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.util.Log
import com.meth.music.auth.EncryptedPrefs
import com.meth.music.data.TrackLog
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.permits
import com.meth.music.data.sources.addon.AddonClient
import com.meth.music.data.sources.addon.AddonException
import com.meth.music.data.sources.addon.AddonQualityOption
import com.meth.music.data.sources.addon.DetectedFormat
import com.meth.music.data.sources.addon.SourceFormats
import com.meth.music.data.settings.AudioQuality
import com.meth.music.playback.audio.LosslessOutput
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import java.util.UUID

/**
 * One configured source: which protocol, which index.
 *
 * Stored in encrypted prefs — [baseUrl] is a module index the user called
 * "for my private use", not something to leave sitting in plain-text
 * SharedPreferences on a device someone else might get into.
 */
@Serializable
data class SourceConfig(
    val id: String = UUID.randomUUID().toString(),
    val kind: SourceKind,
    /** What the user called it. Blank falls back to the server's host, or the kind's own label. */
    val label: String = "",
    val baseUrl: String = "",
    val enabled: Boolean = true,
    /**
     * The addon's `allowDownloads`, as its manifest last said. Stored rather
     * than asked each time so the answer is there without a request — see
     * [checkValidLossless] for why that matters.
     */
    val allowDownloads: Boolean = true,
    /**
     * The addon's `checkValidLossless`, as its manifest last said. Has to be
     * stored: the promise is that a gated addon is not contacted at all while
     * no lossless output is connected, and asking it for its manifest would
     * already break that. Refreshed whenever the manifest is next read.
     */
    val checkValidLossless: Boolean = false,
    /**
     * The addon's `quality` choices, as its manifest last said. Stored for the
     * same reason as [checkValidLossless]: the editor has to be able to list
     * them for a gated addon without contacting it.
     */
    val qualityOptions: List<AddonQualityOption> = emptyList(),
    /** Which of [qualityOptions] the user chose, or null for the first one listed. */
    val pickedQuality: String? = null,
    /**
     * Whether the addon's manifest declares `bitchordAuth`, as it last said;
     * null until it has been read. Addons that don't are out of date. They are
     * still searched and streamed from, without credentials, but the sources
     * screen flags them and tells the user to ask the developer to update.
     * Stored so the flag shows while the addon is down, and refreshed whenever
     * the manifest is next read.
     */
    val bitchordAuth: Boolean? = null,
) {
    /** The entry of [qualityOptions] in force: the pick while the addon still lists it, else its first. */
    val activeQuality: AddonQualityOption?
        get() = qualityOptions.firstOrNull { it.value == pickedQuality } ?: qualityOptions.firstOrNull()

    /**
     * Whether this source is shut out because it needs a lossless output that
     * isn't connected. METH never shuts an addon out for this: the addon still
     * plays on any phone speaker or headphones (D20).
     */
    val awaitsLosslessOutput: Boolean
        get() = false

    /**
     * Whether this is an addon known to be out of date: its manifest doesn't
     * declare `bitchordAuth`, or it has no manifest at all. Not yet knowing
     * (null) doesn't count. Only flagged, never gated on: see [bitchordAuth].
     */
    val needsAddonUpdate: Boolean
        get() = kind == SourceKind.ADDON && bitchordAuth == false

    /** What the manifest last said, without the parts of the config the user set. */
    internal fun withPolicyOf(other: SourceConfig) =
        copy(
            allowDownloads = other.allowDownloads,
            checkValidLossless = other.checkValidLossless,
            qualityOptions = other.qualityOptions,
            bitchordAuth = other.bitchordAuth,
        )

    /**
     * What the sources screen and the player show. Never blank. METH: only the name: an add-on
     * that puts its whole status in its name ("Name · 636/750 today · 29 days") shows "Name".
     */
    val displayName: String
        get() = shortSourceName(fullName)

    private val fullName: String
        get() = if (kind == SourceKind.EXTENSION) label.ifBlank { ExtensionSource.serviceName() ?: kind.label }
        else if (kind == SourceKind.MONOCHROME) label.ifBlank { kind.label } else label.ifBlank {
            baseUrl.takeIf { it.isNotBlank() }
                ?.let { runCatching { Uri.parse(it).host }.getOrNull() }
                ?: kind.label
        }

    /** Whether this has enough filled in to be worth contacting at all. */
    val isComplete: Boolean
        get() = !kind.needsServer || baseUrl.isNotBlank()
}

/**
 * The user's sources, always tried in the fixed order [SourceKind] declares:
 * their own addons first, then YouTube Music.
 *
 * [SourceKind.YOUTUBE] is seeded on first run and cannot be deleted, only
 * disabled — it needs no configuration, so a "remove" would delete something
 * the user could not then re-create by typing anything in, it would just be a
 * switch that hides itself. Addons are entirely optional: with none
 * configured, YouTube is the only active source on a fresh install.
 */
object SourceRegistry {

    private const val TAG = "METH"

    private lateinit var prefs: SharedPreferences

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Every configured source, enabled or not. */
    val configs = MutableStateFlow<List<SourceConfig>>(emptyList())

    /**
     * Built instances, keyed by config id, rebuilt whenever [configs] changes.
     *
     * Held rather than constructed per call so that a source with any warmed
     * state — a module whose index has already been fetched — keeps it across
     * tracks instead of re-probing on every resolve.
     */
    private var instances: Map<String, MusicSource> = emptyMap()

    fun init(context: Context) {
        // Same repair and degradation as AuthStore; see EncryptedPrefs.
        prefs = EncryptedPrefs.open(context, "bitchord_sources", "bitchord_sources_plain")

        val stored = prefs.getString(KEY_SOURCES, null)?.let(::decodeStored) ?: emptyList()
        // A stored JioSaavn entry (removed in METH) no longer decodes, so it drops out here.
        // METH: the stored list became the whole priority order (D44). Once, it is put in the
        // order the kinds used to force, so nothing plays differently until the listener moves it.
        val ordered = prefs.getBoolean(KEY_ORDER_V1, false)
        val after = sourcesForInit(stored).let { if (ordered) it else inPriority(it.sortedBy { c -> c.kind.rank }) }
        publish(after, persist = false)
        if (after != stored || !ordered) {
            prefs.edit()
                .putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), after))
                .remove(KEY_JIOSAAVN_OPT_IN_V1)
                .putBoolean(KEY_ORDER_V1, true)
                .apply()
        }
    }

    /**
     * Built-in seeding and one-time source migrations, kept pure for tests.
     */
    internal fun sourcesForInit(stored: List<SourceConfig>): List<SourceConfig> {
        // Seeded rather than persisted-on-first-write, so a build adding a new
        // built-in kind picks it up for existing installs too. SourceConfig's
        // default is the policy: YouTube on.
        val seeded = stored + BUILT_IN_KINDS
            .filter { kind -> stored.none { it.kind == kind } }
            // METH: Monochrome arrives off; the listener turns it on in Sources.
            .map { SourceConfig(kind = it, enabled = it != SourceKind.MONOCHROME) }

        // The retired built-in module is removed, while a custom module entered
        // by the user is preserved.
        return seeded
            .filterNot { it.kind == SourceKind.MODULE }
            .map { config ->
                when {
                    config.kind == SourceKind.YOUTUBE && !config.enabled -> config.copy(enabled = true)
                    // METH: Spotify's audio is always on (it was a switch; a song YouTube lacks
                    // always plays from Spotify, and Premium can pick it in Play from).
                    config.kind == SourceKind.EXTENSION && !config.enabled -> config.copy(enabled = true)
                    else -> config
                }
            }
    }

    /**
     * Decodes a stored source list one entry at a time rather than as a
     * single list, so one entry naming a kind this build no longer has —
     * left over from before a kind was retired — doesn't take every other
     * entry down with it. A strict `List<SourceConfig>` decode fails whole:
     * one bad enum value and the user's real, working module config is
     * silently gone along with it.
     */
    private fun decodeStored(raw: String): List<SourceConfig> {
        val elements = runCatching { json.parseToJsonElement(raw).jsonArray }
            .getOrElse { return emptyList() }
        return elements.mapNotNull { element ->
            runCatching { json.decodeFromJsonElement(SourceConfig.serializer(), element) }
                .onFailure { TrackLog.w(TAG, "dropping unreadable stored source: ${it.message}") }
                .getOrNull()
        }
    }

    /**
     * METH: the enabled sources, in the user's priority order.
     *
     * The user's standing choice and nothing else. Both playback and downloads
     * start here, so disabling an addon excludes it from both. A
     * stream is budgeted further by [activeForPlayback]; downloads deliberately
     * apply no connection-quality ceiling — see [SourceResolver.forDownload].
     */
    fun active(): List<MusicSource> {
        return enabledConfigs(configs.value)
            // Not in the walk at all while it would be refused anyway: an addon
            // that asked for a lossless output costs nothing — not even a timed
            // out search — while there isn't one. See [SourceConfig.checkValidLossless].
            .filterNot { it.awaitsLosslessOutput }
            // METH: the stored order is the priority, all of it (D44).
            .let(::inPriority)
            .mapNotNull { instances[it.id] }
    }

    /**
     * METH: [list] dragged into priority order. Spotify's own row moves among the others
     * (above YouTube Music it is tried for songs both services have), and sources the caller
     * did not mention stay in place after the moved ones.
     */
    internal fun priorityOrder(list: List<SourceConfig>, orderedIds: List<String>): List<SourceConfig> {
        if (list.size < 2) return list
        val byId = list.associateBy { it.id }
        val moved = orderedIds.distinct().mapNotNull(byId::get)
        val missed = list.filterNot { candidate -> moved.any { it.id == candidate.id } }
        return moved + missed
    }

    /**
     * METH: [list] as it is stored. That order is the priority, Spotify's audio included, so a
     * listener who puts the extension above YouTube Music gets Spotify's copy of a song both
     * services have — see [SourceResolver.substituteForYouTube].
     */
    internal fun inPriority(list: List<SourceConfig>): List<SourceConfig> = list

    /** METH: every source in the order it is tried, enabled or not (for the order lists). */
    fun ordered(): List<SourceConfig> = inPriority(configs.value)

    /**
     * [active], minus the addons whose manifest said `allowDownloads: 0`. A
     * download walks this instead, so the next source in line serves it.
     */
    fun activeForDownload(): List<MusicSource> =
        // METH: an extension's locked audio is never saved (it can't play without the service).
        active().filter { it.kind != SourceKind.EXTENSION && config(it.configId)?.allowDownloads != false }

    /** Why an enabled addon has no part in downloads right now — see [addonsLeftOutOfDownloads]. */
    enum class DownloadExclusion {
        /** Its manifest says `allowDownloads: 0`. */
        DOWNLOADS_NOT_ALLOWED,

        /** It asks for a lossless output (`checkValidLossless`) and none is connected. */
        NEEDS_LOSSLESS_OUTPUT,
    }

    /**
     * The enabled addons [activeForDownload] leaves out, and why.
     *
     * Both are the addon's own rules, and both used to be applied in silence: a
     * listener with an addon connected watched downloads arrive from YouTube
     * with nothing to say the addon had been passed over on purpose.
     * The second is the one that catches people out — the phone speaker and
     * ordinary Bluetooth don't count as lossless outputs.
     */
    fun addonsLeftOutOfDownloads(): List<Pair<SourceConfig, DownloadExclusion>> =
        enabledConfigs(configs.value)
            .filter { it.kind == SourceKind.ADDON }
            .mapNotNull { config ->
                when {
                    !config.allowDownloads -> config to DownloadExclusion.DOWNLOADS_NOT_ALLOWED
                    config.awaitsLosslessOutput -> config to DownloadExclusion.NEEDS_LOSSLESS_OUTPUT
                    else -> null
                }
            }

    /**
     * Records what an addon's manifest said about downloads, lossless output
     * and its quality choices, if it changed.
     *
     * Does not rebuild the source the way an edit does — see [configuredBy] —
     * because nothing about where it points has changed, and this is called
     * from inside that source's own requests.
     */
    fun updatePolicy(
        configId: String,
        allowDownloads: Boolean,
        checkValidLossless: Boolean,
        qualityOptions: List<AddonQualityOption>,
        bitchordAuth: Boolean,
    ) {
        val current = config(configId) ?: return
        if (current.allowDownloads == allowDownloads &&
            current.checkValidLossless == checkValidLossless &&
            current.qualityOptions == qualityOptions &&
            current.bitchordAuth == bitchordAuth
        ) {
            return
        }
        TrackLog.d(
            TAG,
            "${current.displayName}: manifest now says allowDownloads=$allowDownloads " +
                "checkValidLossless=$checkValidLossless qualityOptions=${qualityOptions.map { it.value }} " +
                "bitchordAuth=$bitchordAuth",
        )
        publish(
            configs.value.map {
                if (it.id == configId) {
                    it.copy(
                        allowDownloads = allowDownloads,
                        checkValidLossless = checkValidLossless,
                        qualityOptions = qualityOptions,
                        bitchordAuth = bitchordAuth,
                    )
                } else {
                    it
                }
            },
        )
    }

    /**
     * Records that an addon is out of date because it has no usable manifest,
     * and so cannot declare `bitchordAuth`. The other stored policy is left as
     * it was: there is nothing new to replace it with.
     */
    fun markAddonOutdated(configId: String) {
        val current = config(configId) ?: return
        if (current.bitchordAuth == false) return
        TrackLog.d(TAG, "${current.displayName}: no usable manifest, so it can't declare bitchordAuth")
        publish(configs.value.map { if (it.id == configId) it.copy(bitchordAuth = false) else it })
    }

    /** The common eligibility gate used by playback and download source walks. */
    internal fun enabledConfigs(configs: List<SourceConfig>): List<SourceConfig> =
        configs.filter { it.enabled && it.isComplete }

    /**
     * [active], minus the sources the ceiling on the connection in hand does
     * not pay for — see [AudioQuality.permits].
     *
     * Every path that starts or plans a *stream* asks this rather than
     * [active], so the Wi-Fi and mobile-data rungs stay two independent
     * answers to "what does this minute cost" and switching networks switches
     * between them. Downloads deliberately keep asking [active]: what a saved
     * file is worth is [DownloadQuality][com.meth.music.data.settings.DownloadQuality]'s
     * question, and when it may be fetched is
     * [AppSettings.wifiOnlyDownloads][com.meth.music.data.settings.AppSettings.wifiOnlyDownloads]'s.
     */
    fun activeForPlayback(): List<MusicSource> {
        val ceiling = AppSettings.effectiveAudioQuality
        return active().filter { ceiling.permits(it.kind) }
    }

    /**
     * Whether a stream [configId] served may still be played under the ceiling
     * in force — the same test as [activeForPlayback], asked of a stream that
     * was found earlier, under whatever ceiling applied then.
     *
     * Null or unknown is a yes: a stream that names no source is YouTube's own,
     * and YouTube is permitted on every rung.
     */
    fun permitsForPlayback(
        configId: String?,
        ceiling: AudioQuality = AppSettings.effectiveAudioQuality,
    ): Boolean {
        val kind = configId?.let { config(it)?.kind } ?: return true
        return ceiling.permits(kind)
    }

    fun instance(configId: String): MusicSource? = instances[configId]

    fun config(configId: String): SourceConfig? = configs.value.firstOrNull { it.id == configId }

    /**
     * Drops completed addon track answers for an explicit quality retry.
     *
     * Empty responses are normally legitimate and cached, but an addon whose
     * upstream was temporarily down can express that outage as HTTP 200 with
     * no rows. The listener pressing "Upgrade quality" is an explicit request
     * to ask again now, not to repeat that cached answer or a previously issued
     * stream URL. In-flight calls stay shared so a quick second press cannot
     * duplicate work already on the wire.
     */
    fun clearCompletedAddonTrackCalls() {
        instances.values
            .filterIsInstance<AddonSource>()
            .forEach(AddonSource::clearCompletedTrackCalls)
    }

    // ── Editing ─────────────────────────────────────────────────────────

    /**
     * METH: a new source goes just above the song's own service, so it is used at once; the
     * listener can move it anywhere after.
     */
    fun add(config: SourceConfig) {
        val list = configs.value
        val youtube = list.indexOfFirst { it.kind == SourceKind.YOUTUBE }
        val added = config.tidied()
        publish(if (youtube < 0) list + added else list.take(youtube) + added + list.drop(youtube))
    }

    fun update(config: SourceConfig) =
        config.tidied().let { tidied ->
            publish(configs.value.map { if (it.id == tidied.id) tidied else it })
        }

    /**
     * Meth: the listener picks an addon's audio quality. Downloads follow it too, so a file is
     * saved at the quality chosen here: Hi-Res and CD lossless keep the lossless file, high
     * fidelity takes the best lossy stream, and a data saver pick saves small files.
     */
    fun pickQuality(configId: String, option: com.meth.music.data.sources.addon.AddonQualityOption?) {
        val config = config(configId) ?: return
        update(config.copy(pickedQuality = option?.value))
        downloadQualityFor(option?.let { "${it.value} ${it.label}" })?.let(com.meth.music.data.settings.AppSettings::setDownloadQuality)
    }

    /** Which download rung an addon's quality label means; null when it doesn't say. */
    internal fun downloadQualityFor(label: String?): com.meth.music.data.settings.DownloadQuality? {
        val text = label?.lowercase() ?: return null
        return when {
            listOf("hi-res", "hires", "hi_res", "lossless", "flac", "atmos", "24-bit", "16-bit", "cd").any { it in text } ->
                com.meth.music.data.settings.DownloadQuality.LOSSLESS
            listOf("saver", "low", "96", "128").any { it in text } -> com.meth.music.data.settings.DownloadQuality.STANDARD
            listOf("high", "320", "aac", "mp3", "fidelity").any { it in text } -> com.meth.music.data.settings.DownloadQuality.HIGH
            else -> null
        }
    }

    /**
     * The config as it should be stored, rather than as it was typed.
     *
     * Only addons have anything to tidy, and only their URL: the two forms
     * people paste — the addon's root and its `manifest.json` — address the
     * same server, and storing them as typed makes two configs that behave
     * identically look different on screen and compare unequal in
     * [configuredBy], which would rebuild a warm source over a cosmetic edit.
     * Normalising here rather than in the editor keeps it true for every caller
     * and not just the one with a text field.
     */
    private fun SourceConfig.tidied(): SourceConfig =
        if (kind == SourceKind.ADDON) copy(baseUrl = AddonClient.normalizeBase(baseUrl)) else this

    fun remove(configId: String) {
        val target = config(configId) ?: return
        if (target.kind in BUILT_IN_KINDS) return
        publish(configs.value.filterNot { it.id == configId })
    }

    /**
     * Turns one source on or off.
     *
     * YouTube is not switchable and silently ignores a request to disable it.
     * It is the only source that can supply a home feed, radio or related
     * tracks, and nothing else holds the full catalogue — switching it off
     * doesn't even stop it being played, because a YouTube-queued track whose
     * substitutes all miss still falls back to it. A switch that cannot honour
     * its own off position is worse than no switch, so it isn't offered one:
     * see [SourcesScreen][com.meth.music.ui.screens.SourcesScreen].
     */
    fun setEnabled(configId: String, enabled: Boolean) {
        if (!enabled && config(configId)?.kind.let { it == SourceKind.YOUTUBE || it == SourceKind.EXTENSION }) return
        publish(configs.value.map { if (it.id == configId) it.copy(enabled = enabled) else it })
    }

    /**
     * Puts the sources in [orderedIds], which is the order they will be tried in (D44).
     *
     * The stored list *is* the priority order and needs no rank field to carry it. Every source
     * can move, Spotify's audio too: above YouTube Music it is asked for a song before YouTube's
     * copy is played.
     *
     * Ids that name nothing are dropped and sources the caller forgot to mention are appended, so
     * a list that has moved on since the drag started reorders what it can rather than deleting
     * the rest.
     */
    fun reorder(orderedIds: List<String>) {
        val reordered = priorityOrder(configs.value, orderedIds)
        if (reordered.map { it.id } == configs.value.map { it.id }) return
        publish(reordered)
    }

    /** METH: [configId] first, so it is tried first for every song (a pick in Play from). */
    fun moveToTop(configId: String) {
        reorder(listOf(configId) + configs.value.map { it.id })
    }

    private fun publish(next: List<SourceConfig>, persist: Boolean = true) {
        configs.value = next
        // Rebuilt against the previous map so that an untouched source keeps
        // the instance it already had, rather than being replaced by an
        // identical-but-cold one every time an unrelated row is toggled.
        val previous = instances
        instances = next.associate { config ->
            val existing = previous[config.id]?.takeIf { it.configuredBy(config) }
            config.id to (existing ?: build(config))
        }
        // Whatever the rebuild above left behind, told so. An addon that was
        // edited or removed is holding a manifest, a set of search answers and
        // a handful of stream URLs that all describe the server it used to
        // point at, and its client's own scope keeps them alive whether or not
        // anything still references the source. Serving one of those afterwards
        // would be answering a question about the old address with the new one
        // selected.
        previous.values.filterNot { it in instances.values }
            .filterIsInstance<AddonSource>()
            .forEach { it.release() }
        // Same for a module source: its interpreters and guest scopes outlive the instance.
        previous.values.filterNot { it in instances.values }
            .filterIsInstance<ModuleSource>()
            .forEach { it.release() }
        if (persist && ::prefs.isInitialized) {
            prefs.edit()
                .putString(KEY_SOURCES, json.encodeToString(ListSerializer(SourceConfig.serializer()), next))
                .apply()
        }
    }

    /**
     * Works out what is at [url] and returns a config that speaks to it, or a
     * refusal saying what was found instead.
     *
     * This is what makes the editor accept "any JSON" rather than one shape.
     * The kind is *detected* rather than chosen up front: pasting an addon's
     * root, an addon's `manifest.json`, or a module index all end here, and
     * which [MusicSource] gets built is decided by what the server actually
     * returned. Anything recognised but unplayable — an extension registry, a
     * manifest that cannot stream — comes back as a failure carrying a line
     * written for the person reading it.
     *
     * [existing] is carried through so editing a saved source keeps its id and
     * its on/off state; a new source gets a fresh config.
     */
    suspend fun identify(url: String, existing: SourceConfig? = null): Result<SourceConfig> {
        val detected = SourceFormats.identify(url).getOrElse { return Result.failure(it) }
        return when (detected) {
            is DetectedFormat.Addon -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.ADDON)).copy(
                    kind = SourceKind.ADDON,
                    baseUrl = detected.baseUrl,
                    label = detected.manifest.displayName,
                    allowDownloads = detected.manifest.downloadsAllowed,
                    checkValidLossless = detected.manifest.requiresLosslessOutput,
                    qualityOptions = detected.manifest.qualityOptions,
                    bitchordAuth = detected.manifest.requiresBitChordAuth,
                    // The address may now name a different addon, whose list
                    // this pick was never on.
                    pickedQuality = existing?.pickedQuality?.takeIf { picked ->
                        detected.manifest.qualityOptions.any { it.value == picked }
                    },
                ),
            )
            is DetectedFormat.ModuleIndex -> Result.success(
                (existing ?: SourceConfig(kind = SourceKind.CUSTOM_MODULE)).copy(
                    kind = SourceKind.CUSTOM_MODULE,
                    // The index URL itself, not a base: a module index is the
                    // document, where an addon's manifest only points at one.
                    baseUrl = detected.url,
                    label = existing?.label.orEmpty(),
                    qualityOptions = emptyList(),
                    pickedQuality = null,
                ),
            )
            is DetectedFormat.Unsupported -> Result.failure(AddonException(detected.reason))
        }
    }

    /**
     * The already-configured source pointing at [url], if there is one.
     *
     * Compared after [identify] has run rather than on the raw text, which is
     * what makes this catch the cases worth catching: an addon's root and its
     * `manifest.json` are the same server typed two ways, and both normalise to
     * one base before they reach here. A trailing slash, a `MANIFEST.JSON`, and
     * a host in a different case are all the same source too.
     *
     * [exceptId] is the source being edited, which is not its own duplicate —
     * without it, saving an existing addon without touching its URL would
     * refuse itself.
     */
    fun duplicateOf(url: String, exceptId: String? = null): SourceConfig? {
        val wanted = canonicalUrl(url)
        if (wanted.isEmpty()) return null
        return configs.value.firstOrNull { it.id != exceptId && canonicalUrl(it.baseUrl) == wanted }
    }

    /**
     * A URL reduced to the form two spellings of the same address share.
     *
     * Scheme and host are lowercased because they are case-insensitive; the
     * path deliberately is not, because on this protocol the path can carry a
     * user's token and two tokens differing only in case are two different
     * credentials. Falls back to the trimmed text when the URL will not parse,
     * so a malformed entry still compares equal to itself.
     */
    private fun canonicalUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
        val path = parsed.encodedPath.trimEnd('/')
        val query = parsed.encodedQuery?.let { "?$it" }.orEmpty()
        return "${parsed.scheme}://${parsed.host}${if (parsed.port != defaultPort(parsed.scheme)) ":${parsed.port}" else ""}$path$query"
    }

    private fun defaultPort(scheme: String) = if (scheme == "https") 443 else 80

    /**
     * Health-checks a config that hasn't been saved — what the editor's Test
     * button asks.
     *
     * Built fresh and thrown away rather than routed through [instances],
     * which hold the *stored* config: testing one of those would report on the
     * old address, which is precisely the state the user is in the middle of
     * correcting.
     */
    suspend fun probeCandidate(config: SourceConfig): SourceHealth = build(config).health()

    private fun build(config: SourceConfig): MusicSource = when (config.kind) {
        SourceKind.ADDON -> AddonSource(config)
        // Same protocol, same implementation — the kinds differ only in rank.
        SourceKind.CUSTOM_MODULE -> ModuleSource(config)
        SourceKind.MODULE -> ModuleSource(config)
        SourceKind.YOUTUBE -> YouTubeSource(config)
        SourceKind.MONOCHROME -> MonochromeSource(config)
        SourceKind.EXTENSION -> ExtensionSource(config)
    }

    /**
     * Whether an already-built instance still matches its stored config —
     * false after an edit that changes where it points, which is exactly when
     * the warm instance must be thrown away. The manifest switches are left
     * out: they change no address, and a source reads them live from here.
     */
    private fun MusicSource.configuredBy(config: SourceConfig): Boolean =
        this is ConfigBacked && this.config.withPolicyOf(config) == config

    /** Implemented by sources that carry their [SourceConfig], so [publish] can tell a real edit from a no-op. */
    internal interface ConfigBacked {
        val config: SourceConfig
    }

    // ── Track identity ──────────────────────────────────────────────────

    /**
     * A source-backed track's id, as it travels through the queue.
     *
     * Packed into the existing [Song.videoId][com.meth.music.data.model.Song.videoId]
     * rather than added beside it: that field is the app's media id everywhere —
     * the queue, the notification, the history, the like state — and a second
     * identity field would have to be threaded through every one of them, with
     * each place that forgot silently falling back to treating the track as
     * YouTube's.
     */
    fun trackKey(configId: String, trackId: String) = "$PREFIX$configId$SEPARATOR$trackId"

    /** The `(configId, trackId)` inside a [trackKey], or null if this is an ordinary YouTube id. */
    fun parseTrackKey(key: String): Pair<String, String>? = SourceTrackKeys.parse(key)

    /** The playback URI for a source-backed track; [PlaybackService] resolves it at open time. */
    fun trackUri(configId: String, trackId: String): String =
        Uri.Builder()
            .scheme("bitchord")
            .authority("source")
            .appendQueryParameter("s", configId)
            .appendQueryParameter("t", trackId)
            .build()
            .toString()

    /** METH: Monochrome ships too (off until turned on), seeded for existing installs as well. */
    private val BUILT_IN_KINDS = listOf(SourceKind.MONOCHROME, SourceKind.YOUTUBE, SourceKind.EXTENSION)

    /** METH: the extension audio source's config (seeded, on by default), for its Settings switch. */
    fun extensionAudio(): SourceConfig? = configs.value.firstOrNull { it.kind == SourceKind.EXTENSION }


    private const val KEY_SOURCES = "sources"

    /** METH: set once the stored list was put in the old fixed order (D44). */
    private const val KEY_ORDER_V1 = "order_is_priority_v1"
    /** Left over from METH's JioSaavn opt-in; removed on start-up. */
    private const val KEY_JIOSAAVN_OPT_IN_V1 = "jiosaavn_opt_in_v1"
    private const val PREFIX = "src:"
    private const val SEPARATOR = "::"
}

/** METH: a source's name without the status some add-ons add after it, and never very long. */
internal fun shortSourceName(name: String): String {
    val first = name.split(" · ", " | ", " — ").first().trim().ifBlank { name.trim() }
    return if (first.length <= 28) first else first.take(27).trimEnd() + "…"
}
