package com.meth.music.ui.dj

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meth.music.R
import com.meth.music.dj.DjMemory
import com.meth.music.dj.KilexDj
import com.meth.music.playback.rememberMediaController
import com.meth.music.ui.screens.HomeDjPlace
import kotlinx.coroutines.launch

/**
 * METH: the red DJ button in the top bar, left of History, while METH DJ is on: one tap and the
 * DJ plays a mix made for you ("For you"), as Spotify's DJ button does. A spinner while it works.
 */
@Composable
fun KilexDjTopButton() {
    val memory by DjMemory.state.collectAsStateWithLifecycle()
    if (memory.hidden) return
    val context = LocalContext.current
    val controller = rememberMediaController()
    val scope = rememberCoroutineScope()
    val step by KilexDj.step.collectAsStateWithLifecycle()
    val name = stringResource(R.string.kilex_dj_name)
    val nothingFound = stringResource(R.string.kilex_dj_nothing)
    val forYou = remember { KilexDj.chips(context).first() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .height(28.dp)
            .widthIn(min = 40.dp)
            .clip(CircleShape)
            .background(DJ_RED)
            .clickable(enabled = step == null) {
                scope.launch {
                    if (playDjMix(context, controller, forYou) == null) Toast.makeText(context, nothingFound, Toast.LENGTH_SHORT).show()
                }
            }
            .semantics { contentDescription = name }
            .padding(horizontal = 10.dp),
    ) {
        if (step != null) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
        } else {
            Text("DJ", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = Color.White)
        }
    }
}

/** Where the listener put the DJ card on Home (Customise Home). */
@Composable
fun kilexDjPlace(): HomeDjPlace {
    val memory by DjMemory.state.collectAsStateWithLifecycle()
    return HomeDjPlace.entries.getOrElse(memory.place) { HomeDjPlace.TOP }
}

/** The DJ's own red, the same on light and dark. */
private val DJ_RED = Color(0xFFE5242B)
