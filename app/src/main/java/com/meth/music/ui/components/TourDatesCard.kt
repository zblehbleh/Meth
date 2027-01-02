package com.meth.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.meth.music.R
import com.meth.music.data.TourDate
import com.meth.music.data.TourDates
import com.meth.music.data.dayLabel
import com.meth.music.data.timeLabel
import com.meth.music.ui.theme.ArtworkPalette
import java.util.Locale

/**
 * METH: the artist page's "On tour" card. Three shows at most, each one tap
 * away from its ticket page.
 */
@Composable
internal fun TourDatesCard(
    dates: TourDates,
    palette: ArtworkPalette,
    modifier: Modifier = Modifier,
) {
    if (dates.events.isEmpty()) return
    val uri = LocalUriHandler.current
    val shape = RoundedCornerShape(24.dp)
    val edge = palette.divider.copy(alpha = 0.22f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        palette.accent.copy(alpha = 0.18f),
                        palette.elevated.copy(alpha = 0.42f),
                    ),
                ),
            )
            .border(0.8.dp, edge, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(7.dp).clip(RoundedCornerShape(50)).background(palette.accent))
            Spacer(Modifier.width(7.dp))
            Text(
                text = stringResource(R.string.tour_on_tour).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelMedium,
                color = palette.onBackground,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.weight(1f))
            dates.artistUrl?.let { link ->
                Text(
                    text = stringResource(R.string.tour_all_dates),
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { uri.openUri(link) }
                        .padding(start = 10.dp, top = 4.dp, bottom = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        dates.events.forEachIndexed { index, event ->
            if (index > 0) {
                Box(Modifier.fillMaxWidth().height(0.8.dp).background(palette.divider.copy(alpha = 0.18f)))
            }
            TourRow(event = event, palette = palette, onClick = {
                (event.ticketUrl ?: event.webUrl)?.let(uri::openUri)
            })
        }
    }
}

@Composable
private fun TourRow(event: TourDate, palette: ArtworkPalette, onClick: () -> Unit) {
    val (day, month) = event.dayLabel()
    val muted = palette.onBackgroundVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .width(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(palette.background.copy(alpha = 0.42f))
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = day,
                style = MaterialTheme.typography.titleLarge,
                color = palette.onBackground,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = month,
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.onBackground,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val place = listOf(event.venue, event.city).filter { it.isNotBlank() }.joinToString(" · ")
            if (place.isNotBlank()) {
                Text(
                    text = place,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = event.timeLabel(),
                style = MaterialTheme.typography.bodySmall,
                color = muted,
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.tour_tickets),
            style = MaterialTheme.typography.labelLarge,
            color = palette.accent,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
