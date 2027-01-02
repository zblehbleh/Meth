package app.kilex.extension.spotify.mirror

import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals

/** The Spotify calls name the phone's own language, so titles come back localized. */
class AcceptLanguageTest {
    @Test fun `a Korean phone asks Spotify for Korean, then English`() {
        assertEquals(
            "ko-KR,ko;q=0.9,en;q=0.8",
            defaultAcceptLanguage(Locale.forLanguageTag("ko-KR")),
        )
    }

    @Test fun `an English phone keeps the plain fallback`() {
        assertEquals("en-US,en;q=0.9", defaultAcceptLanguage(Locale.US))
    }

    @Test fun `a language without a region still asks for it`() {
        assertEquals(
            "de,de;q=0.9,en;q=0.8",
            defaultAcceptLanguage(Locale.GERMAN),
        )
    }
}
