package com.meth.music.ui.dj

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.meth.music.R
import com.meth.music.dj.DjKey
import com.meth.music.dj.DjMemory
import com.meth.music.dj.Gemini
import com.meth.music.dj.KilexDj
import com.meth.music.playback.playSongs
import com.meth.music.playback.rememberMediaController
import com.meth.music.playback.toSong
import com.meth.music.ui.screens.KilexChip
import kotlinx.coroutines.launch

/**
 * Kilex DJ on Home, in the app's own look: a quiet card over the last mix's cover, its name and
 * words, and Play; under it a box to ask for anything, then a row of ideas and Familiar ↔ New.
 *
 * Works without AI: with no key the mixes are chosen by code alone, and a small "Add AI" opens
 * the setup sheet. Nothing here waits on the network before it's drawn.
 */
@Composable
fun KilexDjCard(modifier: Modifier = Modifier) {
    val memory by DjMemory.state.collectAsStateWithLifecycle()
    if (memory.hidden) return
    val context = LocalContext.current
    val controller = rememberMediaController()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val step by KilexDj.step.collectAsStateWithLifecycle()
    var note by remember { mutableStateOf<KilexDj.Note?>(null) }
    var setup by rememberSaveable { mutableStateOf(false) }
    var hasKey by remember { mutableStateOf(DjKey.has(context)) }
    var asking by rememberSaveable { mutableStateOf("") }
    val chips = remember { KilexDj.chips(context) }
    val last = memory.lastMix
    val followUps = last?.chips.orEmpty().take(3).map { KilexDj.followUp(it, KilexDj.phoneLanguage()) }
    val nothingFound = stringResource(R.string.kilex_dj_nothing)

    fun play(chip: KilexDj.Chip) {
        if (step != null) return
        focus.clearFocus()
        scope.launch {
            val mix = playDjMix(context, controller, chip)
            if (mix == null) Toast.makeText(context, nothingFound, Toast.LENGTH_SHORT).show() else note = mix.note
        }
    }

    // METH: one card. The last mix's cover, softened, colours all of it (the music sets the
    // mood); the Ask box, the chips and Familiar / New sit inside it on one lighter fill.
    val colors = MaterialTheme.colorScheme
    val inner = colors.background.copy(alpha = INNER_ALPHA)
    val covers = last?.covers.orEmpty()
    Box(
        modifier
            .padding(top = 6.dp, bottom = 10.dp)
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(colors.surfaceVariant),
    ) {
        covers.firstOrNull()?.let { cover ->
            AsyncImage(
                model = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(48.dp) else Modifier)
                    .alpha(0.55f),
            )
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(colors.surfaceVariant.copy(alpha = 0.35f), colors.surfaceVariant.copy(alpha = 0.9f)))))
        }
    Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
        DjHero(
            title = last?.title ?: stringResource(R.string.kilex_dj_hello),
            intro = last?.intro ?: stringResource(R.string.kilex_dj_hello_sub),
            covers = covers,
            working = step,
            note = note,
            hasKey = hasKey,
            onPlay = { play(chips.first()) },
            onAddAi = { setup = true },
            onClear = { DjMemory.clear(); note = null },
            onHide = { DjMemory.setHidden(true) },
        )
        AskBox(
            text = asking,
            onText = { asking = it },
            enabled = step == null,
            onSend = { if (asking.isNotBlank()) { play(KilexDj.asked(asking.trim())); asking = "" } },
            container = inner,
            modifier = Modifier.padding(horizontal = 14.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
        ) {
            items(chips.drop(1) + followUps, key = { "dj:" + it.label }) { chip ->
                KilexChip(text = chip.label, selected = false, onClick = { play(chip) }, container = inner)
            }
        }
        Newness(memory.newness, inner) { DjMemory.setNewness(it) }
    }
    }

    if (setup) DjSetupSheet(onDone = { saved -> setup = false; hasKey = saved || DjKey.has(context) })
}

@Composable
private fun DjHero(
    title: String,
    intro: String,
    covers: List<String>,
    working: KilexDj.Step?,
    note: KilexDj.Note?,
    hasKey: Boolean,
    onPlay: () -> Unit,
    onAddAi: () -> Unit,
    onClear: () -> Unit,
    onHide: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var menu by remember { mutableStateOf(false) }
    // The card's top: its own background is the whole card's (see [KilexDjCard]).
    Box(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = working == null, onClick = onPlay),
    ) {
        Column(Modifier.padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.kilex_dj_name),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    stringResource(R.string.meth_beta),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.primary,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .border(1.dp, colors.primary.copy(alpha = 0.5f), CircleShape)
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                Spacer(Modifier.weight(1f))
                if (!hasKey) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, colors.outline.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onAddAi)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(14.dp), tint = colors.primary)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.kilex_dj_add_ai), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Rounded.MoreVert, stringResource(R.string.kilex_dj_more), tint = colors.onSurfaceVariant)
                    }
                    com.meth.music.ui.components.MethDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (hasKey) R.string.kilex_dj_change_key else R.string.kilex_dj_add_ai)) },
                            onClick = { menu = false; onAddAi() },
                        )
                        DropdownMenuItem(text = { Text(stringResource(R.string.kilex_dj_clear)) }, onClick = { menu = false; onClear() })
                        DropdownMenuItem(text = { Text(stringResource(R.string.kilex_dj_hide)) }, onClick = { menu = false; onHide() })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    AnimatedContent(working to title, transitionSpec = { fadeIn(tween(300)) togetherWith fadeOut(tween(200)) }, label = "dj-title") { (busy, name) ->
                        Text(
                            text = when (busy) {
                                null -> name
                                KilexDj.Step.COLLECTING -> stringResource(R.string.kilex_dj_collecting)
                                KilexDj.Step.CHOOSING -> stringResource(R.string.kilex_dj_choosing)
                                KilexDj.Step.STARTING -> stringResource(R.string.kilex_dj_starting)
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = noteText(note) ?: intro,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (covers.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Covers(covers)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(colors.primary)
                        .clickable(enabled = working == null, onClick = onPlay),
                ) {
                    Icon(Icons.Rounded.PlayArrow, stringResource(R.string.kilex_dj_play), Modifier.size(30.dp), tint = colors.onPrimary)
                }
            }
        }
        if (working != null) {
            LinearProgressIndicator(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(3.dp),
                color = colors.primary,
                trackColor = Color.Transparent,
            )
        }
    }
}

/**
 * Ask for anything: "90s R&B for a drive", "songs like Burna Boy", "calm piano". Pill-shaped; the
 * New sheet uses it as its text field too ([hint] its placeholder).
 */
@Composable
internal fun AskBox(
    text: String,
    onText: (String) -> Unit,
    enabled: Boolean,
    onSend: () -> Unit,
    hint: String = stringResource(R.string.kilex_dj_ask_hint),
    sendLabel: String = stringResource(R.string.kilex_dj_ask_send),
    modifier: Modifier = Modifier.padding(horizontal = 16.dp).padding(top = 10.dp),
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(CircleShape)
            .background(container)
            .padding(start = 16.dp, end = 4.dp),
    ) {
        Box(Modifier.weight(1f)) {
            if (text.isEmpty()) {
                Text(hint, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BasicTextField(
                value = text,
                onValueChange = { onText(it.take(200)) },
                enabled = enabled,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        IconButton(onClick = onSend, enabled = enabled && text.isNotBlank()) {
            Icon(Icons.AutoMirrored.Rounded.Send, sendLabel, tint = if (text.isNotBlank()) colors.primary else colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun noteText(note: KilexDj.Note?): String? = when (note) {
    null -> null
    KilexDj.Note.NO_KEY -> stringResource(R.string.kilex_dj_note_no_key)
    KilexDj.Note.RESTING -> stringResource(R.string.kilex_dj_note_resting, Gemini.resetTime())
    KilexDj.Note.SLOW -> stringResource(R.string.kilex_dj_note_slow)
    KilexDj.Note.RADIO -> stringResource(R.string.kilex_dj_note_radio)
}

/** The last mix's covers, overlapped. */
@Composable
private fun Covers(covers: List<String>) {
    val ring = MaterialTheme.colorScheme.surfaceVariant
    Box(Modifier.height(34.dp).width((34 + 22 * (covers.size.coerceIn(1, 4) - 1)).dp)) {
        covers.take(4).forEachIndexed { i, url ->
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .offset(x = (22 * i).dp)
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(2.dp, ring, RoundedCornerShape(8.dp)),
            )
        }
    }
}

/** Familiar · Mix · New: how much the DJ may try. */
@Composable
private fun Newness(level: Int, container: Color, onChange: (Int) -> Unit) {
    val options = listOf(0 to R.string.kilex_dj_familiar, 1 to R.string.kilex_dj_mix, 2 to R.string.kilex_dj_new)
    Row(
        Modifier.padding(horizontal = 18.dp).padding(top = 12.dp).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.kilex_dj_newness),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Row(Modifier.clip(CircleShape).background(container).padding(3.dp)) {
            options.forEach { (value, label) ->
                val on = level.coerceAtMost(2) == value
                Text(
                    stringResource(label),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else Color.Transparent)
                        .clickable { onChange(value) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

/**
 * Setting up the AI: get a free key from Google, paste it, test it. The test uses none of the
 * day's calls and answers in plain words; the key is saved only when it works.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DjSetupSheet(onDone: (saved: Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var key by remember { mutableStateOf("") }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Gemini.KeyCheck?>(null) }
    val hadKey = remember { DjKey.has(context) }
    com.meth.music.ui.components.MethModalSheet(onDismissRequest = { onDone(false) }) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 22.dp).navigationBarsPadding()) {
            Text(stringResource(R.string.kilex_dj_setup_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.kilex_dj_setup_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            SetupStep(1, stringResource(R.string.kilex_dj_setup_step1))
            OutlinedButton(
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
                modifier = Modifier.padding(start = 34.dp, top = 4.dp, bottom = 10.dp),
            ) { Text(stringResource(R.string.kilex_dj_setup_open)) }
            SetupStep(2, stringResource(R.string.kilex_dj_setup_step2))
            OutlinedTextField(
                value = key,
                onValueChange = { key = it.trim(); result = null },
                singleLine = true,
                placeholder = { Text("AIza…") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth().padding(start = 34.dp, top = 4.dp, bottom = 10.dp),
            )
            SetupStep(3, stringResource(R.string.kilex_dj_setup_step3))
            Row(Modifier.padding(start = 34.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = key.length >= 20 && !testing,
                    onClick = {
                        testing = true
                        scope.launch {
                            val check = Gemini.check(key)
                            result = check
                            testing = false
                            if (check == Gemini.KeyCheck.OK) {
                                runCatching { DjKey.set(context, key) }
                                onDone(true)
                            }
                        }
                    },
                ) { Text(stringResource(if (testing) R.string.kilex_dj_setup_testing else R.string.kilex_dj_setup_test)) }
                if (hadKey) {
                    TextButton(onClick = { DjKey.clear(context); onDone(false) }) { Text(stringResource(R.string.kilex_dj_remove_key)) }
                }
            }
            AnimatedVisibility(result != null && result != Gemini.KeyCheck.OK) {
                Text(
                    text = when (result) {
                        Gemini.KeyCheck.WRONG_KEY -> stringResource(R.string.kilex_dj_check_wrong)
                        Gemini.KeyCheck.LIMIT -> stringResource(R.string.kilex_dj_check_limit)
                        Gemini.KeyCheck.COUNTRY -> stringResource(R.string.kilex_dj_check_country)
                        else -> stringResource(R.string.kilex_dj_check_offline)
                    },
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(start = 34.dp, top = 8.dp),
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.kilex_dj_privacy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SetupStep(number: Int, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 28.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Makes the DJ's mix for [chip], from what is playing now, and plays it: the one way the card,
 * the top bar's DJ button and the New sheet's "Make a mix" start a mix. Null when nothing was found.
 */
internal suspend fun playDjMix(context: android.content.Context, controller: androidx.media3.session.MediaController?, chip: KilexDj.Chip): KilexDj.Mix? {
    val now = controller?.currentMediaItem?.let { runCatching { it.toSong() }.getOrNull() }
    val mix = KilexDj.mix(context, chip, now)?.takeIf { it.songs.isNotEmpty() } ?: return null
    DjMemory.startSession(mix.songs)
    controller?.playSongs(mix.songs, 0)
    return mix
}

/** How much of the page shows through the card's inner controls, so they read as part of it. */
private const val INNER_ALPHA = 0.55f

/** Home's DJ slot, as one value, so MainActivity's full method gains no lambda of its own. */
val KilexDjSlot: @Composable () -> Unit = { KilexDjCard() }
