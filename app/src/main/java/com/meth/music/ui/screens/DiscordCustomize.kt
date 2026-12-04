package com.meth.music.ui.screens

import com.meth.music.data.model.Provider
import com.meth.music.ui.components.SourceMark
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.data.NerdStats
import com.meth.music.data.discord.PresenceButton
import com.meth.music.ui.components.PasteLinkButton
import com.meth.music.data.discord.PresenceButtonTarget
import com.meth.music.data.discord.PresenceImage
import com.meth.music.data.discord.PresencePictures
import com.meth.music.data.discord.PresenceSettings
import com.meth.music.data.discord.PresenceText
import com.meth.music.data.discord.discordAudioQualityLine
import com.meth.music.data.model.Song
import com.meth.music.data.model.artworkAt
import com.meth.music.data.settings.AppSettings
import com.meth.music.ui.icons.SfIcons
import com.meth.music.ui.player.ThinSlider
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/*
 * METH: the Discord page's "make it yours" part, laid out like Mochy Music's Discord page
 * (GPL-3.0, realidkroo) in METH's own look: the card preview, then the name, the lines, the
 * pictures and the buttons, all changed in place and seen at once in the preview.
 */

private val Blurple = Color(0xFF5865F2)

/** The card as friends see it, drawn from the same settings the phone sends. */
@Composable
internal fun DiscordCardPreview(song: Song?, positionMs: Long, durationMs: Long, playing: Boolean, verb: String, useDetails: Boolean) {
    val settings by AppSettings.discordPresence.collectAsStateWithLifecycle()
    val stats by NerdStats.current.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val app = context.getString(R.string.app_name).removeSuffix(" Dev")
    val sample = remember { Song(videoId = "preview", title = "Song name", artist = "Artist", thumbnailUrl = null, albumName = "Album", fromAutoplay = false) }
    val s = song ?: sample
    val quality = discordAudioQualityLine(stats)
    fun line(t: String, max: Int = 128) = PresenceText.line(t, s, app, quality, playing, max)

    val onSurface = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(
            "$verb ${line(settings.name) ?: app}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.size(88.dp)) {
                PicturePreview(settings.largeImage, s, settings, large = true, playing = playing, modifier = Modifier.size(84.dp).clip(RoundedCornerShape(8.dp)))
                if (settings.largeImage != PresenceImage.OFF && settings.smallImage != PresenceImage.OFF) {
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(3.dp),
                    ) {
                        PicturePreview(settings.smallImage, s, settings, large = false, playing = playing, modifier = Modifier.size(24.dp).clip(CircleShape))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                line(settings.details)?.let {
                    Text(it, fontSize = 15.sp, fontWeight = if (useDetails) FontWeight.Bold else FontWeight.Normal, color = onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                line(settings.state)?.let {
                    Text(it, fontSize = 14.sp, fontWeight = if (useDetails) FontWeight.Normal else FontWeight.Bold, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                line(settings.largeText)?.let {
                    Text(it, fontSize = 13.sp, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.height(8.dp))
                if (playing && durationMs > 0) {
                    val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(muted.copy(alpha = 0.25f))) {
                        Box(Modifier.fillMaxWidth(fraction).height(4.dp).background(onSurface))
                    }
                } else if (!playing) {
                    Text(stringResource(R.string.meth_dc_paused), fontSize = 12.sp, color = muted)
                }
            }
        }
        listOf(settings.button1, settings.button2).forEach { button ->
            val label = line(button.text, max = 32) ?: return@forEach
            val url = button.urlFor(s)
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(muted.copy(alpha = if (url != null) 0.22f else 0.1f))
                    .clickable(enabled = url != null && song != null) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (url == null) stringResource(R.string.meth_dc_button_no_link, label) else label,
                    fontSize = 13.sp,
                    color = onSurface.copy(alpha = if (url != null) 1f else 0.5f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PicturePreview(image: PresenceImage, song: Song, settings: PresenceSettings, large: Boolean, playing: Boolean, modifier: Modifier) {
    val fill = MaterialTheme.colorScheme.outline
    when (image) {
        PresenceImage.OFF -> Box(modifier.background(fill.copy(alpha = 0.3f)))
        PresenceImage.ARTWORK, PresenceImage.SPINNING_ARTWORK -> AsyncImage(
            model = song.artworkAt(240),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(fill),
        )
        PresenceImage.CUSTOM -> AsyncImage(
            model = if (large) settings.largeCustomImage else settings.smallCustomImage,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.background(fill),
        )
        // METH: the METH logo, white on black, as PresencePictures sends it to Discord.
        PresenceImage.APP_LOGO -> Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Icon(
                androidx.compose.ui.res.painterResource(R.drawable.ic_logo), contentDescription = null, tint = Color.White,
                modifier = Modifier.fillMaxWidth(0.72f).aspectRatio(730f / 484f),
            )
        }
        PresenceImage.PLAYBACK_STATUS -> Box(
            modifier.background(if (playing) Color(0xFF23A55A) else Blurple),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (playing) SfIcons.Play else SfIcons.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.fillMaxWidth(0.5f))
        }
    }
}

/** Everything the listener can change about the card, below the switches. */
@Composable
internal fun DiscordCustomizeSections() {
    val settings by AppSettings.discordPresence.collectAsStateWithLifecycle()
    val edit = AppSettings::editDiscordPresence

    // METH: ready-made looks, so nobody has to build the card line by line. Each one only fills
    // the name and the four lines; pictures and buttons stay as they are. "Custom" is any mix.
    Section(stringResource(R.string.meth_dc_looks), stringResource(R.string.meth_dc_looks_footer)) {
        val look = PresenceLook.entries.firstOrNull { it.matches(settings) }
        DiscordChips(
            options = PresenceLook.entries + listOf(null),
            picked = look,
            label = { stringResource(it?.title ?: R.string.meth_dc_look_custom) },
            icon = {
                when (it) {
                    PresenceLook.METH -> SfIcons.Sparkles
                    PresenceLook.SIMPLE -> SfIcons.Label
                    PresenceLook.ALBUM -> SfIcons.LibraryMusic
                    null -> SfIcons.Pencil
                }
            },
            onPick = { picked -> if (picked != null) edit { picked.applyTo(this) } },
        )
    }

    // The name after "Listening to".
    Section(stringResource(R.string.meth_dc_name_title), stringResource(R.string.meth_dc_name_footer)) {
        TextLine(value = settings.name, hint = "{app}", onChange = { edit { copy(name = it) } })
        WrapChips(
            options = PresenceSettings.NameIdeas,
            picked = settings.name,
            label = { it.replace("{app}", "METH").replace("{artist}", "Artist").replace("{name}", "Song") },
            onPick = { edit { copy(name = it) } },
        )
    }

    // The lines.
    Section(stringResource(R.string.meth_dc_lines), stringResource(R.string.meth_dc_lines_footer)) {
        LabeledLine(stringResource(R.string.meth_dc_line_details), settings.details) { edit { copy(details = it) } }
        LabeledLine(stringResource(R.string.meth_dc_line_state), settings.state) { edit { copy(state = it) } }
        LabeledLine(stringResource(R.string.meth_dc_line_third), settings.largeText) { edit { copy(largeText = it) } }
        LabeledLine(stringResource(R.string.meth_dc_line_small_hover), settings.smallText) { edit { copy(smallText = it) } }
    }

    // The pictures.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf<Boolean?>(null) }
    val failed = stringResource(R.string.meth_dc_picture_failed)
    fun pickedFor(large: Boolean): (Uri?) -> Unit = { uri ->
        if (uri != null) {
            uploading = large
            scope.launch {
                val url = PresencePictures.uploadPicked(uri)
                uploading = null
                if (url == null) {
                    Toast.makeText(context, failed, Toast.LENGTH_LONG).show()
                } else if (large) {
                    edit { copy(largeCustomImage = url, largeImage = PresenceImage.CUSTOM) }
                } else {
                    edit { copy(smallCustomImage = url, smallImage = PresenceImage.CUSTOM) }
                }
            }
        }
    }
    val pickLarge = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), pickedFor(true))
    val pickSmall = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), pickedFor(false))
    val imagesOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    Section(stringResource(R.string.meth_dc_pictures), stringResource(R.string.meth_dc_pictures_footer)) {
        SubTitle(stringResource(R.string.meth_dc_big_picture))
        DiscordChips(
            options = PresenceImage.ForLarge,
            picked = settings.largeImage,
            label = { imageLabel(it) },
            icon = { imageIcon(it) },
            onPick = { image ->
                if (image == PresenceImage.CUSTOM && settings.largeCustomImage.isBlank()) pickLarge.launch(imagesOnly)
                else edit { copy(largeImage = image) }
            },
        )
        if (settings.largeImage == PresenceImage.CUSTOM) {
            ActionText(stringResource(if (uploading == true) R.string.meth_dc_uploading else R.string.meth_dc_change_picture), busy = uploading == true) {
                pickLarge.launch(imagesOnly)
            }
        }
        SubTitle(stringResource(R.string.meth_dc_small_picture))
        DiscordChips(
            options = PresenceImage.ForSmall,
            picked = settings.smallImage,
            label = { imageLabel(it) },
            icon = { imageIcon(it) },
            onPick = { image ->
                if (image == PresenceImage.CUSTOM && settings.smallCustomImage.isBlank()) pickSmall.launch(imagesOnly)
                else edit { copy(smallImage = image) }
            },
        )
        if (settings.smallImage == PresenceImage.CUSTOM) {
            ActionText(stringResource(if (uploading == false) R.string.meth_dc_uploading else R.string.meth_dc_change_picture), busy = uploading == false) {
                pickSmall.launch(imagesOnly)
            }
        }
        AnimatedVisibility(settings.smallImage == PresenceImage.SPINNING_ARTWORK) {
            Column {
                SubTitle(stringResource(R.string.meth_dc_spin_speed, settings.spinSeconds))
                val span = (PresenceSettings.MaxSpinSeconds - PresenceSettings.MinSpinSeconds).toFloat()
                Box(Modifier.padding(horizontal = 16.dp)) {
                    // METH: the meter slider, as on every Settings page; one stop per second.
                    MeterSlider(
                        fraction = (settings.spinSeconds - PresenceSettings.MinSpinSeconds) / span,
                        stops = (PresenceSettings.MaxSpinSeconds - PresenceSettings.MinSpinSeconds) + 1,
                        onChange = { edit { copy(spinSeconds = (PresenceSettings.MinSpinSeconds + it * span).roundToInt()) } },
                    )
                }
                SubTitle(stringResource(R.string.meth_dc_spin_smooth))
                DiscordChips(
                    options = PresenceSettings.SpinFpsSteps,
                    picked = settings.spinFps,
                    label = { "$it fps" },
                    icon = { SfIcons.MotionPhotosOn },
                    onPick = { edit { copy(spinFps = it) } },
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }

    // The buttons.
    Section(stringResource(R.string.meth_dc_buttons), stringResource(R.string.meth_dc_buttons_footer)) {
        ButtonEditor(stringResource(R.string.first_button), settings.button1) { edit { copy(button1 = it) } }
        Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(0.5.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)))
        ButtonEditor(stringResource(R.string.second_button), settings.button2) { edit { copy(button2 = it) } }
    }
}

private fun imageIcon(image: PresenceImage): ImageVector? = when (image) {
    PresenceImage.OFF -> null
    PresenceImage.ARTWORK -> SfIcons.Photo
    PresenceImage.PLAYBACK_STATUS -> SfIcons.Play
    PresenceImage.APP_LOGO -> SfIcons.Sparkles
    PresenceImage.SPINNING_ARTWORK -> SfIcons.MotionPhotosOn
    PresenceImage.CUSTOM -> SfIcons.Upload
}

@Composable
private fun imageLabel(image: PresenceImage) = stringResource(
    when (image) {
        PresenceImage.OFF -> R.string.meth_dc_img_off
        PresenceImage.ARTWORK -> R.string.meth_dc_img_artwork
        PresenceImage.PLAYBACK_STATUS -> R.string.meth_dc_img_status
        PresenceImage.APP_LOGO -> R.string.meth_dc_img_logo
        PresenceImage.SPINNING_ARTWORK -> R.string.meth_dc_img_spinning
        PresenceImage.CUSTOM -> R.string.meth_dc_img_custom
    },
)

@Composable
private fun ButtonEditor(title: String, button: PresenceButton, onChange: (PresenceButton) -> Unit) {
    Column(Modifier.padding(vertical = 6.dp)) {
        SubTitle(title)
        TextLine(value = button.text, hint = stringResource(R.string.meth_dc_button_hidden), onChange = { onChange(button.copy(text = it)) })
        DiscordChips(
            options = PresenceButtonTarget.entries,
            picked = button.target,
            label = {
                stringResource(
                    when (it) {
                        PresenceButtonTarget.YOUTUBE_MUSIC -> R.string.meth_dc_to_ytm
                        PresenceButtonTarget.SPOTIFY -> R.string.meth_dc_to_spotify
                        PresenceButtonTarget.APPLE_MUSIC -> R.string.meth_dc_to_apple
                        PresenceButtonTarget.TIDAL -> R.string.meth_dc_to_tidal
                        PresenceButtonTarget.CUSTOM_LINK -> R.string.meth_dc_to_link
                    },
                )
            },
            art = { target ->
                when (target) {
                    PresenceButtonTarget.YOUTUBE_MUSIC -> SourceMark(Provider.YOUTUBE_MUSIC, size = 24.dp)
                    PresenceButtonTarget.SPOTIFY -> SourceMark(Provider.EXTENSION, "Spotify", size = 24.dp)
                    PresenceButtonTarget.APPLE_MUSIC -> Icon(SfIcons.LibraryMusic, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    PresenceButtonTarget.TIDAL -> Icon(SfIcons.Waveform, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                    PresenceButtonTarget.CUSTOM_LINK -> Icon(SfIcons.Link, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                }
            },
            onPick = { onChange(button.copy(target = it)) },
        )
        if (button.target == PresenceButtonTarget.CUSTOM_LINK) {
            TextLine(value = button.link, hint = "example.com", keyboard = KeyboardType.Uri, onChange = { onChange(button.copy(link = it)) })
            if (button.link.isNotBlank() && PresenceButton.webLink(button.link) == null) {
                Text(
                    stringResource(R.string.meth_link_not_web),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                )
            }
        }
    }
}

// ---- small pieces, in the settings pages' look ----

@Composable
private fun Section(header: String, footer: String?, content: @Composable () -> Unit) {
    SettingsGroup(header = header, footer = footer) {
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) { content() }
    }
}

@Composable
private fun SubTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
    )
}

@Composable
private fun LabeledLine(label: String, value: String, onChange: (String) -> Unit) {
    SubTitle(label)
    TextLine(value = value, hint = stringResource(R.string.meth_dc_line_empty), onChange = onChange)
    InsertChips(onInsert = { token -> onChange(if (value.isBlank()) token else "${value.trimEnd()} $token") })
}

/**
 * METH: "+ Song", "+ Artist"… under a line. Tapping one adds that word's code ({name}, {artist}…)
 * to the end of the line, so nobody has to learn or type the codes; the preview above shows it
 * filled in straight away.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InsertChips(onInsert: (String) -> Unit) {
    val parts = listOf(
        "{name}" to R.string.meth_dc_ins_song,
        "{artist}" to R.string.meth_dc_ins_artist,
        "{album}" to R.string.meth_dc_ins_album,
        "{quality}" to R.string.meth_dc_ins_quality,
        "{status}" to R.string.meth_dc_ins_status,
        "{app}" to R.string.meth_dc_ins_app,
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 2.dp),
    ) {
        parts.forEach { (token, label) ->
            Text(
                "+ " + stringResource(label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { onInsert(token) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

/** METH: the ready-made looks on the Discord page. Each fills the name and the four lines only. */
private enum class PresenceLook(
    val title: Int,
    val nameLine: String,
    val details: String,
    val state: String,
    val largeText: String,
    val smallText: String,
) {
    METH(R.string.meth_dc_look_meth, "{artist} on {app}", "{name}", "{artist}", "{quality}", "{status}"),
    SIMPLE(R.string.meth_dc_look_simple, "{app}", "{name}", "{artist}", "", ""),
    ALBUM(R.string.meth_dc_look_album, "{artist}", "{name}", "{artist}", "{album}", "{status}"),
    ;

    fun matches(s: PresenceSettings) =
        s.name == nameLine && s.details == details && s.state == state && s.largeText == largeText && s.smallText == smallText

    fun applyTo(s: PresenceSettings) =
        s.copy(name = nameLine, details = details, state = state, largeText = largeText, smallText = smallText)
}

/**
 * One line of text, saved as it is typed. Held locally while typing so the cursor never
 * jumps when the saved value comes back round.
 */
@Composable
private fun TextLine(value: String, hint: String, onChange: (String) -> Unit, keyboard: KeyboardType = KeyboardType.Text) {
    var text by remember(value) { mutableStateOf(value) }
    val pasteable = keyboard == KeyboardType.Uri
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(start = 12.dp, end = if (pasteable) 2.dp else 12.dp, top = 11.dp, bottom = 11.dp),
    ) {
        if (text.isEmpty()) {
            Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        }
        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                onChange(it)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            modifier = Modifier.fillMaxWidth().padding(end = if (pasteable) 64.dp else 0.dp),
        )
        if (pasteable) {
            Box(Modifier.align(Alignment.CenterEnd)) {
                PasteLinkButton(onPaste = { text = it; onChange(it) })
            }
        }
    }
}

/**
 * METH: a few choices as tiles (the new Settings look), each with its icon or little drawing.
 * Wraps onto a second row rather than scrolling sideways, so every choice is in view.
 */
@Composable
internal fun <T> DiscordChips(
    options: List<T>,
    picked: T,
    label: @Composable (T) -> String,
    icon: ((T) -> ImageVector?)? = null,
    art: (@Composable (T) -> Unit)? = null,
    onPick: (T) -> Unit,
) {
    val labels = options.map { label(it) }
    TilePicker(
        options = options.mapIndexed { i, o ->
            TileOption(labels[i], icon = icon?.invoke(o), art = art?.let { draw -> { draw(o) } })
        },
        selectedIndex = options.indexOf(picked),
        onSelect = { onPick(options[it]) },
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
    )
}

/** METH: longer ideas as chips that wrap onto new lines; the picked one is lit. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> WrapChips(options: List<T>, picked: T?, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        options.forEach { option ->
            val on = option == picked
            val fill by animateColorAsState(
                if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                label = "chip",
            )
            Text(
                label(option),
                style = MaterialTheme.typography.labelLarge,
                color = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(fill)
                    .then(if (on) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(12.dp)) else Modifier)
                    .clickable { onPick(option) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ActionText(text: String, busy: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(CircleShape)
            .clickable(enabled = !busy, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

