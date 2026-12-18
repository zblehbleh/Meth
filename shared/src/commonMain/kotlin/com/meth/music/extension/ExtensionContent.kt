package com.meth.music.extension

import com.meth.music.data.model.HomeShelf
import com.meth.music.data.model.Provider
import com.meth.music.data.model.ShelfItem
import com.meth.music.data.model.ShelfLayout

/**
 * Kilex Music: what an extension sends, as the cards and rows the app already draws. Each
 * carries the extension's name as its source, and an [ExtRef] address for a tap to follow.
 */
object ExtensionContent {

    fun card(extensionId: String, extensionName: String, card: ExtCard) = ShelfItem(
        title = card.title,
        subtitle = card.subtitle,
        thumbnailUrl = card.imageUrl,
        videoId = null,
        browseId = ExtRef.of(extensionId, card).browseId,
        provider = Provider.EXTENSION,
        sourceName = extensionName,
    )

    fun row(extensionId: String, extensionName: String, row: ExtRow) = HomeShelf(
        title = row.title,
        items = row.cards.map { card(extensionId, extensionName, it) },
        layout = when (row.style) {
            RowStyle.CARDS -> ShelfLayout.CARDS
            RowStyle.TILES -> ShelfLayout.TILES
            RowStyle.ROUND -> ShelfLayout.ROUND
        },
        provider = Provider.EXTENSION,
        sourceName = extensionName,
        // Two extensions may both call a row "mixes"; the extension's id keeps them apart.
        id = "$extensionId/${row.id}",
    )
}
