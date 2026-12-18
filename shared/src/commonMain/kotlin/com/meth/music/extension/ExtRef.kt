package com.meth.music.extension

/**
 * Kilex Music: a card from an extension, as an address the app's own pages and taps carry —
 * `ext://<extension id>/<KIND>/<card id>`. The app opens, plays and remembers extension cards
 * by this address alone, with no knowledge of the service behind them.
 */
data class ExtRef(val extensionId: String, val kind: CardKind, val cardId: String) {
    val browseId: String get() = PREFIX + extensionId + "/" + kind.name + "/" + escape(cardId)

    companion object {
        const val PREFIX = "ext://"

        fun of(extensionId: String, card: ExtCard) = ExtRef(extensionId, card.kind, card.id)

        fun parse(browseId: String?): ExtRef? {
            if (browseId == null || !browseId.startsWith(PREFIX)) return null
            val parts = browseId.removePrefix(PREFIX).split('/', limit = 3)
            if (parts.size != 3 || parts[0].isBlank()) return null
            val kind = CardKind.entries.firstOrNull { it.name == parts[1] } ?: return null
            return ExtRef(parts[0], kind, unescape(parts[2]))
        }

        /** Whether [browseId] is an extension's artist: drawn round, as artists are. */
        fun isArtist(browseId: String?) = parse(browseId)?.kind == CardKind.ARTIST

        // Card ids are the service's own and may hold anything; only '%' and '/' need care here.
        private fun escape(id: String) = id.replace("%", "%25").replace("/", "%2F")
        private fun unescape(id: String) = id.replace("%2F", "/").replace("%25", "%")
    }
}
