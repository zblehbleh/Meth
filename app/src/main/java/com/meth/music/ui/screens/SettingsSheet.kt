package com.meth.music.ui.screens

import com.meth.music.ui.motion.methFlingBehavior
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import com.meth.music.ui.icons.SfIcons
import android.content.Context
import androidx.annotation.StringRes
import android.content.Intent
import android.media.AudioFormat
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.VerticalAlignBottom
import androidx.compose.material.icons.rounded.VerticalAlignCenter
import androidx.compose.material.icons.rounded.VerticalAlignTop
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.Cached
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.Wifi
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import com.meth.music.data.lyrics.translationLanguageName
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import com.meth.music.ui.components.IosSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import kotlin.math.abs
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.viewinterop.AndroidView
import com.meth.music.AppIcon
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.meth.music.ui.components.PillSegmentedControl
import com.meth.music.ui.lockscreen.LockScreenAccess
import com.meth.music.ui.components.isGlassSupported
import com.meth.music.ui.components.languageDisplayNameRes
import com.meth.music.ui.components.MessageState
import com.meth.music.ui.components.SearchField
import com.meth.music.ui.components.thumbnailBorder
import com.meth.music.ui.performance.resolvePerformanceRefreshRate
import com.meth.music.ui.performance.supportedPerformanceRefreshRates
import com.meth.music.data.model.Account
import com.meth.music.data.LocalMediaRepository
import com.meth.music.data.NerdStats
import com.meth.music.data.scrobbling.LastFM
import com.meth.music.data.listentogether.ListenTogether
import com.meth.music.data.settings.AppSettings
import com.meth.music.data.settings.OutputPcmMode
import com.meth.music.data.settings.BitPerfectMode
import com.meth.music.playback.AudioOutputStatus
import com.meth.music.playback.audio.bitperfect.BitPerfectOutput
import com.meth.music.data.settings.AutomixPerformanceMode
import com.meth.music.playback.smart.AutomixModels
import com.meth.music.R
import com.meth.music.data.sources.DeviceCodecs
import com.meth.music.data.settings.AudioQuality
import com.meth.music.data.settings.DownloadQuality
import com.meth.music.data.settings.ThemeMode
import com.meth.music.data.settings.AppFont
import com.meth.music.data.settings.PlayerTheme
import com.meth.music.data.stats.Backup
import com.meth.music.playback.AudioCache
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import java.util.Locale

/**
 * Grouped settings, in the shape phones have taught people to expect: inset
 * cards of rows, a leading glyph per row, the current value on the right, and a
 * plain-language footer under any group whose effect isn't obvious from its
 * title. Anything with more than two choices opens a sheet rather than pushing
 * a row of chips into the layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    /** The window's width, for the gates that depend on it. */
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onAccountScrobbling: () -> Unit,
    /** METH: Settings → Connected apps → Discord. */
    onDiscord: () -> Unit = {},
    onEqualizer: () -> Unit,
    onOpenReplay: () -> Unit,
    /** Opens [DriveBackupScreen], under Backup and Restore. */
    onDriveBackup: () -> Unit,
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onSources: () -> Unit,
    /** Kilex: Settings → Extensions. */
    onExtensions: () -> Unit = {},
    /** Kilex: Content Preferences → Customise Home (the rows, their order, the hidden ones). */
    onCustomiseHome: () -> Unit = {},
    onListenTogether: () -> Unit,
    onSpotifyCanvasAuth: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    /**
     * Asks before [mode] is turned on: it hands volume to the DAC at full
     * scale. Shown in the app's frosted alert, which needs the app's blur.
     */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    /** Asks before a DAC with no settable volume may play at full scale. */
    onConfirmFixedVolume: () -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    /**
     * The category this page is, or null for the main page — which lists the
     * categories rather than their rows, until something is typed into its
     * search field.
     */
    section: SettingsCategory? = null,
    /** Opens one category as a page of its own. */
    onOpenSection: (SettingsCategory) -> Unit = {},
    /** Opens a choice with more options than its row can show, as a page. */
    onOpenChoice: (SettingsChoiceKind) -> Unit = {},
) {
    val context = LocalContext.current

    val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
    val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
    val metered by AppSettings.meteredConnection.collectAsStateWithLifecycle()
    val crossfade by AppSettings.crossfadeSeconds.collectAsStateWithLifecycle()
    val smartFade by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val automixModels by AutomixModels.state.collectAsStateWithLifecycle()
    val automixPerformance by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
    val skipSilence by AppSettings.skipSilence.collectAsStateWithLifecycle()
    val sleepTimerFadeOut by AppSettings.sleepTimerFadeOut.collectAsStateWithLifecycle()
    val dolbyAtmos by AppSettings.dolbyAtmos.collectAsStateWithLifecycle()
    val directSourceStream by AppSettings.directSourceStream.collectAsStateWithLifecycle()
    val sourcePriorityGraceMs by AppSettings.sourcePriorityGraceMs.collectAsStateWithLifecycle()
    // A property of the hardware, so it is read once rather than remembered
    // against a key that can never change — see [DeviceCodecs.playsDolbyAtmos],
    // which caches the codec-list walk for the life of the process.
    val dolbyAtmosSupported = DeviceCodecs.playsDolbyAtmos
    val spatialAudio by AppSettings.spatialAudio.collectAsStateWithLifecycle()
    val nerdStats by AppSettings.showNerdStats.collectAsStateWithLifecycle()
    val bestPart by AppSettings.showBestPart.collectAsStateWithLifecycle()
    val comments by AppSettings.showComments.collectAsStateWithLifecycle()
    val listenTogetherButton by AppSettings.showListenTogetherButton.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val disableBlendEffects by AppSettings.disableBlendEffects.collectAsStateWithLifecycle()
    val liquidGlass by AppSettings.liquidGlass.collectAsStateWithLifecycle()
    val glassPerformance by AppSettings.glassPerformance.collectAsStateWithLifecycle()
    val progressiveBlur by AppSettings.progressiveBlur.collectAsStateWithLifecycle()
    val liquidGlassSupported = isGlassSupported()
    val lyricsBlur by AppSettings.lyricsBlur.collectAsStateWithLifecycle()
    val animatedCanvas by AppSettings.animatedCanvas.collectAsStateWithLifecycle()
    val canvasOverCellular by AppSettings.canvasOverCellular.collectAsStateWithLifecycle()
    val signatureApiEnabled by AppSettings.signatureApiEnabled.collectAsStateWithLifecycle()
    val signatureApiUrl by AppSettings.signatureApiUrl.collectAsStateWithLifecycle()
    val fullBleedArtwork by AppSettings.fullBleedArtwork.collectAsStateWithLifecycle()
    val fullBleedDetailArtwork by AppSettings.fullBleedDetailArtwork.collectAsStateWithLifecycle()
    val showTotalDuration by AppSettings.showTotalDuration.collectAsStateWithLifecycle()
    val playerTheme by AppSettings.playerTheme.collectAsStateWithLifecycle()
    val syncedLyrics by AppSettings.syncedLyrics.collectAsStateWithLifecycle()
    val hideLyricsPreview by AppSettings.hideLyricsPreview.collectAsStateWithLifecycle()
    val translationLanguage by AppSettings.translationLanguage.collectAsStateWithLifecycle()
    val theme by AppSettings.themeMode.collectAsStateWithLifecycle()
    val appFont by AppSettings.appFont.collectAsStateWithLifecycle()
    val sessionId by AppSettings.audioSessionId.collectAsStateWithLifecycle()
    val outputPcmMode by AppSettings.outputPcmMode.collectAsStateWithLifecycle()
    val preferUsbDac by AppSettings.preferUsbDac.collectAsStateWithLifecycle()
    val bitPerfectMode by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
    val bitPerfectStatus by BitPerfectOutput.status.collectAsStateWithLifecycle()
    val bitPerfectReady by BitPerfectOutput.ready.collectAsStateWithLifecycle()
    val dacVolume by BitPerfectOutput.hardwareVolume.collectAsStateWithLifecycle()
    val usbAllowFixedVolume by AppSettings.usbAllowFixedVolume.collectAsStateWithLifecycle()
    val convertForLimitedDac by AppSettings.convertForLimitedDac.collectAsStateWithLifecycle()
    val loudnessNormalization by AppSettings.loudnessNormalization.collectAsStateWithLifecycle()
    val loudnessOffOnSpeaker by AppSettings.loudnessOffOnSpeaker.collectAsStateWithLifecycle()
    val outputStatus by AudioOutputStatus.current.collectAsStateWithLifecycle()
    val playingFormat by NerdStats.current.collectAsStateWithLifecycle()
    val playingDolbyAtmos = playingFormat?.isDolbyAtmos == true
    val cacheLimitBytes by AppSettings.audioCacheLimitBytes.collectAsStateWithLifecycle()
    val showCacheFolder by AppSettings.showCacheFolder.collectAsStateWithLifecycle()
    val downloadQuality by AppSettings.downloadQuality.collectAsStateWithLifecycle()
    val wifiOnlyDownloads by AppSettings.wifiOnlyDownloads.collectAsStateWithLifecycle()
    val exportDownloads by AppSettings.exportDownloads.collectAsStateWithLifecycle()
    val syncDownloadedPlaylists by AppSettings.syncDownloadedPlaylists.collectAsStateWithLifecycle()
    val downloadLikedSongs by AppSettings.downloadLikedSongs.collectAsStateWithLifecycle()
    val stopOnTaskRemoved by AppSettings.stopOnTaskRemoved.collectAsStateWithLifecycle()
    val hideVolumeBar by AppSettings.hideVolumeBar.collectAsStateWithLifecycle()
    val hideStatusBarInPlayer by AppSettings.hideStatusBarInPlayer.collectAsStateWithLifecycle()
    val lockScreenPlayer by AppSettings.lockScreenPlayer.collectAsStateWithLifecycle()
    val lockScreenWhenPaused by AppSettings.lockScreenWhenPaused.collectAsStateWithLifecycle()
    val hideSongStatus by AppSettings.hideSongStatus.collectAsStateWithLifecycle()
    val showQueueHistory by AppSettings.showQueueHistory.collectAsStateWithLifecycle()
    val resumeCard by AppSettings.resumeCard.collectAsStateWithLifecycle()
    val swipeToPlayNext by AppSettings.swipeToPlayNext.collectAsStateWithLifecycle()
    val dontRepeatSuggestions by AppSettings.dontRepeatSuggestions.collectAsStateWithLifecycle()
    val preferMusicOnly by AppSettings.preferMusicOnly.collectAsStateWithLifecycle()
    val squareVideoThumbnails by AppSettings.squareVideoThumbnails.collectAsStateWithLifecycle()
    val hideRecents by AppSettings.hideRecents.collectAsStateWithLifecycle()
    val hideHomeVideos by AppSettings.hideHomeVideos.collectAsStateWithLifecycle()
    val hideTopPicks by AppSettings.hideTopPicks.collectAsStateWithLifecycle()
    val hideHomeMoods by AppSettings.hideHomeMoods.collectAsStateWithLifecycle()
    val hideHomeMoodChips by AppSettings.hideHomeMoodChips.collectAsStateWithLifecycle()
    val hideHomeBackdrop by AppSettings.hideHomeBackdrop.collectAsStateWithLifecycle()
    val homeLayout by AppSettings.homeLayout.collectAsStateWithLifecycle()
    val smartVersionAlignment by AppSettings.smartVersionAlignment.collectAsStateWithLifecycle()
    val filterNonMusicAudio by AppSettings.filterNonMusicAudio.collectAsStateWithLifecycle()
    val localMusicFolderUri by AppSettings.localMusicFolderUri.collectAsStateWithLifecycle()
    val highPerformanceMode by AppSettings.highPerformanceMode.collectAsStateWithLifecycle()
    val performanceRefreshRate by AppSettings.performanceRefreshRate.collectAsStateWithLifecycle()
    val currentDisplay = LocalView.current.display
    val supportedRefreshRates = remember(currentDisplay) {
        currentDisplay.supportedPerformanceRefreshRates()
    }
    val selectedPerformanceRefreshRate = remember(currentDisplay, performanceRefreshRate) {
        currentDisplay.resolvePerformanceRefreshRate(performanceRefreshRate)
    }
    // The stored choice is left alone. Saving the resolved rate here replaced a rate the user
    // picked on a display that supports it the moment Settings opened on one that does not
    // (DeX, a cover screen), and going back did not restore it.

    // Scrobbling states
    val lastfmEnabled by AppSettings.lastfmEnabled.collectAsStateWithLifecycle()
    val lastfmUsername by AppSettings.lastfmUsername.collectAsStateWithLifecycle()
    val lastfmSessionKey by AppSettings.lastfmSessionKey.collectAsStateWithLifecycle()
    val lastfmScrobbleEnabled by AppSettings.lastfmScrobbleEnabled.collectAsStateWithLifecycle()
    val lastfmNowPlayingEnabled by AppSettings.lastfmNowPlaying.collectAsStateWithLifecycle()
    val scrobbleMinDuration by AppSettings.scrobbleMinDuration.collectAsStateWithLifecycle()
    val scrobbleDelayPercent by AppSettings.scrobbleDelayPercent.collectAsStateWithLifecycle()
    val scrobbleDelaySeconds by AppSettings.scrobbleDelaySeconds.collectAsStateWithLifecycle()
    val listenBrainzEnabled by AppSettings.listenBrainzEnabled.collectAsStateWithLifecycle()
    val listenBrainzToken by AppSettings.listenBrainzToken.collectAsStateWithLifecycle()

    val replayGenres by AppSettings.replayGenres.collectAsStateWithLifecycle()

    // Read here so the row can say "In a party · ABC123" rather than making
    // somebody open the screen to find out whether they are still in one.
    val party by ListenTogether.state.collectAsStateWithLifecycle()

    // Filters the rows below — see [SettingsSearch]. Blank shows everything,
    // exactly as if the field weren't there.
    // Saveable so a search survives a trip into one of the pages it found.
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // What the last export or import did, shown on the row that did it rather
    // than as a toast: a backup is the one action here whose outcome nobody can
    // check by looking at the app afterwards. Held per direction, or an import's
    // result reports itself under the word "Export".
    var exportStatus by remember { mutableStateOf<String?>(null) }
    var importStatus by remember { mutableStateOf<String?>(null) }
    var confirmImport by remember { mutableStateOf(false) }
    var showEncryptedExport by remember { mutableStateOf(false) }
    var pendingExportOptions by remember { mutableStateOf(Backup.ExportOptions()) }
    var pendingImportPassword by remember { mutableStateOf<String?>(null) }
    var confirmClearSongCache by remember { mutableStateOf(false) }
    var confirmDeleteAutomixModel by remember { mutableStateOf(false) }
    var showPerformanceWarning by remember { mutableStateOf(false) }
    var dacRowsOpen by rememberSaveable { mutableStateOf(false) }
    var showPerformanceConfirmation by remember { mutableStateOf(false) }
    val backupScope = rememberCoroutineScope()

    val batterySettingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        showPerformanceConfirmation = true
    }
    val localMusicFolderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { folder ->
        if (folder == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                folder,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        AppSettings.setLocalMusicFolderUri(folder.toString())
    }

    /**
     * Both halves go through the system document picker rather than a path of
     * this app's own choosing. That is what puts the file somewhere the user can
     * actually find it — Drive, Files, a folder they already back up — and it
     * means neither direction needs a storage permission, since the grant
     * arrives with the document they picked.
     */
    val exportPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { target ->
        if (target == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            exportStatus = Backup.exportTo(context, target, pendingExportOptions).fold(
                onSuccess = { months ->
                    context.getString(R.string.export_succeeded, context.countOfMonths(months))
                },
                onFailure = {
                    context.getString(R.string.export_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { source ->
        if (source == null) return@rememberLauncherForActivityResult
        backupScope.launch {
            importStatus = Backup.importFrom(context, source, pendingImportPassword).fold(
                onSuccess = {
                    context.getString(R.string.import_succeeded, context.countOfMonths(it.months), it.from)
                },
                onFailure = {
                    context.getString(R.string.import_failed, it.message ?: context.getString(R.string.unknown_error))
                },
            )
        }
    }
    var showListenBrainzTokenDialog by remember { mutableStateOf(false) }
    var showGigCityDialog by remember { mutableStateOf(false) }
    var showIpodCustomize by remember { mutableStateOf(false) }
    var showBlockedGenresDialog by remember { mutableStateOf(false) }
    val gigCity by AppSettings.gigCity.collectAsStateWithLifecycle()
    val blockedGenres by com.meth.music.data.settings.AppSettings.blockedGenres.collectAsStateWithLifecycle()
    var showLastfmLoginDialog by remember { mutableStateOf(false) }
    var spicySettings by remember { mutableStateOf(false) }
    var lockScreenSettings by remember { mutableStateOf(false) }
    val scrobbleScope = rememberCoroutineScope()

    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    // Made fresh on every pass rather than remembered: it tallies the rows
    // that answered to the query, and that tally has to start from zero each
    // time the query changes.
    //
    // A category page shows all of its rows, so it searches for nothing. The
    // main page searches every category at once: typed into, it lays out the
    // rows that answer from all of them, as the single page Settings once was.
    val search = SettingsSearch(
        if (section == null) searchQuery else "",
        inPage = section != null,
        pageTitle = section?.let { stringResource(it.title) },
        // METH: on the main page a search lists where each setting lives; a tap opens that
        // page and flashes the setting there (SettingsJump).
        onJump = if (section == null && searchQuery.isNotBlank()) {
            { category, key ->
                SettingsJump.target.value = key
                onOpenSection(category)
            }
        } else null,
    )
    val searching = section == null && searchQuery.isNotBlank()
    fun shows(category: SettingsCategory) = section == category || searching

    // What is left after a keystroke is a different list, and the offset the
    // last one was scrolled to means nothing in it.
    val scrollState = rememberSaveable(saver = ScrollState.Saver) { ScrollState(0) }
    var isFirstSearchComposition by remember { mutableStateOf(true) }
    LaunchedEffect(searchQuery) {
        if (isFirstSearchComposition) {
            // Skip the initial composition — on Activity recreation, and on
            // coming back from a page opened here: rememberSaveable already
            // restored the scroll position and the query it belongs to.
            isFirstSearchComposition = false
        } else {
            isFirstSearchComposition = false
            scrollState.scrollTo(0)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState, flingBehavior = methFlingBehavior())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(section?.title ?: R.string.settings), section?.let { stringResource(it.lead) })
        // METH: Customise Library is a page of its own content (CustomiseLibraryScreen.kt).
        if (section == SettingsCategory.LIBRARY) CustomiseLibraryContent()
        if (section == SettingsCategory.NAV_BAR) NavBarSettingsContent()
        // METH: kept from the old page; the main page list and the Storage page read them.
        val sourcesExtension = remember { com.meth.music.extension.ExtensionHost.serving(com.meth.music.extension.ExtensionFeature.SEARCH).firstOrNull()?.name }
        val cacheUnlimited = cacheLimitBytes == AppSettings.UNLIMITED_CACHE_LIMIT_BYTES
        // The slider's last stop, one step past the largest fixed size, is
        // "Unlimited" — see [AppSettings.setAudioCacheLimitBytes].
        val cacheLimitMb = if (cacheUnlimited) CACHE_UNLIMITED_STOP_MB else (cacheLimitBytes / (1024 * 1024)).toInt()
        val unlimitedLabel = stringResource(R.string.song_cache_unlimited)
        val cacheLimitLabel = if (cacheUnlimited) unlimitedLabel else formatCacheSize(cacheLimitMb)
        if (section == null) {
            // METH: the round search pill; tapped and empty, it offers recent and popular searches.
            var searchFocused by remember { mutableStateOf(false) }
            SettingsSearchPill(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onFocus = { searchFocused = it },
                modifier = Modifier.padding(start = GROUP_INSET, end = GROUP_INSET, bottom = 4.dp),
            )
            if (searchFocused && searchQuery.isBlank()) SettingsSearchSuggestions(onPick = { searchQuery = it })
            // METH: four small tiles, one tap each (SettingsQuick.kt).
            val quickShown by AppSettings.quickPanelShown.collectAsStateWithLifecycle()
            if (quickShown && !searching && !(searchFocused && searchQuery.isBlank())) {
                SettingsQuickPanel(onJump = { category, key ->
                    SettingsJump.target.value = key
                    onOpenSection(category)
                })
            }

            // METH: one clean card for the account and Extensions, then the page list.
            if (!searching) {
                val accountTitle = stringResource(R.string.meth_set_accounts)
                val avatarUrl = account?.thumbnailUrl?.takeIf { signedIn }
                SettingsGroup(topSpacing = 14.dp) {
                    SettingsRow(
                        icon = SfIcons.Person,
                        iconContent = avatarUrl?.let { url ->
                            {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(ICON_SIZE).clip(CircleShape),
                                )
                            }
                        },
                        title = account?.name?.takeIf { signedIn && it.isNotBlank() } ?: accountTitle,
                        subtitle = account?.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        onClick = onAccountScrobbling,
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.Puzzle,
                        title = stringResource(R.string.kilex_extensions),
                        subtitle = stringResource(R.string.kilex_extensions_subtitle),
                        onClick = onExtensions,
                    )
                }
            }
            if (searching) SearchableSettingsGroup(search) {
                val accountTitle = stringResource(R.string.meth_set_accounts)
                // METH: the accounts page: YouTube Music, Spotify, and the scrobbling services.
                row(accountTitle, "account", "google", "youtube", "spotify", "sign in", "sign out", "premium", "profile") {
                    val avatarUrl = account?.thumbnailUrl?.takeIf { signedIn }
                    SettingsRow(
                        icon = SfIcons.Person,
                        iconContent = avatarUrl?.let { url ->
                            {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(ICON_SIZE).clip(CircleShape),
                                )
                            }
                        },
                        title = accountTitle,
                        subtitle = account?.email?.takeIf { it.isNotBlank() }
                            ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                        onClick = onAccountScrobbling,
                    )
                }
            }
            // METH: the pages people open, in four groups, each row saying what is set now.
            if (!searching) {
                SettingsHomeGroups(
                    settingsHomeGroups(
                        wifiQuality = wifiQuality.localizedLabel(),
                        cellularQuality = cellularQuality.localizedLabel(),
                        smartFade = smartFade,
                        crossfade = crossfade,
                        syncedLyrics = syncedLyrics,
                        extensionName = sourcesExtension,
                        homeHidden = homeLayout.hidden.size,
                        downloadQuality = downloadQuality.localizedLabel(),
                        wifiOnlyDownloads = wifiOnlyDownloads,
                        localFolder = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri),
                        partyCode = party.code,
                        theme = theme.localizedLabel(),
                        onOpenSection = onOpenSection,
                        onAppLanguage = onAppLanguage,
                        onCustomiseHome = onCustomiseHome,
                        onListenTogether = onListenTogether,
                    ),
                )
            }
            SearchableSettingsGroup(search, header = stringResource(R.string.diagnostics_support)) {
                val diagnosticsTitle = stringResource(R.string.diagnostics_export)
                row(diagnosticsTitle, "report", "bug", "crash", "logs", "diagnostics", "support") {
                    DiagnosticsSetting()
                }
            }
            // Pages that are not a category answer a search here.
            if (searching) SearchableSettingsGroup(search, header = stringResource(R.string.meth_set_h_sharing)) {
                // Sits with the account rather than with Playback: a party is up to
                // five signed-in people, and being signed in is the whole of what
                // the row needs before it will do anything.
                val listenTogetherTitle = stringResource(R.string.listen_together)
                row(listenTogetherTitle, "jam", "party", "sync", "friends") {
                    SettingsRow(
                        icon = SfIcons.Groups,
                        title = listenTogetherTitle,
                        subtitle = party.code?.let {
                            stringResource(R.string.listen_together_in_party, it)
                        } ?: stringResource(R.string.listen_together_subtitle),
                        badge = party.members.size.takeIf { party.inParty && it > 1 }?.toString(),
                        onClick = onListenTogether,
                    )
                }
            }
            if (searching) SearchableSettingsGroup(search, header = stringResource(R.string.kilex_customise_home), openPage = onCustomiseHome) {
                // METH: each option on Customise Home answers on its own, and opens the page on it.
                listOf(
                    R.string.kilex_home_shows to arrayOf("home", "spotify", "youtube", "both", "source"),
                    R.string.kilex_home_mood_chips to arrayOf("hide", "mood", "chips"),
                    R.string.kilex_home_backdrop to arrayOf("hide", "mood picture", "backdrop", "picture"),
                    R.string.kilex_home_recents to arrayOf("hide", "recent", "recently played"),
                    R.string.kilex_home_top_picks to arrayOf("hide", "top picks", "quick picks"),
                    R.string.kilex_home_find_mood to arrayOf("hide", "find your mood", "moods"),
                    R.string.kilex_home_videos to arrayOf("hide", "music videos", "videos"),
                ).forEach { (title, words) ->
                    val optionTitle = stringResource(title)
                    row(optionTitle, *words) {}
                }
            }
            if (searching) SearchableSettingsGroup(search, category = SettingsCategory.LIBRARY, header = stringResource(R.string.meth_customise_library)) {
                listOf(
                    R.string.meth_lib_opens_on to arrayOf("library", "opens on", "start", "playlists", "default page"),
                    R.string.meth_lib_opens_with to arrayOf("library", "spotify", "youtube", "both", "source"),
                    R.string.meth_lib_artists to arrayOf("library", "hide artists", "artists"),
                    R.string.downloads to arrayOf("library", "hide downloads", "downloads folder"),
                    R.string.local_music to arrayOf("library", "hide local music", "local music", "device files"),
                ).forEach { (title, words) ->
                    val optionTitle = stringResource(title)
                    row(optionTitle, *words) {}
                }
            }
            if (searching) SearchableSettingsGroup(search, header = stringResource(R.string.meth_set_p_home)) {
                // Kilex: everything about Home (what's on it, its rows and their order) is in one
                // place, Customise Home; this row is the way there, as Home's own button is.
                val customiseHomeTitle = stringResource(R.string.kilex_customise_home)
                row(customiseHomeTitle, *CUSTOMISE_HOME_WORDS) {
                    SettingsRow(
                        icon = SfIcons.Home,
                        title = customiseHomeTitle,
                        subtitle = stringResource(R.string.kilex_customise_home_sub),
                        value = homeLayout.hidden.size.takeIf { it > 0 }?.let { stringResource(R.string.kilex_home_hidden_count, it) },
                        onClick = onCustomiseHome,
                    )
                }
            }
        }

        if (shows(SettingsCategory.SOUND)) SearchableSettingsGroup(search, category = SettingsCategory.SOUND, header = stringResource(R.string.meth_set_g_quality)) {
            val onWifiTitle = stringResource(R.string.on_wifi)
            row(onWifiTitle, "wi-fi", "streaming quality") {
                // METH: the level on a row of growing dots, picked right here.
                StepSliderRow(
                    icon = SfIcons.Wifi,
                    title = onWifiTitle,
                    badge = stringResource(R.string.in_use).takeIf { metered == false },
                    labels = AudioQuality.entries.map { it.localizedLabel() },
                    selectedIndex = AudioQuality.entries.indexOf(wifiQuality),
                    onSelect = { AppSettings.setAudioQualityWifi(AudioQuality.entries[it]) },
                    subtitle = stringResource(R.string.quality_hourly, wifiQuality.detail, wifiQuality.hourly),
                )
            }
            val onMobileDataTitle = stringResource(R.string.on_mobile_data)
            row(onMobileDataTitle, "cellular", "streaming quality") {
                StepSliderRow(
                    icon = SfIcons.SignalCellularAlt,
                    title = onMobileDataTitle,
                    badge = stringResource(R.string.in_use).takeIf { metered == true },
                    labels = AudioQuality.entries.map { it.localizedLabel() },
                    selectedIndex = AudioQuality.entries.indexOf(cellularQuality),
                    onSelect = { AppSettings.setAudioQualityCellular(AudioQuality.entries[it]) },
                    subtitle = stringResource(R.string.quality_hourly, cellularQuality.detail, cellularQuality.hourly),
                )
            }
            // One line on purpose: it qualifies the row above rather than
            // being a setting of its own, so it reads as part of Sources.
            val directSourceTitle = stringResource(R.string.direct_source_stream)
            // Drawn like the animated-cover cellular line: no icon, no divider.
            row(directSourceTitle, "addon", "direct", "prefetch", "read-ahead") {
                // Off for the length of a party: holding every fetch until a
                // track is about to play would leave this phone behind the
                // others at each sync — see [DirectSourceGate.isActive].
                SettingsSubRow(
                    title = directSourceTitle,
                    checked = directSourceStream && !party.inParty,
                    onCheckedChange = AppSettings::setDirectSourceStream,
                    // METH: says which of the two it is: wait for the better copy, or swap it in.
                    subtitle = if (party.inParty) {
                        stringResource(R.string.direct_source_stream_in_party)
                    } else {
                        stringResource(if (directSourceStream) R.string.meth_direct_on else R.string.meth_direct_off)
                    },
                    enabled = !party.inParty,
                )
                SettingsSubRow(
                    title = stringResource(R.string.meth_source_priority_grace),
                    checked = sourcePriorityGraceMs > 0,
                    onCheckedChange = { enabled ->
                        AppSettings.setSourcePriorityGraceMs(
                            if (enabled) AppSettings.DEFAULT_SOURCE_PRIORITY_GRACE_MS else 0,
                        )
                    },
                    subtitle = if (sourcePriorityGraceMs > 0) {
                        stringResource(R.string.meth_source_priority_grace_on, sourcePriorityGraceMs / 1000)
                    } else {
                        stringResource(R.string.meth_source_priority_grace_off)
                    },
                    enabled = directSourceStream && !party.inParty,
                )
            }
            if (directSourceStream && !party.inParty) {
                row("search grace window", "source priority", "wait", "timeout") {
                    SliderRow(
                        icon = SfIcons.Timer,
                        title = stringResource(R.string.meth_source_priority_grace),
                        value = stringResource(
                            R.string.meth_source_priority_grace_value,
                            sourcePriorityGraceMs / 1000,
                        ),
                        sliderValue = sourcePriorityGraceMs / 5000f,
                        onSliderValue = { AppSettings.setSourcePriorityGraceMs((it * 5000f).toInt()) },
                        valueRange = 0f..12f,
                        steps = 11,
                    )
                }
            }
        }

        if (shows(SettingsCategory.SOUND)) SearchableSettingsGroup(
            search, category = SettingsCategory.SOUND,
            header = stringResource(R.string.meth_set_g_effects),
            footer = stringResource(R.string.bit_perfect_bypassed_footer).takeIf { bitPerfectReady },
        ) {
            // The system panel is not listed here as well. A device with a
            // Dolby or Dirac panel has something METH cannot reproduce and
            // keeps its row — but one level in, at the foot of the equaliser
            // screen, rather than as a second equaliser entry alongside ours.
            val equalizerTitle = stringResource(R.string.equalizer)
            row(equalizerTitle, "eq", "bass", "treble") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Sliders,
                        title = equalizerTitle,
                        subtitle = stringResource(R.string.equalizer_subtitle),
                        onClick = onEqualizer,
                    )
                }
            }
            val loudnessTitle = stringResource(R.string.loudness_normalization)
            row(loudnessTitle, "loudness", "volume", "normalize", "replaygain", "lufs") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Ear,
                        title = loudnessTitle,
                        subtitle = stringResource(R.string.loudness_normalization_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = loudnessNormalization,
                                onCheckedChange = AppSettings::setLoudnessNormalization,
                            )
                        },
                        onClick = { AppSettings.setLoudnessNormalization(!loudnessNormalization) },
                    )
                }
            }
            val loudnessSpeakerTitle = stringResource(R.string.loudness_off_on_speaker)
            row(loudnessSpeakerTitle, "loudness", "speaker", "normalize") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsSubRow(
                        title = loudnessSpeakerTitle,
                        checked = loudnessOffOnSpeaker,
                        onCheckedChange = AppSettings::setLoudnessOffOnSpeaker,
                    )
                }
            }
            val spatialAudioTitle = stringResource(R.string.spatial_audio)
            row(spatialAudioTitle, "surround", "3d") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.SurroundSound,
                        title = spatialAudioTitle,
                        // Widening a JOC stream would fight the object-based mix
                        // Dolby has already spatialized, so the service holds this
                        // off for the duration of an Atmos track — see
                        // `PlaybackService.applySpatialAudioEnabled`. Said on the
                        // row because the switch stays where the listener left it,
                        // and a switch reading "on" over an effect that is not
                        // running is the same silent lie the equaliser screen used
                        // to tell.
                        subtitle = if (playingDolbyAtmos) {
                            stringResource(R.string.spatial_audio_atmos_subtitle)
                        } else {
                            stringResource(R.string.spatial_audio_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = spatialAudio,
                                onCheckedChange = AppSettings::setSpatialAudio,
                            )
                        },
                        onClick = { AppSettings.setSpatialAudio(!spatialAudio) },
                    )
                }
            }
            // Sits with the quality ceilings rather than with Playback: it
            // decides which version of a track gets fetched, the same question
            // the two rows above answer, and not how one is played back.
            //
            // Greyed rather than hidden where the device can't decode E-AC-3.
            // A missing row reads as a feature the app doesn't have; a disabled
            // one with a reason under it is the difference between "METH
            // has no Atmos" and "this phone has no Dolby decoder", and only the
            // second is true. The stored preference is left untouched either
            // way — see [AppSettings.dolbyAtmos].
            val dolbyAtmosTitle = stringResource(R.string.dolby_atmos)
            row(dolbyAtmosTitle, "surround", "e-ac-3") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        iconPainter = painterResource(R.drawable.ic_dolby_atmos),
                        title = dolbyAtmosTitle,
                        subtitle = stringResource(
                            if (dolbyAtmosSupported) {
                                R.string.dolby_atmos_subtitle
                            } else {
                                R.string.dolby_atmos_unavailable
                            },
                        ),
                        enabled = dolbyAtmosSupported,
                        trailing = {
                            IosSwitch(
                                checked = dolbyAtmos && dolbyAtmosSupported,
                                onCheckedChange = AppSettings::setDolbyAtmos,
                                enabled = dolbyAtmosSupported,
                            )
                        },
                        onClick = { AppSettings.setDolbyAtmos(!dolbyAtmos) },
                    )
                }
            }
            val skipSilenceTitle = stringResource(R.string.skip_silence)
            row(skipSilenceTitle, "silence") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Waveform,
                        title = skipSilenceTitle,
                        // Silence skipping is Media3's own processor, and
                        // `DefaultAudioSink.configure` appends that processor list
                        // only on its 16-bit branch — the float branch gets the
                        // format converter and nothing else. So on a float track
                        // this switch really does nothing, and the row says so
                        // rather than letting someone toggle it and wonder. The
                        // equaliser is unaffected: it runs upstream of that sink.
                        subtitle = if (outputStatus.actualEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                            stringResource(R.string.skip_silence_float_subtitle)
                        } else {
                            stringResource(R.string.skip_silence_subtitle)
                        },
                        trailing = {
                            IosSwitch(
                                checked = skipSilence,
                                onCheckedChange = AppSettings::setSkipSilence,
                            )
                        },
                        onClick = { AppSettings.setSkipSilence(!skipSilence) },
                    )
                }
            }
        }

        // METH: the USB DAC rows only matter with a DAC: one row opens them, and they open by
        // themselves while a DAC is plugged in or bit-perfect is on. None of them is gone.
        val dacShown = dacRowsOpen || searching || outputStatus.isUsb || bitPerfectMode != BitPerfectMode.OFF
        if (shows(SettingsCategory.SOUND) && !dacShown) SettingsGroup(header = stringResource(R.string.meth_set_g_dac)) {
            SettingsRow(
                icon = SfIcons.Usb,
                title = stringResource(R.string.meth_set_dac_more),
                subtitle = stringResource(R.string.meth_set_dac_more_sub),
                onClick = { dacRowsOpen = true },
            )
        }
        if (dacShown && shows(SettingsCategory.SOUND)) SearchableSettingsGroup(search, category = SettingsCategory.SOUND, header = stringResource(R.string.meth_set_g_dac)) {
            val outputPrecisionTitle = stringResource(R.string.output_precision)
            row(outputPrecisionTitle, "pcm", "bit depth", "sample rate", "dac") {
                SettingsRow(
                    icon = SfIcons.GraphicEq,
                    title = outputPrecisionTitle,
                    subtitle = buildString {
                        append(outputStatus.sink)
                        append(" · ")
                        append(outputStatus.deviceName)
                        (outputStatus.actualSampleRateHz ?: outputStatus.sampleRatesHz.firstOrNull())
                            ?.let { append(" · ${it / 1000.0} kHz") }
                        append(" · ")
                        append(AudioOutputStatus.encodingLabel(outputStatus))
                    },
                )
                SegmentedControl(
                    options = OutputPcmMode.entries.map(OutputPcmMode::label),
                    selectedIndex = OutputPcmMode.entries.indexOf(outputPcmMode),
                    onSelect = { AppSettings.setOutputPcmMode(OutputPcmMode.entries[it]) },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val preferUsbDacTitle = stringResource(R.string.prefer_usb_dac)
            row(preferUsbDacTitle, "headphone", "output") {
                SettingsSubRow(
                    title = preferUsbDacTitle,
                    checked = preferUsbDac,
                    onCheckedChange = AppSettings::setPreferUsbDac,
                    badge = stringResource(R.string.connected).takeIf { outputStatus.isUsb },
                )
            }
            val bitPerfectTitle = stringResource(R.string.bit_perfect_output)
            row(bitPerfectTitle, "usb", "dac", "exclusive", "hi-res", "bitperfect") {
                // The mode and the device it names can both be long, so they
                // go under the title rather than beside it, where they left
                // the title and status no room.
                SettingsRow(
                    icon = SfIcons.Usb,
                    title = bitPerfectTitle,
                    subtitleContent = {
                        Column {
                            Text(
                                text = bitPerfectSubtitle(bitPerfectMode, bitPerfectStatus),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = bitPerfectMode.localizedLabel(),
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                    onClick = { onOpenChoice(SettingsChoiceKind.BIT_PERFECT) },
                )
            }
            // The DAC's own attenuator: the only volume direct USB has, since
            // nothing upstream may scale a sample. It and the row after it
            // belong to Bit-perfect output, so neither is divided from it.
            dacVolume?.let { volume ->
                val dacVolumeTitle = stringResource(R.string.dac_volume)
                row(dacVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SliderRow(
                        icon = SfIcons.VolumeUp,
                        title = dacVolumeTitle,
                        subtitle = stringResource(R.string.dac_volume_subtitle),
                        value = "%.1f dB".format(volume.currentDb),
                        sliderValue = volume.currentDb.toFloat(),
                        onSliderValue = { BitPerfectOutput.setHardwareVolume(it.toDouble()) },
                        valueRange = volume.minDb.toFloat()..volume.maxDb.toFloat(),
                        steps = 0,
                    )
                }
            }
            if (bitPerfectMode == BitPerfectMode.USB_DIRECT) {
                val fixedVolumeTitle = stringResource(R.string.usb_allow_fixed_volume)
                row(fixedVolumeTitle, "volume", "usb", "dac", divided = false) {
                    SettingsSubRow(
                        title = fixedVolumeTitle,
                        subtitle = stringResource(R.string.usb_allow_fixed_volume_subtitle),
                        checked = usbAllowFixedVolume,
                        onCheckedChange = { on ->
                            if (on) onConfirmFixedVolume() else AppSettings.setUsbAllowFixedVolume(false)
                        },
                    )
                }
            }
            if (bitPerfectMode != BitPerfectMode.OFF && bitPerfectMode.isSupported) {
                val convertTitle = stringResource(R.string.convert_for_limited_dac)
                row(convertTitle, "convert", "resample", "usb", "dac", "bitperfect", divided = false) {
                    SettingsSubRow(
                        title = convertTitle,
                        subtitle = stringResource(R.string.convert_for_limited_dac_subtitle),
                        checked = convertForLimitedDac,
                        onCheckedChange = AppSettings::setConvertForLimitedDac,
                    )
                }
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYBACK, header = stringResource(R.string.meth_set_g_between)) {
            // Automix decides its own length from each pair of tracks —
            // tempo, key, structure — so it replaces the manual slider rather
            // than needing it set to anything first.
            if (!smartFade) {
                val crossfadeTitle = stringResource(R.string.crossfade)
                row(crossfadeTitle, "fade", "gapless") {
                    BypassedByBitPerfect(bitPerfectReady) {
                        SliderRow(
                            icon = SfIcons.Waves,
                            title = crossfadeTitle,
                            subtitle = stringResource(R.string.crossfade_subtitle),
                            value = if (crossfade == 0) stringResource(R.string.off) else "${crossfade}s",
                            sliderValue = crossfade.toFloat(),
                            onSliderValue = { AppSettings.setCrossfadeSeconds(it.roundToInt()) },
                            valueRange = 0f..12f,
                            steps = 11,
                        )
                    }
                }
            }
            val automixTitle = stringResource(R.string.automix)
            val artTransitionTitle = stringResource(R.string.automix_art_transition)
            val miniArtTransitionTitle = stringResource(R.string.automix_mini_art_transition)
            row(
                automixTitle, "crossfade", "smart fade", "mix",
                artTransitionTitle.takeIf { smartFade }, miniArtTransitionTitle.takeIf { smartFade },
            ) {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = automixTitle,
                        badge = stringResource(R.string.meth_badge_beta),
                        subtitle = stringResource(
                            if (smartFade) R.string.automix_enabled_subtitle else R.string.automix_disabled_subtitle,
                        ),
                        trailing = {
                            IosSwitch(
                                checked = smartFade,
                                onCheckedChange = AppSettings::setSmartFadeEnabled,
                            )
                        },
                        onClick = { AppSettings.setSmartFadeEnabled(!smartFade) },
                    )
                    if (smartFade) {
                        val artwork by AppSettings.autoMixArtwork.collectAsStateWithLifecycle()
                        SettingsSubRow(
                            title = artTransitionTitle,
                            subtitle = stringResource(R.string.automix_art_transition_subtitle),
                            checked = artwork.artTransition,
                            onCheckedChange = AppSettings::setAutoMixArtTransition,
                            enabled = !bitPerfectReady,
                            subtitleEndPadding = 12.dp,
                        )
                        SettingsSubRow(
                            title = miniArtTransitionTitle,
                            subtitle = stringResource(R.string.automix_mini_art_transition_subtitle),
                            checked = artwork.miniPlayerTransition,
                            onCheckedChange = AppSettings::setAutoMixMiniPlayerTransition,
                            enabled = !bitPerfectReady,
                            titleMaxLines = 2,
                            subtitleEndPadding = 12.dp,
                        )
                        AutomixWifiOnlyRow()
                    }
                }
            }
            // The weights Automix analyses with live outside the APK (see
            // AutomixModels): switching Automix on fetches them by itself,
            // and this row lets them be fetched ahead of time, retried after
            // a failure, or removed to free the space.
            val automixModelTitle = stringResource(R.string.automix_model)
            row(automixModelTitle, "automix", "model", "download", "storage", "free space") {
                val modelMb = (AutomixModels.totalBytes / 1_000_000).toInt()
                when (val model = automixModels) {
                    is AutomixModels.State.Downloading -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitle = stringResource(
                            R.string.automix_models_downloading,
                            modelMb,
                            (model.fraction * 100).toInt(),
                        ),
                    )
                    // The action sits under the description rather than on the
                    // right, where it squeezed the title and the text.
                    AutomixModels.State.Failed -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_models_failed),
                                stringResource(R.string.retry),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                    AutomixModels.State.Ready -> SettingsRow(
                        icon = SfIcons.Downloaded,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_ready, modelMb),
                                stringResource(R.string.delete),
                                actionColor = MaterialTheme.colorScheme.error,
                            )
                        },
                        onClick = { confirmDeleteAutomixModel = true },
                        trailing = {},
                    )
                    AutomixModels.State.Missing -> SettingsRow(
                        icon = SfIcons.Download,
                        title = automixModelTitle,
                        subtitleContent = {
                            SubtitleWithAction(
                                stringResource(R.string.automix_model_missing),
                                stringResource(R.string.automix_model_download, modelMb),
                            )
                        },
                        onClick = AutomixModels::download,
                        trailing = {},
                    )
                }
            }
            val automixPerformanceTitle = stringResource(R.string.automix_performance)
            row(automixPerformanceTitle, "cpu", "battery") {
                BypassedByBitPerfect(bitPerfectReady) {
                    SettingsRow(
                        icon = SfIcons.Cpu,
                        title = automixPerformanceTitle,
                        subtitle = stringResource(R.string.automix_performance_subtitle),
                        value = automixPerformance.localizedLabel(),
                        onClick = { onOpenChoice(SettingsChoiceKind.AUTOMIX_PERFORMANCE) },
                    )
                }
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYBACK, header = stringResource(R.string.meth_set_g_queue)) {
            // METH: the two outcomes named side by side instead of a switch whose "off" had to be
            // explained. Same saved value (swipeToPlayNext).
            val playNextOnSwipeTitle = stringResource(R.string.meth_swipe_title)
            row(playNextOnSwipeTitle, stringResource(R.string.play_next_on_swipe), "swipe", "queue") {
                SettingsRow(
                    icon = SfIcons.PlaylistPlay,
                    title = playNextOnSwipeTitle,
                    subtitle = stringResource(R.string.meth_swipe_sub),
                )
                TilePicker(
                    options = listOf(
                        TileOption(stringResource(R.string.play_next), SfIcons.PlayNext),
                        TileOption(stringResource(R.string.meth_swipe_end), SfIcons.PlayLast),
                    ),
                    selectedIndex = if (swipeToPlayNext) 0 else 1,
                    onSelect = { AppSettings.setSwipeToPlayNext(it == 0) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 12.dp),
                )
            }
            val dontRepeatSongsTitle = stringResource(R.string.dont_repeat_songs)
            row(dontRepeatSongsTitle, "radio", "suggestions") {
                SettingsRow(
                    icon = SfIcons.Shuffle,
                    title = dontRepeatSongsTitle,
                    subtitle = stringResource(R.string.dont_repeat_songs_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = dontRepeatSuggestions,
                            onCheckedChange = AppSettings::setDontRepeatSuggestions,
                        )
                    },
                    onClick = { AppSettings.setDontRepeatSuggestions(!dontRepeatSuggestions) },
                )
            }
            val resumeCardTitle = stringResource(R.string.resume_card)
            row(resumeCardTitle, "player", "queue", "resume", "pick up", "continue") {
                SettingsRow(
                    icon = SfIcons.Play,
                    title = resumeCardTitle,
                    subtitle = stringResource(R.string.resume_card_sub),
                    trailing = {
                        IosSwitch(
                            checked = resumeCard,
                            onCheckedChange = AppSettings::setResumeCard,
                        )
                    },
                    onClick = { AppSettings.setResumeCard(!resumeCard) },
                )
            }
            val showQueueHistoryTitle = stringResource(R.string.show_queue_history)
            row(showQueueHistoryTitle, "player", "queue", "history", "previously played") {
                SettingsRow(
                    icon = SfIcons.History,
                    title = showQueueHistoryTitle,
                    subtitle = stringResource(R.string.show_queue_history_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showQueueHistory,
                            onCheckedChange = AppSettings::setShowQueueHistory,
                        )
                    },
                    onClick = { AppSettings.setShowQueueHistory(!showQueueHistory) },
                )
            }
            val smartAlignmentTitle = stringResource(R.string.smart_version_alignment)
            row(smartAlignmentTitle, "alignment", "sync", "waveform", "video", "audio", "skit", "intro") {
                SettingsRow(
                    icon = SfIcons.Clock,
                    title = smartAlignmentTitle,
                    subtitle = stringResource(R.string.smart_version_alignment_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = smartVersionAlignment,
                            onCheckedChange = AppSettings::setSmartVersionAlignment,
                        )
                    },
                    onClick = { AppSettings.setSmartVersionAlignment(!smartVersionAlignment) },
                )
            }
        }

        if (shows(SettingsCategory.PLAYBACK)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYBACK, header = stringResource(R.string.meth_set_g_stopping)) {
            val sleepTimerFadeOutTitle = stringResource(R.string.sleep_timer_fade_out)
            row(sleepTimerFadeOutTitle, "sleep", "timer", "fade") {
                SettingsRow(
                    icon = SfIcons.SleepTimer,
                    title = sleepTimerFadeOutTitle,
                    subtitle = stringResource(R.string.sleep_timer_fade_out_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = sleepTimerFadeOut,
                            onCheckedChange = AppSettings::setSleepTimerFadeOut,
                        )
                    },
                    onClick = { AppSettings.setSleepTimerFadeOut(!sleepTimerFadeOut) },
                )
            }
            val stopMusicOnCloseTitle = stringResource(R.string.stop_music_on_close)
            row(stopMusicOnCloseTitle, "notification", "background") {
                SettingsRow(
                    icon = SfIcons.MusicOff,
                    title = stopMusicOnCloseTitle,
                    subtitle = stringResource(R.string.stop_music_on_close_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = stopOnTaskRemoved,
                            onCheckedChange = AppSettings::setStopOnTaskRemoved,
                        )
                    },
                    onClick = { AppSettings.setStopOnTaskRemoved(!stopOnTaskRemoved) },
                )
            }
        }

        if (shows(SettingsCategory.PLAYER)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYER, header = stringResource(R.string.meth_set_g_cover)) {
            val playerThemeTitle = stringResource(R.string.player_theme)
            row(playerThemeTitle, "background", "player", "mesh", "gradient", "legacy", "simple", "blur", "ipod", "classipod") {
                SettingsRow(
                    icon = SfIcons.PlayerScreen,
                    title = playerThemeTitle,
                    subtitle = playerTheme.description(),
                )
                TilePicker(
                    options = PlayerTheme.entries.map { t ->
                        TileOption(
                            t.localizedLabel(),
                            icon = when (t) {
                                PlayerTheme.DEFAULT -> SfIcons.Gradient
                                PlayerTheme.LEGACY -> SfIcons.BlurOn
                                PlayerTheme.SIMPLE -> SfIcons.Waves
                                PlayerTheme.IPOD -> SfIcons.PlayerScreen
                            },
                        )
                    },
                    selectedIndex = PlayerTheme.entries.indexOf(playerTheme),
                    onSelect = { AppSettings.setPlayerTheme(PlayerTheme.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val ipodCustomizeTitle = stringResource(R.string.ipod_customize)
            row(ipodCustomizeTitle, "ipod", "classipod", "color", "sticker", "player theme") {
                SettingsRow(
                    icon = SfIcons.Appearance,
                    title = ipodCustomizeTitle,
                    subtitle = stringResource(R.string.ipod_customize_sub),
                    onClick = { showIpodCustomize = true },
                )
            }
            val fullScreenCoverArtTitle = stringResource(R.string.full_screen_cover_art)
            row(fullScreenCoverArtTitle, "artwork", "player") {
                SettingsRow(
                    icon = SfIcons.Fullscreen,
                    title = fullScreenCoverArtTitle,
                    subtitle = stringResource(R.string.full_screen_cover_art_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = fullBleedArtwork,
                            onCheckedChange = AppSettings::setFullBleedArtwork,
                        )
                    },
                    onClick = { AppSettings.setFullBleedArtwork(!fullBleedArtwork) },
                )
            }
            val animatedCoverArtTitle = stringResource(R.string.animated_cover_art)
            // Carries the keywords of the rows that only appear once it is on,
            // so searching "spotify" with animated covers switched off turns up
            // the switch that brings the Spotify row back rather than nothing.
            row(animatedCoverArtTitle, "canvas", "video", "spotify") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = animatedCoverArtTitle,
                    subtitle = stringResource(R.string.animated_cover_art_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = animatedCanvas,
                            onCheckedChange = AppSettings::setAnimatedCanvas,
                        )
                    },
                    onClick = { AppSettings.setAnimatedCanvas(!animatedCanvas) },
                )
            }
            // Reads as part of the Animated cover art option above it, not
            // as a separate setting. Nothing to narrow while the clip itself
            // is off. Defaults to off: a clip loops for as long as its track
            // plays, so on cellular this is not a one-time video cost but
            // that cost repeated on every loop — see AppSettings.canvasOverCellular.
            if (animatedCanvas) {
                val coverCellularTitle = stringResource(R.string.animated_cover_cellular)
                row(coverCellularTitle, "canvas", "cellular", divided = false) {
                    SettingsSubRow(
                        title = coverCellularTitle,
                        checked = canvasOverCellular,
                        onCheckedChange = AppSettings::setCanvasOverCellular,
                    )
                }
                // METH: Spotify Canvas is the app's own feature and works without the Spotify
                // extension too (the owner: keep it for people who don't add the extension).
                val spotifyCanvasTitle = stringResource(R.string.integrate_spotify_canvas)
                row(spotifyCanvasTitle, "spotify", "canvas", divided = false) {
                    SettingsRow(
                        iconContent = {
                            com.meth.music.ui.components.SourceMark(
                                com.meth.music.data.model.Provider.EXTENSION,
                                "Spotify",
                                size = WELL_SIZE,
                            )
                        },
                        title = spotifyCanvasTitle,
                        subtitle = stringResource(R.string.meth_canvas_row_sub),
                        onClick = onSpotifyCanvasAuth,
                        trailing = { Chevron() },
                    )
                }
            }
            val artistSignaturesTitle = stringResource(R.string.artist_signatures)
            row(artistSignaturesTitle, "signature", "artist", "logo") {
                SettingsRow(
                    icon = SfIcons.Draw,
                    title = artistSignaturesTitle,
                    subtitle = stringResource(R.string.artist_signatures_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = signatureApiEnabled,
                            onCheckedChange = AppSettings::setSignatureApiEnabled,
                        )
                    },
                    onClick = { AppSettings.setSignatureApiEnabled(!signatureApiEnabled) },
                )
            }
            if (signatureApiEnabled) {
                val signatureUrlTitle = stringResource(R.string.artist_signatures_url)
                row(signatureUrlTitle, "signature", "api", "url", divided = false) {
                    SettingsRow(
                        icon = SfIcons.Link,
                        title = signatureUrlTitle,
                        subtitle = signatureApiUrl.ifBlank { stringResource(R.string.artist_signatures_unconfigured) },
                        onClick = onEditSignatureApi,
                        trailing = { Chevron() },
                    )
                }
            }
        }

        if (shows(SettingsCategory.PLAYER)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYER, header = stringResource(R.string.meth_set_g_on_player)) {
            val hideVolumeBarTitle = stringResource(R.string.meth_set_volume_bar)
            row(hideVolumeBarTitle, "volume", "player") {
                SettingsRow(
                    icon = SfIcons.SpeakerWave,
                    title = hideVolumeBarTitle,
                    subtitle = stringResource(R.string.meth_set_volume_bar_sub),
                    trailing = {
                        IosSwitch(
                            checked = !hideVolumeBar,
                            onCheckedChange = { AppSettings.setHideVolumeBar(!it) },
                        )
                    },
                    onClick = { AppSettings.setHideVolumeBar(!hideVolumeBar) },
                )
            }
            val hideSongStatusTitle = stringResource(R.string.meth_set_song_status)
            row(hideSongStatusTitle, "player", "playing from", "played by") {
                SettingsRow(
                    icon = SfIcons.TextAlign,
                    title = hideSongStatusTitle,
                    subtitle = stringResource(R.string.meth_set_song_status_sub),
                    trailing = {
                        IosSwitch(
                            checked = !hideSongStatus,
                            onCheckedChange = { AppSettings.setHideSongStatus(!it) },
                        )
                    },
                    onClick = { AppSettings.setHideSongStatus(!hideSongStatus) },
                )
            }
            val qualityLabelTitle = stringResource(R.string.meth_set_quality_label)
            row(qualityLabelTitle, "quality", "standard", "lossless", "stereo", "seek bar") {
                MethSettingSwitch(SfIcons.Waveform, qualityLabelTitle, R.string.meth_set_quality_label_sub, AppSettings.showQualityLabel, AppSettings::setShowQualityLabel)
            }
            val storyButtonTitle = stringResource(R.string.meth_set_story_button)
            row(storyButtonTitle, "story", "arrow", "title", "song story") {
                MethSettingSwitch(SfIcons.Info, storyButtonTitle, R.string.meth_set_story_button_sub, AppSettings.showStoryButton, AppSettings::setShowStoryButton)
            }
            val shuffleRepeatTitle = stringResource(R.string.meth_set_shuffle_repeat)
            row(shuffleRepeatTitle, "shuffle", "repeat", "loop", "buttons") {
                MethSettingSwitch(SfIcons.Tune, shuffleRepeatTitle, R.string.meth_set_shuffle_repeat_sub, AppSettings.showShuffleRepeat, AppSettings::setShowShuffleRepeat)
            }
            val outputCaptionTitle = stringResource(R.string.meth_set_output_caption)
            row(outputCaptionTitle, "this phone", "output", "device", "speaker", "bluetooth") {
                MethSettingSwitch(SfIcons.SpeakerWave, outputCaptionTitle, R.string.meth_set_output_caption_sub, AppSettings.showOutputCaption, AppSettings::setShowOutputCaption)
            }
            val listenTogetherButtonTitle = stringResource(R.string.show_listen_together_button)
            row(listenTogetherButtonTitle, "party", "jam", "output", "headphones", "player") {
                SettingsRow(
                    icon = SfIcons.SharePlay,
                    title = listenTogetherButtonTitle,
                    subtitle = stringResource(R.string.show_listen_together_button_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = listenTogetherButton,
                            onCheckedChange = AppSettings::setShowListenTogetherButton,
                        )
                    },
                    onClick = { AppSettings.setShowListenTogetherButton(!listenTogetherButton) },
                )
            }
            val bestPartTitle = stringResource(R.string.show_best_part)
            row(bestPartTitle, "best part", "chorus", "skip", "replayed", "highlight") {
                SettingsRow(
                    icon = SfIcons.Star,
                    title = bestPartTitle,
                    subtitle = stringResource(R.string.show_best_part_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = bestPart,
                            onCheckedChange = AppSettings::setShowBestPart,
                        )
                    },
                    onClick = { AppSettings.setShowBestPart(!bestPart) },
                )
            }
            val commentsTitle = stringResource(R.string.meth_show_comments)
            row(commentsTitle, "comments", "moments", "youtube", "bubble") {
                SettingsRow(
                    icon = SfIcons.TextBubble,
                    title = commentsTitle,
                    subtitle = stringResource(R.string.meth_show_comments_sub),
                    trailing = {
                        IosSwitch(
                            checked = comments,
                            onCheckedChange = AppSettings::setShowComments,
                        )
                    },
                    onClick = { AppSettings.setShowComments(!comments) },
                )
            }
            val showNerdStatsTitle = stringResource(R.string.show_nerd_stats)
            row(showNerdStatsTitle, "debug", "bitrate", "codec") {
                SettingsRow(
                    icon = SfIcons.ShowChart,
                    title = showNerdStatsTitle,
                    subtitle = stringResource(R.string.show_nerd_stats_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = nerdStats,
                            onCheckedChange = AppSettings::setShowNerdStats,
                        )
                    },
                    onClick = { AppSettings.setShowNerdStats(!nerdStats) },
                )
            }
            val showTotalDurationTitle = stringResource(R.string.show_total_duration)
            row(showTotalDurationTitle, "seek bar", "remaining time", "duration", "song length") {
                SettingsRow(
                    icon = SfIcons.Timer,
                    title = showTotalDurationTitle,
                    subtitle = stringResource(R.string.show_total_duration_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showTotalDuration,
                            onCheckedChange = AppSettings::setShowTotalDuration,
                        )
                    },
                    onClick = { AppSettings.setShowTotalDuration(!showTotalDuration) },
                )
            }
        }

        if (shows(SettingsCategory.PLAYER)) SearchableSettingsGroup(search, category = SettingsCategory.PLAYER, header = stringResource(R.string.meth_set_g_screen)) {
            val hideStatusBarTitle = stringResource(R.string.meth_set_status_bar)
            row(hideStatusBarTitle, "status bar", "immersive", "fullscreen", "player") {
                SettingsRow(
                    icon = SfIcons.StatusBar,
                    title = hideStatusBarTitle,
                    subtitle = stringResource(R.string.meth_set_status_bar_sub),
                    trailing = {
                        IosSwitch(
                            checked = !hideStatusBarInPlayer,
                            onCheckedChange = { AppSettings.setHideStatusBarInPlayer(!it) },
                        )
                    },
                    onClick = { AppSettings.setHideStatusBarInPlayer(!hideStatusBarInPlayer) },
                )
            }
            val keepScreenOnTitle = stringResource(R.string.meth_set_keep_screen_on)
            row(keepScreenOnTitle, "screen", "awake", "timeout", "sleep", "player") {
                MethSettingSwitch(SfIcons.Brightness, keepScreenOnTitle, R.string.meth_set_keep_screen_on_sub, AppSettings.keepPlayerScreenOn, AppSettings::setKeepPlayerScreenOn)
            }
            val lockScreenTitle = stringResource(R.string.lock_screen_player)
            row(lockScreenTitle, "lock screen", "lockscreen", "keyguard", "player") {
                val context = LocalContext.current
                var lockAccess by remember { mutableStateOf(LockScreenAccess.granted(context)) }
                var enableOnReturn by remember { mutableStateOf(false) }
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    lockAccess = LockScreenAccess.granted(context)
                    if (enableOnReturn) {
                        enableOnReturn = false
                        if (lockAccess) AppSettings.setLockScreenPlayer(true)
                    }
                }
                val setLockScreenPlayer: (Boolean) -> Unit = { on ->
                    when {
                        !on -> AppSettings.setLockScreenPlayer(false)
                        lockAccess -> AppSettings.setLockScreenPlayer(true)
                        else -> {
                            enableOnReturn = true
                            LockScreenAccess.openNextMissing(context)
                        }
                    }
                }
                SettingsRow(
                    icon = SfIcons.Lock,
                    title = lockScreenTitle,
                    subtitle = stringResource(R.string.lock_screen_player_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenPlayer,
                            onCheckedChange = setLockScreenPlayer,
                        )
                    },
                    onClick = { setLockScreenPlayer(!lockScreenPlayer) },
                )
                if (lockScreenPlayer && !lockAccess) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { LockScreenAccess.openNextMissing(context) }
                            .padding(start = ROW_INSET, end = ROW_INSET, top = 4.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.lock_screen_player_permission),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.lock_screen_player_permission_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Chevron()
                    }
                }
            }
            val lockPausedTitle = stringResource(R.string.lock_screen_when_paused)
            row(lockPausedTitle, "paused", "lock screen") {
                SettingsRow(
                    icon = SfIcons.PlayCircle,
                    title = lockPausedTitle,
                    subtitle = stringResource(R.string.lock_screen_when_paused_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = lockScreenWhenPaused,
                            onCheckedChange = AppSettings::setLockScreenWhenPaused,
                            enabled = lockScreenPlayer,
                        )
                    },
                    onClick = { if (lockScreenPlayer) AppSettings.setLockScreenWhenPaused(!lockScreenWhenPaused) },
                )
            }
            val lockCustomiseTitle = stringResource(R.string.lock_screen_customise)
            row(lockCustomiseTitle, "lock screen", "clock", "artwork", "quick actions", "keep awake", "customise") {
                SettingsRow(
                    icon = SfIcons.Tune,
                    title = lockCustomiseTitle,
                    subtitle = stringResource(R.string.lock_screen_customise_sub),
                    trailing = { Chevron() },
                    onClick = { lockScreenSettings = true },
                )
            }
        }

        if (shows(SettingsCategory.LYRICS)) SearchableSettingsGroup(search, category = SettingsCategory.LYRICS, header = stringResource(R.string.meth_set_p_lyrics)) {
            // This row replaced the old "Synced lyrics" switch, which is still
            // the setting that turns the lookup itself off. Someone who switched
            // that off before the change would be left without lyrics and no
            // row to bring them back, so the line counts as hidden while
            // either is set, and showing it turns lyrics back on too.
            val lyricsHidden = hideLyricsPreview || !syncedLyrics
            val setLyricsHidden: (Boolean) -> Unit = { hide ->
                AppSettings.setHideLyricsPreview(hide)
                if (!hide && !syncedLyrics) AppSettings.setSyncedLyrics(true)
            }
            val hideLyricsTitle = stringResource(R.string.meth_set_lyrics_line)
            row(hideLyricsTitle, "lyrics", "hide", "synced", "translation", "lrclib", "musixmatch") {
                SettingsRow(
                    icon = SfIcons.Quote,
                    title = hideLyricsTitle,
                    subtitle = stringResource(R.string.meth_set_lyrics_line_sub),
                    trailing = {
                        IosSwitch(
                            checked = !lyricsHidden,
                            onCheckedChange = { setLyricsHidden(!it) },
                        )
                    },
                    onClick = { setLyricsHidden(!lyricsHidden) },
                )
            }
            // Nothing to choose between while the feature is off, and the
            // sources are third-party services being reached on the user's
            // connection — which is the part worth being able to narrow.
            if (syncedLyrics) {
                val lyricsBlurTitle = stringResource(R.string.blur_unfocused_lyrics)
                row(lyricsBlurTitle, "lyrics", "blur") {
                    SettingsRow(
                        icon = SfIcons.BlurOn,
                        title = lyricsBlurTitle,
                        subtitle = stringResource(R.string.blur_unfocused_lyrics_subtitle),
                        trailing = {
                            IosSwitch(
                                checked = lyricsBlur,
                                onCheckedChange = AppSettings::setLyricsBlur,
                            )
                        },
                        onClick = { AppSettings.setLyricsBlur(!lyricsBlur) },
                    )
                }
                val lyricsSourcesTitle = stringResource(R.string.lyrics_sources)
                row(lyricsSourcesTitle, "lyrics", "lrclib", "musixmatch") {
                    SettingsRow(
                        icon = SfIcons.ListBullet,
                        title = lyricsSourcesTitle,
                        subtitle = stringResource(R.string.meth_lyrics_sources_sub),
                        trailing = { Chevron() },
                        onClick = onLyricsSources,
                    )
                }
                val translationLanguageTitle = stringResource(R.string.translation_language)
                row(translationLanguageTitle, "lyrics", "translate") {
                    SettingsRow(
                        icon = SfIcons.Translate,
                        title = translationLanguageTitle,
                        subtitle = if (translationLanguage.isBlank()) {
                            stringResource(R.string.translation_language_subtitle)
                        } else {
                            translationLanguageName(
                                translationLanguage,
                                AppCompatDelegate.getApplicationLocales().get(0) ?: Locale.getDefault(),
                            )
                        },
                        trailing = { Chevron() },
                        onClick = onTranslationLanguage,
                    )
                }
            }
            // METH: Genius's song meanings, also switchable from Song story; one setting for both.
            val meaningsOn by AppSettings.geniusMeanings.collectAsStateWithLifecycle()
            val hideMeaningsTitle = stringResource(R.string.meth_set_meanings)
            row(hideMeaningsTitle, "genius", "meaning", "lyrics", "story") {
                SettingsRow(
                    icon = SfIcons.Info,
                    title = hideMeaningsTitle,
                    subtitle = stringResource(R.string.meth_hide_meanings_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = meaningsOn,
                            onCheckedChange = AppSettings::setGeniusMeanings,
                        )
                    },
                    onClick = { AppSettings.setGeniusMeanings(!meaningsOn) },
                )
            }
            val spicyTitle = stringResource(R.string.meth_spicy_row)
            row(spicyTitle, "spicy", "lyrics", "animation", "glow", "canvas", "karaoke") {
                SettingsRow(
                    icon = SfIcons.Font,
                    title = spicyTitle,
                    subtitle = stringResource(R.string.meth_spicy_row_sub),
                    trailing = { Chevron() },
                    onClick = { spicySettings = true },
                )
            }
        }

        if (sourcesExtension != null && shows(SettingsCategory.SERVICES)) SearchableSettingsGroup(search, category = SettingsCategory.SERVICES, header = stringResource(R.string.meth_set_g_who)) {
            row(stringResource(R.string.kilex_sources), "spotify", "likes", "liked", "recommendations", "up next", "radio", "search", "explore", "default") {
                KilexSourceChoices(sourcesExtension)
            }
        }

        if (shows(SettingsCategory.SERVICES)) SearchableSettingsGroup(search, category = SettingsCategory.SERVICES, header = stringResource(R.string.meth_set_g_play_from)) {
            val sourceTitle = stringResource(R.string.source)
            val sourceSubtitle = stringResource(R.string.sources_subtitle)
            row(sourceTitle, sourceSubtitle, *SOURCES_WORDS) {
                SettingsRow(
                    icon = SfIcons.SourcesOrder,
                    title = sourceTitle,
                    subtitle = sourceSubtitle,
                    onClick = onSources,
                )
            }
            val preferMusicOnlyTitle = stringResource(R.string.prefer_music_only)
            row(preferMusicOnlyTitle, "video", "audio", "music video", "convert", "song") {
                SettingsRow(
                    icon = SfIcons.MusicNote,
                    title = preferMusicOnlyTitle,
                    subtitle = stringResource(R.string.prefer_music_only_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = preferMusicOnly,
                            onCheckedChange = AppSettings::setPreferMusicOnly,
                        )
                    },
                    onClick = { AppSettings.setPreferMusicOnly(!preferMusicOnly) },
                )
            }
            val sponsorBlockTitle = stringResource(R.string.meth_sponsorblock)
            row(sponsorBlockTitle, "sponsorblock", "sponsor", "skip", "video", "podcast", "intro") {
                val sponsorBlock by AppSettings.sponsorBlock.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.Video,
                    title = sponsorBlockTitle,
                    subtitle = stringResource(R.string.meth_sponsorblock_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = sponsorBlock,
                            onCheckedChange = AppSettings::setSponsorBlock,
                        )
                    },
                    onClick = { AppSettings.setSponsorBlock(!sponsorBlock) },
                )
            }
        }

        if (shows(SettingsCategory.SERVICES)) SearchableSettingsGroup(search, category = SettingsCategory.SERVICES, header = stringResource(R.string.kilex_extensions)) {
            val extensionsTitle = stringResource(R.string.kilex_extensions)
            val extensionsSubtitle = stringResource(R.string.kilex_extensions_subtitle)
            row(extensionsTitle, extensionsSubtitle, "extension", "add-on", "spotify") {
                SettingsRow(
                    icon = SfIcons.Puzzle,
                    title = extensionsTitle,
                    subtitle = extensionsSubtitle,
                    onClick = onExtensions,
                )
            }
        }

        if (shows(SettingsCategory.STORAGE)) SearchableSettingsGroup(search, category = SettingsCategory.STORAGE, header = stringResource(R.string.downloads)) {
            val downloadQualityTitle = stringResource(R.string.download_quality)
            row(downloadQualityTitle, "offline", "lossless") {
                StepSliderRow(
                    icon = SfIcons.Download,
                    title = downloadQualityTitle,
                    subtitle = stringResource(R.string.download_quality_subtitle, downloadQuality.perTrack),
                    labels = DownloadQuality.entries.map { it.localizedLabel() },
                    selectedIndex = DownloadQuality.entries.indexOf(downloadQuality),
                    onSelect = { AppSettings.setDownloadQuality(DownloadQuality.entries[it]) },
                )
            }
            // Reads as part of Download quality above it, not as a setting
            // of its own — same treatment as Play animated cover over
            // cellular gets under Animated cover art.
            val downloadWifiOnlyTitle = stringResource(R.string.download_wifi_only)
            row(downloadWifiOnlyTitle, "wi-fi", "cellular", divided = false) {
                SettingsSubRow(
                    title = downloadWifiOnlyTitle,
                    checked = wifiOnlyDownloads,
                    onCheckedChange = AppSettings::setWifiOnlyDownloads,
                    badge = stringResource(R.string.blocking).takeIf { wifiOnlyDownloads && metered == true },
                )
            }
            // METH: a listener's request: keep small downloads for offline, stream the best quality online.
            val streamOverTitle = stringResource(R.string.meth_stream_over_downloads)
            row(streamOverTitle, "lossless", "quality", "online", "offline", "stream", divided = false) {
                val streamOver by AppSettings.streamOverDownloads.collectAsStateWithLifecycle()
                SettingsSubRow(
                    title = streamOverTitle,
                    checked = streamOver,
                    onCheckedChange = AppSettings::setStreamOverDownloads,
                    subtitle = stringResource(R.string.meth_stream_over_downloads_sub),
                    titleMaxLines = 2,
                )
            }
            // METH: was the "Also save to the Music folder" switch; the same setting as two tiles,
            // with the card that moves older songs (DownloadPlaceSettings.kt).
            val saveToTitle = stringResource(R.string.meth_save_downloads_to)
            row(
                saveToTitle, stringResource(R.string.export_compatible_downloads), "music folder",
                "storage", "location", "external", "uninstall", "usb", "computer", "move",
            ) {
                DownloadPlaceSetting(saveToTitle)
            }
            val syncPlaylistsTitle = stringResource(R.string.sync_downloaded_playlists)
            row(syncPlaylistsTitle, "playlist", "new songs", "background", "automatic") {
                SettingsSubRow(
                    title = syncPlaylistsTitle,
                    checked = syncDownloadedPlaylists,
                    onCheckedChange = AppSettings::setSyncDownloadedPlaylists,
                    subtitle = stringResource(R.string.sync_downloaded_playlists_subtitle),
                )
            }
            val downloadLikedTitle = stringResource(R.string.download_liked_songs)
            row(downloadLikedTitle, "liked", "favorites", "offline", "automatic", "spotify", "youtube music") {
                Column {
                    SettingsSubRow(
                        title = downloadLikedTitle,
                        checked = downloadLikedSongs,
                        onCheckedChange = AppSettings::setDownloadLikedSongs,
                        subtitle = stringResource(R.string.download_liked_songs_subtitle),
                    )
                    // METH: whose likes, once Spotify is added (Both, YouTube Music, Spotify).
                    if (downloadLikedSongs && sourcesExtension != null) LikedFromPicker()
                }
            }
        }

        if (shows(SettingsCategory.STORAGE)) SearchableSettingsGroup(search, category = SettingsCategory.STORAGE, header = stringResource(R.string.meth_set_g_cache)) {
            val showCacheFolderTitle = stringResource(R.string.show_cache_folder)
            row(showCacheFolderTitle, "cache", "cached songs", "library", "folder") {
                SettingsRow(
                    icon = SfIcons.Cached,
                    title = showCacheFolderTitle,
                    subtitle = stringResource(R.string.show_cache_folder_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = showCacheFolder,
                            onCheckedChange = AppSettings::setShowCacheFolder,
                        )
                    },
                    onClick = { AppSettings.setShowCacheFolder(!showCacheFolder) },
                )
            }
            val songCacheLimitTitle = stringResource(R.string.song_cache_limit)
            row(songCacheLimitTitle, "cache", "space", "unlimited") {
                SliderRow(
                    icon = SfIcons.Storage,
                    title = songCacheLimitTitle,
                    subtitle = when {
                        cacheUnlimited -> stringResource(R.string.song_cache_unlimited_subtitle)
                        cacheLimitMb > CACHE_WARNING_MB ->
                            stringResource(R.string.song_cache_large_subtitle, cacheLimitLabel)
                        else -> stringResource(R.string.song_cache_limit_subtitle)
                    },
                    value = cacheLimitLabel,
                    sliderValue = cacheLimitMb.toFloat(),
                    onSliderValue = {
                        AppSettings.setAudioCacheLimitBytes(it.roundToInt().toLong() * 1024 * 1024)
                    },
                    valueRange = (AppSettings.DEFAULT_CACHE_LIMIT_BYTES / (1024 * 1024)).toFloat()..
                        CACHE_UNLIMITED_STOP_MB.toFloat(),
                    steps = 19,
                )
            }
            // METH: each Clear row says how much it frees, read off the phone (not guessed).
            val cacheChanges by AudioCache.contentsChanged.collectAsStateWithLifecycle()
            var imageCacheCleared by remember { mutableStateOf(0) }
            var songCacheBytes by remember { mutableStateOf(0L) }
            var imageCacheBytes by remember { mutableStateOf(0L) }
            LaunchedEffect(cacheChanges, imageCacheCleared, confirmClearSongCache) {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    songCacheBytes = AudioCache.usedBytes()
                    imageCacheBytes = runCatching { SingletonImageLoader.get(context).diskCache?.size ?: 0L }.getOrDefault(0L)
                }
            }
            fun frees(bytes: Long, fallback: String) =
                if (bytes > 0) context.getString(R.string.meth_cache_frees, android.text.format.Formatter.formatShortFileSize(context, bytes)) else fallback
            val clearSongCacheTitle = stringResource(R.string.clear_song_cache)
            row(clearSongCacheTitle, "cache", "free space") {
                SettingsRow(
                    icon = SfIcons.DeleteSweep,
                    title = clearSongCacheTitle,
                    subtitle = frees(songCacheBytes, stringResource(R.string.clear_song_cache_subtitle)),
                    onClick = { confirmClearSongCache = true },
                )
            }
            val clearImageCacheTitle = stringResource(R.string.clear_image_cache)
            row(clearImageCacheTitle, "cache", "artwork", "free space") {
                SettingsRow(
                    icon = SfIcons.Trash,
                    title = clearImageCacheTitle,
                    subtitle = frees(imageCacheBytes, stringResource(R.string.clear_image_cache_subtitle)),
                    onClick = {
                        val loader = SingletonImageLoader.get(context)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        imageCacheCleared++
                        Toast.makeText(context, context.getString(R.string.image_cache_cleared), Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }

        if (shows(SettingsCategory.LOCAL_MUSIC)) SearchableSettingsGroup(search, category = SettingsCategory.LOCAL_MUSIC, header = stringResource(R.string.meth_set_p_local)) {
            val localMusicFolderTitle = stringResource(R.string.local_music_folder)
            row(localMusicFolderTitle, "folder", "offline", "files") {
                SettingsRow(
                    icon = SfIcons.Folder,
                    title = localMusicFolderTitle,
                    subtitle = LocalMediaRepository.selectedFolderLabel(localMusicFolderUri)
                        ?: stringResource(R.string.all_audio_folders),
                    onClick = { localMusicFolderPicker.launch(null) },
                )
            }
            if (localMusicFolderUri.isNotBlank()) {
                val useAllAudioFoldersTitle = stringResource(R.string.use_all_audio_folders)
                row(useAllAudioFoldersTitle, "folder") {
                    SettingsRow(
                        icon = SfIcons.LibraryMusic,
                        title = useAllAudioFoldersTitle,
                        subtitle = stringResource(R.string.use_all_audio_folders_subtitle),
                        onClick = { AppSettings.setLocalMusicFolderUri("") },
                    )
                }
            }
            val filterNonMusicAudioTitle = stringResource(R.string.filter_non_music_audio)
            row(filterNonMusicAudioTitle, "podcast", "recording") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = filterNonMusicAudioTitle,
                    subtitle = stringResource(R.string.filter_non_music_audio_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = filterNonMusicAudio,
                            onCheckedChange = AppSettings::setFilterNonMusicAudio,
                        )
                    },
                    onClick = { AppSettings.setFilterNonMusicAudio(!filterNonMusicAudio) },
                )
            }
        }

        if (shows(SettingsCategory.CONNECTED)) SearchableSettingsGroup(search, category = SettingsCategory.CONNECTED, header = stringResource(R.string.meth_set_p_connected)) {
            row("Discord", "rich presence", "status", "profile", "activity") {
                DiscordSettingsRow(onClick = onDiscord)
            }
            val scrobblingTitle = stringResource(R.string.meth_set_scrobbling)
            row(scrobblingTitle, "last.fm", "lastfm", "listenbrainz", "scrobble", "scrobbling") {
                SettingsRow(
                    icon = SfIcons.Cloud,
                    title = scrobblingTitle,
                    subtitle = stringResource(R.string.meth_set_scrobbling_sub),
                    onClick = onAccountScrobbling,
                )
            }
            val blockedGenresTitle = stringResource(R.string.blocked_genres)
            row(blockedGenresTitle, "genre", "phonk", "filter", "hide", "block", "songs") {
                SettingsRow(
                    icon = SfIcons.FilterAlt,
                    title = blockedGenresTitle,
                    subtitle = if (blockedGenres.isEmpty()) {
                        stringResource(R.string.blocked_genres_sub)
                    } else {
                        blockedGenres.sorted().joinToString(", ") { it.replaceFirstChar(Char::uppercase) }
                    },
                    onClick = { showBlockedGenresDialog = true },
                )
            }
            val gigCityTitle = stringResource(R.string.gig_city)
            row(gigCityTitle, "gigs", "tour", "concert", "near you", "city") {
                SettingsRow(
                    icon = SfIcons.Pin,
                    title = gigCityTitle,
                    subtitle = gigCity.ifBlank { stringResource(R.string.gig_city_sub) },
                    onClick = { showGigCityDialog = true },
                )
            }
        }

        if (shows(SettingsCategory.BACKUP)) SearchableSettingsGroup(search, category = SettingsCategory.BACKUP, header = stringResource(R.string.replay)) {
            val replayTitle = stringResource(R.string.replay)
            row(replayTitle, "stats", "history", "wrapped") {
                SettingsRow(
                    icon = SfIcons.BarChart,
                    title = replayTitle,
                    subtitle = stringResource(R.string.replay_subtitle),
                    onClick = onOpenReplay,
                )
            }
            val workOutGenresTitle = stringResource(R.string.work_out_genres)
            row(workOutGenresTitle, "genre", "replay") {
                SettingsRow(
                    icon = SfIcons.LocalOffer,
                    title = workOutGenresTitle,
                    subtitle = if (replayGenres) {
                        stringResource(R.string.replay_genres_enabled_subtitle)
                    } else {
                        stringResource(R.string.replay_genres_disabled_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = replayGenres,
                            onCheckedChange = AppSettings::setReplayGenres,
                        )
                    },
                    onClick = { AppSettings.setReplayGenres(!replayGenres) },
                )
            }
        }

        if (shows(SettingsCategory.BACKUP)) SearchableSettingsGroup(search, category = SettingsCategory.BACKUP, header = stringResource(R.string.meth_set_g_backup)) {
            val driveBackupTitle = stringResource(R.string.drive_backup_title)
            row(driveBackupTitle, "backup", "restore", "google", "drive", "cloud") {
                DriveBackupSettingsRow(title = driveBackupTitle, onClick = onDriveBackup)
            }
            val exportDataTitle = stringResource(R.string.export_data)
            row(exportDataTitle, "backup") {
                SettingsRow(
                    icon = SfIcons.FileUpload,
                    title = exportDataTitle,
                    subtitle = exportStatus ?: stringResource(R.string.export_data_subtitle),
                    onClick = {
                        pendingExportOptions = Backup.ExportOptions()
                        exportPicker.launch(Backup.suggestedName())
                    },
                )
            }
            val exportWithLoginsTitle = stringResource(R.string.export_with_logins)
            row(exportWithLoginsTitle, "backup", "login", "password", "encrypted", "aes") {
                SettingsRow(
                    icon = SfIcons.Key,
                    title = exportWithLoginsTitle,
                    subtitle = stringResource(R.string.export_with_logins_sub),
                    onClick = { showEncryptedExport = true },
                )
            }
            val importDataTitle = stringResource(R.string.import_data)
            row(importDataTitle, "backup", "restore") {
                SettingsRow(
                    icon = SfIcons.FileDownload,
                    title = importDataTitle,
                    subtitle = importStatus ?: stringResource(R.string.import_data_subtitle),
                    onClick = { confirmImport = true },
                )
            }
        }

        if (shows(SettingsCategory.LOOK)) SearchableSettingsGroup(search, category = SettingsCategory.LOOK, header = stringResource(R.string.meth_set_g_theme_colour)) {
            val themeTitle = stringResource(R.string.theme)
            row(themeTitle, "dark mode", "light mode") {
                SettingsRow(icon = SfIcons.Brightness, title = themeTitle)
                TilePicker(
                    options = ThemeMode.entries.map { m ->
                        TileOption(
                            m.localizedLabel(),
                            icon = when (m) {
                                ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                ThemeMode.DARK -> Icons.Rounded.DarkMode
                            },
                        )
                    },
                    selectedIndex = ThemeMode.entries.indexOf(theme),
                    onSelect = { AppSettings.setThemeMode(ThemeMode.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val accentTitle = stringResource(R.string.meth_accent_title)
            row(accentTitle, "accent", "colour", "color", "toggle colour") {
                SettingsRow(icon = SfIcons.Palette, title = accentTitle, subtitle = stringResource(R.string.meth_accent_sub))
                AccentPicker()
            }
            val fontTitle = stringResource(R.string.font)
            row(fontTitle, "typeface", "sf pro", "legacy") {
                SettingsRow(
                    icon = SfIcons.Font,
                    title = fontTitle,
                    subtitle = appFont.description(),
                )
                TilePicker(
                    options = AppFont.entries.map { f -> TileOption(f.localizedLabel(), art = { FontArt(f) }) },
                    selectedIndex = AppFont.entries.indexOf(appFont),
                    onSelect = { AppSettings.setAppFont(AppFont.entries[it]) },
                    modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                )
            }
            val appLanguageTitle = stringResource(R.string.app_language)
            // METH: Language has its own row on the main Settings page; on the Look page it
            // would be a second copy, so here it only answers a search.
            if (searching) row(appLanguageTitle, "locale", "translate") {
                val selectedLanguage = AppCompatDelegate.getApplicationLocales().get(0)?.toLanguageTag()
                    ?: Locale.getDefault().toLanguageTag()
                SettingsRow(
                    icon = SfIcons.Language,
                    title = appLanguageTitle,
                    subtitle = stringResource(languageDisplayNameRes(selectedLanguage)),
                    onClick = onAppLanguage,
                )
            }
            val appIconTitle = stringResource(R.string.app_icon)
            row(appIconTitle, "icon", "launcher", "logo") {
                var selectedIcon by remember { mutableStateOf(AppIcon.current(context)) }
                SettingsRow(icon = SfIcons.Apps, title = appIconTitle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState(), flingBehavior = methFlingBehavior())
                        .padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon.entries.forEach { option ->
                        val selected = option == selectedIcon
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    selectedIcon = option
                                    AppIcon.apply(context, option)
                                }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            // METH: every skull icon is an adaptive icon, drawn through the mask.
                            val preview = option.previewRes
                            if (preview == null) {
                                AndroidView(
                                    factory = { ctx ->
                                        android.widget.ImageView(ctx).apply { setImageResource(option.iconRes) }
                                    },
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(RoundedCornerShape(22.dp)),
                                )
                            } else {
                                Image(
                                    painter = painterResource(preview),
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(68.dp)
                                        .scale(1.5f),
                                )
                            }
                            Text(
                                text = stringResource(option.labelRes),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        }

        // METH: the Quick tiles can be turned off here (SettingsQuick.kt).
        if (shows(SettingsCategory.LOOK)) SearchableSettingsGroup(search, category = SettingsCategory.LOOK, header = stringResource(R.string.meth_set_g_settings_page)) {
            val quickTitle = stringResource(R.string.meth_quick_show)
            row(quickTitle, "quick", "tiles", "shortcuts", "panel") {
                val quickOn by AppSettings.quickPanelShown.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.SquareGrid,
                    title = quickTitle,
                    subtitle = stringResource(R.string.meth_quick_show_sub),
                    trailing = { com.meth.music.ui.components.IosSwitch(checked = quickOn, onCheckedChange = AppSettings::setQuickPanelShown) },
                    onClick = { AppSettings.setQuickPanelShown(!quickOn) },
                )
            }
        }

        if (shows(SettingsCategory.LOOK)) SearchableSettingsGroup(search, category = SettingsCategory.LOOK, header = stringResource(R.string.meth_set_g_pictures)) {
            // Listed at every width: the page itself keeps the framed sleeve
            // wherever a square the window's width wouldn't fit — see
            // [ReleaseHeader].
            val fullScreenDetailCoverTitle = stringResource(R.string.full_screen_detail_cover)
            row(fullScreenDetailCoverTitle, "artwork", "album", "playlist", "cover") {
                SettingsRow(
                    icon = SfIcons.Album,
                    title = fullScreenDetailCoverTitle,
                    subtitle = stringResource(R.string.full_screen_detail_cover_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = fullBleedDetailArtwork,
                            onCheckedChange = AppSettings::setFullBleedDetailArtwork,
                        )
                    },
                    onClick = { AppSettings.setFullBleedDetailArtwork(!fullBleedDetailArtwork) },
                )
            }
            val squareVideoThumbnailsTitle = stringResource(R.string.square_video_thumbnails)
            row(squareVideoThumbnailsTitle, "video", "thumbnail", "cover", "artwork", "player") {
                SettingsRow(
                    icon = SfIcons.SquareGrid,
                    title = squareVideoThumbnailsTitle,
                    subtitle = stringResource(R.string.square_video_thumbnails_subtitle),
                    trailing = {
                        IosSwitch(
                            checked = squareVideoThumbnails,
                            onCheckedChange = AppSettings::setSquareVideoThumbnails,
                        )
                    },
                    onClick = { AppSettings.setSquareVideoThumbnails(!squareVideoThumbnails) },
                )
            }
        }

        if (shows(SettingsCategory.LOOK)) SearchableSettingsGroup(search, category = SettingsCategory.LOOK, header = stringResource(R.string.meth_set_g_effects_look)) {
            // METH: one tap for the four look switches below. It only sets those same switches;
            // a mix of them that matches none of the three shows nothing picked ("Custom").
            val presetTitle = stringResource(R.string.meth_speed_preset)
            row(presetTitle, "battery", "smooth", "looks", "preset") {
                val glassOn = liquidGlass && liquidGlassSupported
                val looksOn = !reduceAnimation && !reduceDynamicBlur && !disableBlendEffects
                val preset = when {
                    reduceAnimation && reduceDynamicBlur && disableBlendEffects && !glassOn -> 0
                    looksOn && !glassOn -> 1
                    looksOn && glassOn -> 2
                    else -> -1
                }
                SettingsRow(
                    icon = SfIcons.Battery,
                    title = presetTitle,
                    subtitle = stringResource(if (preset < 0) R.string.meth_speed_custom else R.string.meth_speed_preset_sub),
                )
                TilePicker(
                    options = listOf(
                        TileOption(stringResource(R.string.meth_speed_battery), SfIcons.Battery),
                        TileOption(stringResource(R.string.meth_speed_balanced), SfIcons.Performance),
                        TileOption(stringResource(R.string.meth_speed_looks), SfIcons.Sparkles),
                    ),
                    selectedIndex = preset,
                    disabled = if (liquidGlassSupported) emptySet() else setOf(2),
                    onSelect = { index ->
                        val saving = index == 0
                        AppSettings.setReduceAnimation(saving)
                        AppSettings.setReduceDynamicBlur(saving)
                        AppSettings.setDisableBlendEffects(saving)
                        if (liquidGlassSupported) AppSettings.setLiquidGlass(index == 2)
                    },
                    modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 12.dp),
                )
            }
            val reduceAnimationTitle = stringResource(R.string.meth_set_motion)
            row(reduceAnimationTitle, "motion") {
                SettingsRow(
                    icon = SfIcons.Animation,
                    title = reduceAnimationTitle,
                    subtitle = stringResource(R.string.meth_set_motion_sub),
                    trailing = {
                        IosSwitch(
                            checked = !reduceAnimation,
                            onCheckedChange = { AppSettings.setReduceAnimation(!it) },
                        )
                    },
                    onClick = { AppSettings.setReduceAnimation(!reduceAnimation) },
                )
            }
            val reduceDynamicBlurTitle = stringResource(R.string.meth_set_frosted)
            row(reduceDynamicBlurTitle, "blur", "performance") {
                SettingsRow(
                    icon = SfIcons.BlurOn,
                    title = reduceDynamicBlurTitle,
                    subtitle = stringResource(R.string.meth_set_frosted_sub),
                    trailing = {
                        IosSwitch(
                            checked = !reduceDynamicBlur,
                            onCheckedChange = { AppSettings.setReduceDynamicBlur(!it) },
                        )
                    },
                    onClick = { AppSettings.setReduceDynamicBlur(!reduceDynamicBlur) },
                )
            }
            val disableBlendEffectsTitle = stringResource(R.string.meth_set_tint)
            row(disableBlendEffectsTitle, "blend", "blending", "colour", "color", "tint", "player", "menu") {
                SettingsRow(
                    icon = SfIcons.Tint,
                    title = disableBlendEffectsTitle,
                    subtitle = stringResource(R.string.meth_set_tint_sub),
                    trailing = {
                        IosSwitch(
                            checked = !disableBlendEffects,
                            onCheckedChange = { AppSettings.setDisableBlendEffects(!it) },
                        )
                    },
                    onClick = { AppSettings.setDisableBlendEffects(!disableBlendEffects) },
                )
            }
            val liquidGlassTitle = stringResource(R.string.liquid_glass)
            row(liquidGlassTitle, "glass", "blur") {
                SettingsRow(
                    icon = SfIcons.Glass,
                    title = liquidGlassTitle,
                    subtitle = stringResource(
                        if (liquidGlassSupported) {
                            R.string.liquid_glass_subtitle
                        } else {
                            R.string.liquid_glass_unavailable
                        },
                    ),
                    enabled = liquidGlassSupported,
                    trailing = {
                        IosSwitch(
                            checked = liquidGlass,
                            onCheckedChange = AppSettings::setLiquidGlass,
                            enabled = liquidGlassSupported,
                        )
                    },
                    onClick = { AppSettings.setLiquidGlass(!liquidGlass) },
                )
            }
            // One line each, like Direct Source Stream under Sources, and only
            // while Liquid Glass is on: they qualify the glass rather than standing
            // on their own. Progressive Blur has its own switch because it costs
            // frames of its own. Reduce dynamic blur turns it off.
            if (liquidGlass && liquidGlassSupported) {
                val glassPerformanceTitle = stringResource(R.string.glass_performance)
                row(glassPerformanceTitle, "glass", "performance", "refraction", "frosted", "lag", divided = false) {
                    SettingsSubRow(
                        title = glassPerformanceTitle,
                        checked = glassPerformance,
                        onCheckedChange = AppSettings::setGlassPerformance,
                    )
                }
                val progressiveBlurTitle = stringResource(R.string.progressive_blur)
                row(progressiveBlurTitle, "blur", "status bar", "top", divided = false) {
                    SettingsSubRow(
                        title = progressiveBlurTitle,
                        checked = progressiveBlur,
                        onCheckedChange = AppSettings::setProgressiveBlur,
                    )
                }
            }
        }

        if (shows(SettingsCategory.LOOK)) SearchableSettingsGroup(search, category = SettingsCategory.LOOK, header = stringResource(R.string.performance)) {
            val highPerformanceModeTitle = stringResource(R.string.high_performance_mode)
            row(highPerformanceModeTitle, "frame rate", "refresh rate", "hz", "battery", "smooth") {
                SettingsRow(
                    icon = SfIcons.Performance,
                    title = highPerformanceModeTitle,
                    subtitle = if (highPerformanceMode) {
                        stringResource(R.string.high_performance_active, selectedPerformanceRefreshRate)
                    } else {
                        stringResource(R.string.high_performance_subtitle)
                    },
                    trailing = {
                        IosSwitch(
                            checked = highPerformanceMode,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    showPerformanceWarning = true
                                } else {
                                    AppSettings.setHighPerformanceMode(false)
                                }
                            },
                        )
                    },
                    onClick = {
                        if (highPerformanceMode) {
                            AppSettings.setHighPerformanceMode(false)
                        } else {
                            showPerformanceWarning = true
                        }
                    },
                )
            }
            if (highPerformanceMode) {
                val refreshRateTitle = stringResource(R.string.refresh_rate)
                row(refreshRateTitle, "hz", "frame rate") {
                    SettingsRow(
                        icon = SfIcons.FrameRate,
                        title = refreshRateTitle,
                    )
                    SegmentedControl(
                        options = supportedRefreshRates.map { "$it Hz" },
                        selectedIndex = supportedRefreshRates.indexOf(selectedPerformanceRefreshRate),
                        onSelect = { index ->
                            AppSettings.setPerformanceRefreshRate(supportedRefreshRates[index])
                        },
                        modifier = Modifier.padding(
                            start = TEXT_INSET,
                            end = ROW_INSET,
                            bottom = 14.dp,
                        ),
                    )
                }
            }
        }

        if (shows(SettingsCategory.BETA)) SearchableSettingsGroup(
            search, category = SettingsCategory.BETA,
            header = stringResource(R.string.meth_beta_features),
            footer = stringResource(R.string.meth_beta_features_footer),
        ) {
            val singTitle = stringResource(R.string.meth_sing_title_beta)
            row(singTitle, "karaoke", "sing", "vocals", "beta", "ai") {
                val singEnabled by AppSettings.singEnabled.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.Artist,
                    title = singTitle,
                    subtitle = stringResource(R.string.meth_sing_setting_about),
                    trailing = { IosSwitch(checked = singEnabled, onCheckedChange = AppSettings::setSingEnabled) },
                    onClick = { AppSettings.setSingEnabled(!singEnabled) },
                )
            }
            val mixTitle = stringResource(R.string.meth_mix_playlist_title_beta)
            row(mixTitle, "mix", "playlist", "automix", "transition", "beta") {
                val mixOn by AppSettings.mixPlaylistEnabled.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.Sparkles,
                    title = mixTitle,
                    subtitle = stringResource(R.string.meth_mix_playlist_setting_about),
                    trailing = { IosSwitch(checked = mixOn, onCheckedChange = AppSettings::setMixPlaylistEnabled) },
                    onClick = { AppSettings.setMixPlaylistEnabled(!mixOn) },
                )
            }
            val djTitle = stringResource(R.string.meth_dj_beta_title)
            row(djTitle, "dj", "ai", "mix", "beta", "home") {
                val dj by com.meth.music.dj.DjMemory.state.collectAsStateWithLifecycle()
                SettingsRow(
                    icon = SfIcons.Sparkles,
                    title = djTitle,
                    subtitle = stringResource(R.string.kilex_dj_home_sub),
                    trailing = { IosSwitch(checked = !dj.hidden, onCheckedChange = { com.meth.music.dj.DjMemory.setHidden(!it) }) },
                    onClick = { com.meth.music.dj.DjMemory.setHidden(!dj.hidden) },
                )
                // METH: where the DJ card sits on Home, each place drawn on a tiny Home page.
                if (!dj.hidden) {
                    Text(
                        stringResource(R.string.meth_dj_place),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = TEXT_INSET, end = ROW_INSET, bottom = 8.dp),
                    )
                    TilePicker(
                        options = listOf(R.string.meth_dj_place_top, R.string.meth_dj_place_after, R.string.meth_dj_place_bottom)
                            .mapIndexed { i, label ->
                                TileOption(
                                    stringResource(label),
                                    icon = when (i) {
                                        0 -> Icons.Rounded.VerticalAlignTop
                                        1 -> Icons.Rounded.VerticalAlignCenter
                                        else -> Icons.Rounded.VerticalAlignBottom
                                    },
                                )
                            },
                        selectedIndex = dj.place.coerceIn(0, 2),
                        onSelect = com.meth.music.dj.DjMemory::setPlace,
                        modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, bottom = 14.dp),
                    )
                }
            }
        }


        // Read after every group above has had its turn at the query, which is
        // what makes this an accurate "nothing here" rather than a guess.
        if (searching && !search.anyMatch) {
            MessageState(stringResource(R.string.settings_search_empty, searchQuery))
        }

        // The version line is the page's colophon, not a setting: it belongs to
        // the whole list, so it goes when the list is narrowed to a few rows.
        if (section == null && searchQuery.isBlank()) {
        Text(
            // METH: the app's name, its version and that it's a pre-release. No links yet.
            text = buildAnnotatedString {
                append(stringResource(R.string.meth_footer, version))
                append("\n")
                append(stringResource(R.string.meth_full_name))
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 24.dp, bottom = 8.dp),
        )
        }
    }

    // Everything in the Cached songs folder goes with it, so say so first.
    if (confirmClearSongCache) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { confirmClearSongCache = false },
            title = { Text(stringResource(R.string.clear_song_cache_title)) },
            text = { Text(stringResource(R.string.clear_song_cache_warning)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearSongCache = false
                    AudioCache.clear {
                        Toast.makeText(context, context.getString(R.string.song_cache_cleared), Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text(stringResource(R.string.clear))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearSongCache = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Deleting also turns Automix off: left on, its next analysis pass would
    // simply download the model again.
    if (confirmDeleteAutomixModel) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { confirmDeleteAutomixModel = false },
            title = { Text(stringResource(R.string.automix_model_delete_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.automix_model_delete_warning,
                        (AutomixModels.totalBytes / 1_000_000).toInt(),
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDeleteAutomixModel = false
                    AppSettings.setSmartFadeEnabled(false)
                    AutomixModels.delete()
                }) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAutomixModel = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showEncryptedExport) {
        var passwordInput by remember { mutableStateOf("") }
        var confirmInput by remember { mutableStateOf("") }
        var passwordError by remember { mutableStateOf<String?>(null) }
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { showEncryptedExport = false },
            title = { Text(stringResource(R.string.export_with_logins)) },
            text = {
                Column {
                    Text(stringResource(R.string.export_with_logins_text))
                    Spacer(Modifier.height(12.dp))
                    if (passwordError != null) {
                        Text(
                            text = passwordError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(stringResource(R.string.backup_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = confirmInput,
                        onValueChange = { confirmInput = it },
                        label = { Text(stringResource(R.string.backup_password_confirm)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    passwordError = when {
                        passwordInput.length < 6 -> context.getString(R.string.backup_password_short)
                        passwordInput != confirmInput -> context.getString(R.string.backup_password_mismatch)
                        else -> null
                    }
                    if (passwordError == null) {
                        pendingExportOptions = Backup.ExportOptions(
                            includeCredentials = true,
                            password = passwordInput,
                        )
                        showEncryptedExport = false
                        exportPicker.launch(Backup.suggestedName())
                    }
                }) {
                    Text(stringResource(R.string.choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEncryptedExport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    // Asked before the picker opens rather than after a file is chosen: the
    // thing being confirmed is that this device's own history is about to be
    // thrown away, and that is true whichever file gets picked.
    if (confirmImport) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { confirmImport = false },
            title = { Text(stringResource(R.string.import_backup_title)) },
            text = {
                var importPassword by remember { mutableStateOf("") }
                Column {
                    Text(stringResource(R.string.import_backup_warning))
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = importPassword,
                        onValueChange = {
                            importPassword = it
                            pendingImportPassword = it.trim().ifBlank { null }
                        },
                        label = { Text(stringResource(R.string.import_backup_password)) },
                        placeholder = { Text(stringResource(R.string.import_backup_password_hint)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmImport = false
                    importPicker.launch(arrayOf("*/*"))
                }) {
                    Text(stringResource(R.string.choose_file))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmImport = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceWarning) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { showPerformanceWarning = false },
            title = { Text(stringResource(R.string.high_performance_before_enabling)) },
            text = { Text(stringResource(R.string.high_performance_battery_warning)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceWarning = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        val settingsIntent = intent.takeIf {
                            it.resolveActivity(context.packageManager) != null
                        } ?: Intent(Settings.ACTION_SETTINGS)
                        batterySettingsLauncher.launch(settingsIntent)
                    },
                ) {
                    Text(stringResource(R.string.open_battery_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceWarning = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showPerformanceConfirmation) {
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { showPerformanceConfirmation = false },
            title = { Text(stringResource(R.string.enable_high_performance_title)) },
            text = { Text(stringResource(R.string.enable_high_performance_confirmation)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showPerformanceConfirmation = false
                        AppSettings.setHighPerformanceMode(true)
                    },
                ) {
                    Text(stringResource(R.string.enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPerformanceConfirmation = false }) {
                    Text(stringResource(R.string.not_yet))
                }
            },
        )
    }

    if (spicySettings) {
        com.meth.music.ui.components.SpicySettingsDialog(onClose = { spicySettings = false })
    }
    if (lockScreenSettings) {
        com.meth.music.ui.components.LockScreenSettingsDialog(onClose = { lockScreenSettings = false })
    }

    if (showBlockedGenresDialog) {
        com.meth.music.ui.components.BlockedGenresDialog(
            blocked = blockedGenres,
            onClose = { showBlockedGenresDialog = false },
        )
    }

    if (showIpodCustomize) {
        com.meth.music.ui.components.IpodCustomizeDialog(onClose = { showIpodCustomize = false })
    }

    if (showGigCityDialog) {
        var cityInput by remember { mutableStateOf(gigCity) }
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { showGigCityDialog = false },
            title = { Text(stringResource(R.string.gig_city)) },
            text = {
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = { cityInput = it },
                    label = { Text(stringResource(R.string.gig_city_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setGigCity(cityInput)
                    showGigCityDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showGigCityDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showListenBrainzTokenDialog) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { showListenBrainzTokenDialog = false },
            title = { Text(stringResource(R.string.listenbrainz_token)) },
            text = {
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text(stringResource(R.string.api_token)) },
                    singleLine = true,
                    trailingIcon = { com.meth.music.ui.components.PasteLinkButton(onPaste = { tokenInput = it }) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AppSettings.setListenBrainzToken(tokenInput.trim())
                    showListenBrainzTokenDialog = false
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showListenBrainzTokenDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (showLastfmLoginDialog) {
        var usernameInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var lastfmError by remember { mutableStateOf<String?>(null) }
        var lastfmLoading by remember { mutableStateOf(false) }
        com.meth.music.ui.components.MethAlertDialog(
            onDismissRequest = { if (!lastfmLoading) showLastfmLoginDialog = false },
            title = { Text(stringResource(R.string.lastfm_login)) },
            text = {
                Column {
                    if (lastfmError != null) {
                        Text(
                            text = lastfmError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it },
                        label = { Text(stringResource(R.string.username)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text(stringResource(R.string.password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        lastfmLoading = true
                        lastfmError = null
                        scrobbleScope.launch {
                            try {
                                // Use the credentials supplied for this build.
                                LastFM.initialize(
                                    apiKey = AppSettings.lastfmApiKey.value,
                                    secret = AppSettings.lastfmSecret.value,
                                )
                                LastFM.getMobileSession(usernameInput.trim(), passwordInput)
                                    .onSuccess { auth ->
                                        AppSettings.setLastfmSessionKey(auth.session.key)
                                        AppSettings.setLastfmUsername(auth.session.name)
                                        AppSettings.setLastfmEnabled(true)
                                        showLastfmLoginDialog = false
                                    }
                                    .onFailure { e ->
                                        lastfmError = e.message ?: context.getString(R.string.login_failed)
                                    }
                            } catch (e: Exception) {
                                lastfmError = e.message ?: context.getString(R.string.login_failed)
                            } finally {
                                lastfmLoading = false
                            }
                        }
                    },
                    enabled = !lastfmLoading && usernameInput.isNotBlank() && passwordInput.isNotBlank(),
                ) {
                    Text(stringResource(if (lastfmLoading) R.string.signing_in else R.string.sign_in))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLastfmLoginDialog = false }, enabled = !lastfmLoading) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

}

/** "3 months of listening" — the unit a backup is actually measured in. */
internal fun Context.countOfMonths(months: Int): String = if (months == 0) {
    getString(R.string.no_listening_history)
} else {
    resources.getQuantityString(R.plurals.listening_month_count, months, months)
}

@Composable
private fun AudioQuality.localizedLabel(): String = stringResource(
    when (this) {
        AudioQuality.LOW -> R.string.low
        AudioQuality.MEDIUM -> R.string.medium
        AudioQuality.HIGH -> R.string.high
        AudioQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun DownloadQuality.localizedLabel(): String = stringResource(
    when (this) {
        DownloadQuality.STANDARD -> R.string.standard
        DownloadQuality.HIGH -> R.string.high
        DownloadQuality.LOSSLESS -> R.string.lossless
    },
)

@Composable
private fun ThemeMode.localizedLabel(): String = stringResource(
    when (this) {
        ThemeMode.SYSTEM -> R.string.system
        ThemeMode.LIGHT -> R.string.light
        ThemeMode.DARK -> R.string.dark
    },
)

@Composable
private fun PlayerTheme.localizedLabel(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default
        PlayerTheme.LEGACY -> R.string.player_theme_legacy
        PlayerTheme.SIMPLE -> R.string.player_theme_simple
        PlayerTheme.IPOD -> R.string.player_theme_ipod
    },
)

@Composable
private fun PlayerTheme.description(): String = stringResource(
    when (this) {
        PlayerTheme.DEFAULT -> R.string.player_theme_default_subtitle
        PlayerTheme.LEGACY -> R.string.player_theme_legacy_subtitle
        PlayerTheme.SIMPLE -> R.string.player_theme_simple_subtitle
        PlayerTheme.IPOD -> R.string.player_theme_ipod_subtitle
    },
)

@Composable
private fun AppFont.localizedLabel(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default
        AppFont.LEGACY -> R.string.font_legacy
    },
)

/** The typeface each [AppFont] sets, named under its label. */
@Composable
private fun AppFont.description(): String = stringResource(
    when (this) {
        AppFont.DEFAULT -> R.string.font_default_subtitle
        AppFont.LEGACY -> R.string.font_legacy_subtitle
    },
)

@Composable
private fun AutomixPerformanceMode.localizedLabel(): String = stringResource(
    when (this) {
        AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient
        AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced
        AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance
    },
)

/**
 * Hands the device's own effect panel this app's audio session.
 *
 * Shared with [EqualizerScreen], which offers the same escape hatch a second
 * time next to the equaliser it might be an alternative to.
 */
internal fun openEqualizer(context: Context, sessionId: Int) {
    val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
        putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
    }
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, context.getString(R.string.no_equalizer), Toast.LENGTH_SHORT).show()
    }
}

/** Above this, the cache limit slider's subtitle warns rather than reassures. */
private const val CACHE_WARNING_MB = 2048

/**
 * Where the cache limit slider's "Unlimited" stop sits: one 512MB step past
 * [AppSettings.MAX_CACHE_LIMIT_BYTES], so the fixed sizes keep their positions.
 */
private const val CACHE_UNLIMITED_STOP_MB = 10 * 1024 + 512

/** "512 MB", "2 GB", "2.5 GB" — whichever reads more naturally at that size. */
private fun formatCacheSize(mb: Int): String {
    if (mb < 1024) return "$mb MB"
    val gb = mb / 1024f
    return if (gb == gb.toInt().toFloat()) "${gb.toInt()} GB" else "%.1f GB".format(Locale.ROOT, gb)
}

/** Who you're signed in as, straight from YouTube Music's account menu. */
@Composable
internal fun AccountCard(
    signedIn: Boolean,
    account: Account?,
    onSignIn: () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Sits inside a [SettingsGroup] that already supplies the card, so draws none of its own. */
    grouped: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (grouped) {
                    Modifier
                } else {
                    Modifier
                        .padding(horizontal = GROUP_INSET)
                        .clip(GroupShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                },
            )
            .then(
                when {
                    signedIn && onClick != null -> Modifier.clickable(onClick = onClick)
                    !signedIn -> Modifier.clickable(onClick = onSignIn)
                    else -> Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (account?.thumbnailUrl != null) {
            AsyncImage(
                model = account.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(52.dp).clip(CircleShape),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.outline),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    SfIcons.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = account?.name
                    ?: stringResource(if (signedIn) R.string.signed_in else R.string.not_signed_in),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = account?.email?.takeIf { it.isNotBlank() }
                    ?: stringResource(
                        if (signedIn) R.string.youtube_music_account else R.string.tap_to_sign_in_google,
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (!signedIn) {
            Spacer(Modifier.width(8.dp))
            Chevron()
        }
    }
}

/**
 * A setting the bit-perfect output bypasses, faded and closed to touch while
 * that output is ready. With the mode on but its DAC unplugged the setting
 * works, and looks it.
 *
 * Only the touches that would change something are taken, so the page still
 * scrolls when a swipe starts on one of these rows: the press and the
 * release (no ripple, no click, no switch flip) and a sideways drag (no
 * slider). A vertical drag is left alone, and the list's scrolling still
 * starts from a press that was taken, so it scrolls as from any other row.
 */
@Composable
private fun BypassedByBitPerfect(bypassed: Boolean, content: @Composable () -> Unit) {
    val alpha by animateFloatAsState(if (bypassed) 0.38f else 1f, label = "bypassed")
    // A Column, not a Box: a row can be several stacked pieces (a title row
    // and its control), and a Box would draw them over one another.
    Column(
        Modifier
            .alpha(alpha)
            .then(
                if (bypassed) {
                    Modifier.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).consume()
                            var sideways: Boolean? = null
                            var travel = Offset.Zero
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                event.changes.forEach { change ->
                                    when {
                                        change.changedToUpIgnoreConsumed() -> change.consume()
                                        change.positionChanged() -> {
                                            travel += change.positionChange()
                                            if (sideways == null && travel.getDistance() > viewConfiguration.touchSlop / 2) {
                                                sideways = abs(travel.x) > abs(travel.y)
                                            }
                                            if (sideways == true) change.consume()
                                        }
                                    }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        content()
    }
}

@Composable
private fun BitPerfectMode.localizedLabel(): String = stringResource(
    when (this) {
        BitPerfectMode.OFF -> R.string.off
        BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android
        BitPerfectMode.DAP_EXCLUSIVE -> R.string.bit_perfect_mode_dap_exclusive
        BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct
    },
)

/** Whether this phone can use [this] at all, independent of what is plugged in. */
private val BitPerfectMode.isSupported: Boolean
    get() = when (this) {
        BitPerfectMode.OFF -> true
        BitPerfectMode.USB_ANDROID -> Build.VERSION.SDK_INT >= 34
        BitPerfectMode.DAP_EXCLUSIVE -> Build.VERSION.SDK_INT >= 27
        BitPerfectMode.USB_DIRECT -> true
    }

@Composable
private fun BitPerfectMode.description(): String = stringResource(
    when {
        this == BitPerfectMode.USB_ANDROID && !isSupported -> R.string.bit_perfect_requires_android_14
        this == BitPerfectMode.DAP_EXCLUSIVE && !isSupported -> R.string.bit_perfect_requires_android_8_1
        this == BitPerfectMode.OFF -> R.string.bit_perfect_mode_off_subtitle
        this == BitPerfectMode.USB_ANDROID -> R.string.bit_perfect_mode_usb_android_subtitle
        this == BitPerfectMode.USB_DIRECT -> R.string.bit_perfect_mode_usb_direct_subtitle
        else -> R.string.bit_perfect_mode_dap_exclusive_subtitle
    },
)

/**
 * What the exclusive output is doing now, rather than what was asked of it:
 * a mode can be on while the playing track still goes through the mixer.
 */
@Composable
private fun bitPerfectSubtitle(mode: BitPerfectMode, status: BitPerfectOutput.Status): String = when {
    mode == BitPerfectMode.OFF || !mode.isSupported -> mode.description()
    status.active && status.dacLimited -> stringResource(
        R.string.bit_perfect_status_dac_limited,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.active && !status.exact -> stringResource(
        R.string.bit_perfect_status_inexact,
        status.deviceName.orEmpty(),
    )
    status.active -> stringResource(
        R.string.bit_perfect_status_active,
        status.deviceName.orEmpty(),
        "%.1f".format(status.sampleRateHz / 1000.0),
        status.outputBits,
    )
    status.fallbackReason != null -> stringResource(R.string.bit_perfect_status_unavailable, status.fallbackReason)
    else -> stringResource(R.string.bit_perfect_status_waiting)
}

// ---- Building blocks --------------------------------------------------------

// METH: the new look's soft card; see SettingsParts.kt.
internal val GroupShape = CardShape
internal val GROUP_INSET = 16.dp
internal val ROW_INSET = 16.dp
/** METH: the round well an icon sits in, not the glyph itself. */
internal val ICON_SIZE = WELL_SIZE
internal val ICON_GAP = 12.dp

/** Where a row's text starts — dividers are inset to match, as on iOS. */
internal val TEXT_INSET = ROW_INSET + ICON_SIZE + ICON_GAP

/**
 * What is typed into the field under the Settings title, and whether anything
 * on the screen has answered to it.
 *
 * A blank query matches everything, so the screen with the field untouched is
 * the screen as it was before there was a field. Rows ask [matches] as they
 * are composed; the empty state at the foot of the list reads [anyMatch] after
 * every group has had its turn, which is why this is made fresh on each pass
 * rather than remembered.
 */
private class SettingsSearch(
    query: String,
    /** Drawing one category's page rather than the main one: its top bar names it. */
    val inPage: Boolean = false,
    /** METH: the page's own title: a card headed with the same words drops the header. */
    val pageTitle: String? = null,
    /** METH: set while searching the main page: results open their page and flash the row. */
    val onJump: ((SettingsCategory, String) -> Unit)? = null,
) {
    // Trimmed, because a trailing space is a typo rather than a search for
    // something ending in one — and on a phone keyboard it is one keystroke
    // away from every word typed.
    val needle = query.trim()

    var anyMatch = false
        private set

    /**
     * METH: cards drawn so far on this pass. Only a page's first card stands in for its
     * heading; a second card (Content Preferences after Sources) keeps its header and its room.
     */
    var groupsDrawn = 0

    fun matches(vararg keywords: String?): Boolean {
        // Meth: every word typed has to be somewhere in the row's words ("dj place" finds
        // "DJ" and "where it sits"), not the whole phrase in one of them.
        val words = needle.split(' ').filter { it.isNotBlank() }
        val hit = needle.isEmpty() ||
            keywords.any { it?.contains(needle, ignoreCase = true) == true } ||
            (words.size > 1 && words.all { w -> keywords.any { it?.contains(w, ignoreCase = true) == true } })
        if (hit) anyMatch = true
        return hit
    }
}

/**
 * Meth: the settings that live on their own pages (Customise Home, Sources), named on the row
 * that opens the page, so searching for one of them finds the way there.
 */
private val CUSTOMISE_HOME_WORDS = arrayOf(
    "home", "rows", "order", "hide", "hidden", "shelves", "customise", "customize",
    "top picks", "mood", "moods",
    "find your mood", "mood pictures", "chips", "reorder", "music videos", "backdrop", "picture", "recents",
    "quick picks", "layout",
)
private val SOURCES_WORDS = arrayOf(
    "addon", "add-on", "lossless", "spotify", "youtube music", "both", "sign in", "likes", "library",
    "quality", "audio quality", "hi-res", "hires", "flac", "cd", "data saver", "confih", "webdav", "smb",
    "download quality", "order", "radio", "explore", "browse", "service",
)

/** Collects the rows of one group that survived the search. */
private class SettingsGroupScope(
    private val search: SettingsSearch,
    private val header: String?,
) {
    class Entry(val divided: Boolean, val content: @Composable () -> Unit, val key: String?)

    val entries = mutableListOf<Entry>()

    /**
     * One searchable setting. [keywords] is everything somebody might type
     * looking for it: its title at least, plus whatever its subtitle or the
     * controls under it say that the title doesn't — "Spotify", say, for the
     * canvas link that lives under Animated cover art.
     *
     * [divided] is false for the rows drawn as part of the row above them
     * rather than as settings in their own right, so they keep hugging their
     * parent when both survive the filter.
     */
    fun row(
        vararg keywords: String?,
        divided: Boolean = true,
        content: @Composable () -> Unit,
    ) {
        // The header counts for every row beneath it: searching "playback"
        // should turn up the playback group entire, not nothing at all.
        if (search.matches(header, *keywords)) entries += Entry(divided, content, keywords.firstOrNull { it != null })
    }
}

/**
 * A [SettingsGroup] whose rows are filtered by the search field, and which
 * takes itself off the screen when none of them are left. Dividers fall
 * between the rows that survived rather than around the gaps left by the ones
 * that didn't, so a filtered card is indistinguishable from a hand-written one.
 *
 * Inline so [content] is not a restartable lambda of its own. It only collects
 * rows into [SettingsGroupScope.entries], and drawing them happens here: as its
 * own recompose scope, a setting it reads — Automix hiding the crossfade
 * slider, say — re-ran it alone, filling a list nothing redrew, and the row
 * only came or went whenever something else recomposed the screen.
 */
@Composable
private inline fun SearchableSettingsGroup(
    search: SettingsSearch,
    header: String? = null,
    footer: String? = null,
    topSpacing: Dp = 26.dp,
    /** METH: the page these rows live on (null on the main page's own groups). */
    category: SettingsCategory? = null,
    /** METH: for rows living on a page of their own (Customise Home): opens it. */
    noinline openPage: (() -> Unit)? = null,
    content: @Composable SettingsGroupScope.() -> Unit,
) {
    val scope = SettingsGroupScope(search, header)
    scope.content()
    if (scope.entries.isEmpty()) return
    // METH: searching from the main page lists each setting with the page it is on; a tap
    // takes you there and the setting flashes (Samsung-style). Rows with no page stay as they are.
    val jump = search.onJump
    if (jump != null && (category != null || openPage != null)) {
        val pageName = category?.let { stringResource(it.title) } ?: header
        search.groupsDrawn++
        SettingsGroup(header = header) {
            scope.entries.forEachIndexed { index, entry ->
                if (index > 0) RowDivider()
                SettingsRow(
                    icon = category?.icon ?: SfIcons.Home,
                    title = entry.key.orEmpty(),
                    subtitle = pageName,
                    titleHighlight = search.needle,
                    onClick = {
                        AppSettings.addSettingsRecent(search.needle)
                        if (category != null) {
                            jump(category, entry.key.orEmpty())
                        } else {
                            SettingsJump.target.value = entry.key
                            openPage?.invoke()
                        }
                    },
                    trailing = { Chevron() },
                )
            }
        }
        return
    }
    // A category's page is titled by its large heading; the header over its
    // first card would only say the same word again. The card takes the
    // header's place, straight under the heading, as on Account's page.
    val inPageHeader = header != null && search.inPage && search.groupsDrawn == 0 && header == search.pageTitle
    search.groupsDrawn++
    SettingsGroup(
        header = header.takeUnless { inPageHeader },
        footer = footer,
        topSpacing = if (inPageHeader) 0.dp else topSpacing,
    ) {
        scope.entries.forEachIndexed { index, entry ->
            when {
                index > 0 && entry.divided -> RowDivider()
                // An undivided row is drawn tight to the top because something
                // it belongs to is usually above it. Filtered down to itself it
                // has nothing to sit under, so it is given that room back.
                index == 0 && !entry.divided -> Spacer(Modifier.height(10.dp))
            }
            CompositionLocalProvider(LocalSubRowStandalone provides entry.divided) {
                // METH: the row a search sent you to flashes here.
                Column(Modifier.jumpHighlight(entry.key)) { entry.content() }
            }
        }
    }
}

/**
 * The large heading a Settings page leads with, under the bar's own small one —
 * the main page's "Settings", and every page opened from it.
 */
@Composable
internal fun SettingsPageTitle(text: String, lead: String? = null) {
    Text(
        text = text,
        style = MaterialTheme.typography.displayLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = if (lead == null) 14.dp else 2.dp),
    )
    // METH: one plain line under the title saying what the page is for.
    if (lead != null) PageLead(lead)
}

/**
 * One inset card of rows, with an uppercase header above and an optional
 * plain-language [footer] below. Rows are separated by [RowDivider].
 */
@Composable
internal fun SettingsGroup(
    header: String? = null,
    footer: String? = null,
    /** Room above the card, where there is no [header] to provide it. */
    topSpacing: Dp = 26.dp,
    content: @Composable () -> Unit,
) {
    // METH: the new look puts the card's name inside the card, in the accent, in plain case.
    Spacer(Modifier.height(if (header != null) 14.dp else topSpacing.coerceAtMost(14.dp)))
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = GROUP_INSET)
            .clip(GroupShape)
            .background(cardColor()),
    ) {
        if (header != null) {
            Text(
                text = header,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 16.dp, bottom = 4.dp),
            )
        }
        content()
        Spacer(Modifier.height(4.dp))
    }
    if (footer != null) {
        Text(
            text = footer,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = GROUP_INSET + 4.dp,
                end = GROUP_INSET + 4.dp,
                top = 8.dp,
            ),
        )
    }
}

@Composable
internal fun RowDivider() {
    HairlineDivider(Modifier.padding(horizontal = ROW_INSET))
}

/**
 * A row's description with what tapping the row does set under it in
 * [actionColor] — for rows whose action is too long to sit on the right.
 */
@Composable
private fun SubtitleWithAction(
    subtitle: String,
    action: String,
    actionColor: Color = MaterialTheme.colorScheme.primary,
) {
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 5,
    )
    Text(
        text = action,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.Medium,
        color = actionColor,
        modifier = Modifier.padding(top = 6.dp),
    )
}

/**
 * The standard row: glyph, title, optional subtitle, and on the right either
 * [trailing] (a switch, say) or the current [value] followed by a chevron.
 *
 * [iconPainter] is for the handful of rows whose glyph is a drawable rather
 * than a Material icon — the Dolby double-D, which is a mark and not something
 * to approximate with the nearest speaker outline. Exactly one of it and [icon]
 * is expected; the painter wins where both are given.
 *
 * [iconContent] takes the glyph's place outright — the account row's avatar —
 * and wins over both.
 */
@Composable
internal fun SettingsRow(
    icon: ImageVector? = null,
    title: String,
    subtitle: String? = null,
    subtitleContent: (@Composable () -> Unit)? = null,
    value: String? = null,
    badge: String? = null,
    enabled: Boolean = true,
    iconPainter: Painter? = null,
    iconContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** METH: a brand colour for the icon circle (other apps only: Discord, Last.fm…). */
    iconBackground: Color? = null,
    /** METH: a search's words, lit in the title (Settings search results). */
    titleHighlight: String? = null,
) {
    val accentForLit = com.meth.music.ui.theme.methAccent()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 56.dp)
            .padding(horizontal = ROW_INSET, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconContent != null) {
            iconContent()
        } else if (iconPainter != null || icon != null) {
            if (iconBackground != null) {
                IconWell(icon = icon, painter = iconPainter, tint = Color.White, background = iconBackground)
            } else {
                // A plain glyph in the same fixed column, so every title still starts on one line;
                // the circle stays only for brand marks above.
                IconWell(
                    icon = icon,
                    painter = iconPainter,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    background = Color.Transparent,
                    glyphScale = 0.69f,
                )
            }
        }
        Spacer(Modifier.width(ICON_GAP))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (titleHighlight.isNullOrBlank()) androidx.compose.ui.text.AnnotatedString(title)
                    else highlightMatches(title, titleHighlight, accentForLit),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitleContent != null) {
                subtitleContent()
            } else if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        if (trailing != null) {
            trailing()
        } else if (value != null || onClick != null) {
            if (value != null) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.width(4.dp))
            }
            Chevron()
        }
    }
}

/**
 * Whether the [SettingsSubRow] being drawn is a row of its own, under a
 * divider or at the top of its card, rather than hanging off the row above.
 * Set per row by [SearchableSettingsGroup], which knows which rows are divided.
 */
private val LocalSubRowStandalone = staticCompositionLocalOf { false }

/**
 * A toggle that reads as part of the option above it rather than a setting
 * of its own: no icon, no divider, and pulled up close against its parent
 * instead of getting the same breathing room a full [SettingsRow] gets.
 *
 * Also drawn as a plain toggle row of its own, under a divider. There it gets
 * the same gap above its title as below it, or the title sits on the line.
 */
@Composable
internal fun SettingsSubRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    badge: String? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    indent: Dp = 0.dp,
    titleMaxLines: Int = 1,
    subtitleEndPadding: Dp = 0.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .alpha(if (enabled) 1f else 0.45f)
            .padding(
                // METH: under the words of the row it belongs to, so it reads as part of it.
                start = TEXT_INSET + indent,
                end = ROW_INSET,
                top = if (LocalSubRowStandalone.current) 10.dp else 0.dp,
                bottom = 10.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = titleMaxLines,
                    overflow = TextOverflow.Ellipsis,
                )
                if (badge != null) {
                    Spacer(Modifier.width(8.dp))
                    Badge(badge)
                }
            }
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(end = subtitleEndPadding),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 5,
                )
            }
        }
        IosSwitch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
        )
    }
}

/** Marks the connection whose ceiling is actually in force right now. */
@Composable
internal fun Badge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
internal fun Chevron() {
    Icon(
        SfIcons.ChevronRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.size(20.dp),
    )
}

/** A continuous setting: label and current value on one line, track beneath. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    subtitle: String? = null,
) {
    Column(Modifier.padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconWell(icon)
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        // METH: the meter slider, the same one as every step setting (SettingsParts.MeterSlider).
        val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
        MeterSlider(
            fraction = ((sliderValue - valueRange.start) / span).coerceIn(0f, 1f),
            stops = if (steps > 0) steps + 2 else 0,
            onChange = { f -> onSliderValue(valueRange.start + f * span) },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

/** Sign out: centered, accent-coloured, no glyph — the shape of a real one. */
@Composable
internal fun DestructiveRow(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            // METH: leaving or deleting reads red in the new look.
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/**
 * Sliding pill selector, for the handful of settings with two or three states —
 * and the Search tab's source switcher. See [PillSegmentedControl].
 */
@Composable
internal fun SegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabled: Set<Int> = emptySet(),
) {
    // METH: inside Settings a few choices are tiles you tap, not a sliding pill.
    TilePicker(options, selectedIndex, onSelect, modifier, enabled, disabled)
}

// ---- Pages ------------------------------------------------------------------

/**
 * The groups of Settings that are pages of their own, in the order the main
 * page lists them. Account, Listen Together and Audio quality aren't here:
 * they stay on the main page, where they always were.
 */
enum class SettingsCategory(@param:StringRes val title: Int) {
    SOUND(R.string.meth_set_p_sound),
    PLAYBACK(R.string.meth_set_p_playback),
    PLAYER(R.string.meth_set_p_player),
    LYRICS(R.string.meth_set_p_lyrics),
    SERVICES(R.string.meth_set_p_services),
    STORAGE(R.string.meth_set_p_storage),
    LOCAL_MUSIC(R.string.meth_set_p_local),
    CONNECTED(R.string.meth_set_p_connected),
    BACKUP(R.string.meth_set_p_backup),
    LOOK(R.string.meth_set_p_look),
    BETA(R.string.meth_beta_features),
    /** METH: Customise Library, next to Customise Home. */
    LIBRARY(R.string.meth_customise_library),
    /** METH: the nav bar's tabs: which show and their order. */
    NAV_BAR(R.string.meth_navbar),
    ;

    val icon: ImageVector
        get() = when (this) {
            SOUND -> SfIcons.SpeakerWave
            PLAYBACK -> SfIcons.PlaybackQueue
            PLAYER -> SfIcons.PlayerScreen
            LYRICS -> SfIcons.Quote
            SERVICES -> SfIcons.SourcesOrder
            STORAGE -> SfIcons.Storage
            LOCAL_MUSIC -> SfIcons.Phone
            CONNECTED -> SfIcons.Link
            BACKUP -> SfIcons.ChartPie
            LOOK -> SfIcons.Palette
            BETA -> SfIcons.Flask
            LIBRARY -> SfIcons.Album
            NAV_BAR -> SfIcons.SquareGrid
        }
}

/** The settings whose options are a page of their own — see [SettingsChoicePage]. */
enum class SettingsChoiceKind(@param:StringRes val title: Int) {
    AUDIO_QUALITY_WIFI(R.string.on_wifi),
    AUDIO_QUALITY_CELLULAR(R.string.on_mobile_data),
    DOWNLOAD_QUALITY(R.string.download_quality),
    AUTOMIX_PERFORMANCE(R.string.automix_performance),
    BIT_PERFECT(R.string.bit_perfect_output),
    FONT(R.string.font),
}


/**
 * One of [SettingsChoiceKind]'s settings as a page: its options in a card,
 * the one in force ticked, and what the choice is about in the footer. A pick
 * is saved at once and [onChosen] then leaves the page, as the drawer this
 * replaces closed on one.
 */
@Composable
fun SettingsChoicePage(
    choice: SettingsChoiceKind,
    onChosen: () -> Unit,
    /** Asks before a bit-perfect mode is turned on — see [SettingsScreen]. */
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState(), flingBehavior = methFlingBehavior())
            .padding(contentPadding),
    ) {
        SettingsPageTitle(stringResource(choice.title))
        when (choice) {
            SettingsChoiceKind.AUDIO_QUALITY_WIFI, SettingsChoiceKind.AUDIO_QUALITY_CELLULAR -> {
                val wifi = choice == SettingsChoiceKind.AUDIO_QUALITY_WIFI
                val wifiQuality by AppSettings.audioQualityWifi.collectAsStateWithLifecycle()
                val cellularQuality by AppSettings.audioQualityCellular.collectAsStateWithLifecycle()
                ChoiceGroup(
                    // Best first — the option most people want shouldn't be last.
                    options = AudioQuality.entries.reversed(),
                    selected = if (wifi) wifiQuality else cellularQuality,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_hourly, it.detail, it.hourly) },
                    footer = stringResource(
                        R.string.audio_quality_connection,
                        stringResource(if (wifi) R.string.wifi else R.string.mobile_data).lowercase(Locale.getDefault()),
                    ),
                ) { quality ->
                    // Writes the one ceiling being edited and nothing else —
                    // which sources a rung consults is read per stream off the
                    // connection in force; see [AudioQuality.permits].
                    if (wifi) AppSettings.setAudioQualityWifi(quality) else AppSettings.setAudioQualityCellular(quality)
                    onChosen()
                }
            }

            // Priced per track rather than per hour, unlike the streaming
            // ceilings: a stream is paid for again on every replay, a download
            // once. Same list, different question.
            SettingsChoiceKind.DOWNLOAD_QUALITY -> {
                val selected by AppSettings.downloadQuality.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = DownloadQuality.entries.reversed(),
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { stringResource(R.string.quality_per_track, it.detail, it.perTrack) },
                    footer = stringResource(R.string.download_quality_dialog_subtitle),
                ) { quality ->
                    AppSettings.setDownloadQuality(quality)
                    onChosen()
                }
            }

            SettingsChoiceKind.AUTOMIX_PERFORMANCE -> {
                val selected by AppSettings.automixPerformanceMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AutomixPerformanceMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = {
                        stringResource(
                            when (it) {
                                AutomixPerformanceMode.EFFICIENT -> R.string.automix_mode_efficient_subtitle
                                AutomixPerformanceMode.BALANCED -> R.string.automix_mode_balanced_subtitle
                                AutomixPerformanceMode.PERFORMANCE -> R.string.automix_mode_performance_subtitle
                            },
                        )
                    },
                    footer = stringResource(R.string.automix_performance_warning),
                ) { mode ->
                    AppSettings.setAutomixPerformanceMode(mode)
                    onChosen()
                }
            }

            SettingsChoiceKind.BIT_PERFECT -> {
                val selected by AppSettings.bitPerfectMode.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = BitPerfectMode.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.bit_perfect_sheet_warning),
                    enabled = { it.isSupported },
                ) { mode ->
                    onChosen()
                    // Leaving the mode needs no warning; entering it hands
                    // volume to the DAC, at full scale.
                    if (mode == BitPerfectMode.OFF) AppSettings.setBitPerfectMode(mode) else onConfirmBitPerfect(mode)
                }
            }

            SettingsChoiceKind.FONT -> {
                val selected by AppSettings.appFont.collectAsStateWithLifecycle()
                ChoiceGroup(
                    options = AppFont.entries,
                    selected = selected,
                    label = { it.localizedLabel() },
                    detail = { it.description() },
                    footer = stringResource(R.string.font_footer),
                ) { font ->
                    AppSettings.setAppFont(font)
                    onChosen()
                }
            }
        }
        Spacer(Modifier.height(32.dp))
    }
}

/**
 * A card of options, one of them ticked: the body of every choice page. A
 * label and a dimmer line under it per option; [enabled] greys out the ones
 * this device can't take.
 */
@Composable
internal fun <T> ChoiceGroup(
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    footer: String?,
    detail: (@Composable (T) -> String)? = null,
    enabled: (T) -> Boolean = { true },
    /** Set where the card is one of several on its page rather than the whole of it. */
    header: String? = null,
    onSelect: (T) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // Every page it is the body of leads with its large heading — see
    // [SettingsPageTitle], whose own bottom padding is all the room it needs.
    SettingsGroup(header = header, footer = footer, topSpacing = 0.dp) {
        options.forEachIndexed { index, option ->
            if (index > 0) RowDivider()
            val available = enabled(option)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = available) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(option)
                    }
                    .alpha(if (available) 1f else 0.45f)
                    .heightIn(min = 52.dp)
                    .padding(horizontal = ROW_INSET, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = label(option),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    detail?.let {
                        Text(
                            text = it(option),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                // METH: every option has its round mark; the picked one is filled with a tick.
                Spacer(Modifier.width(12.dp))
                val picked = option == selected
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(if (picked) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .border(
                            2.dp,
                            if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (picked) {
                        Icon(
                            SfIcons.Check,
                            contentDescription = stringResource(R.string.selected),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}
