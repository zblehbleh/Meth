package com.meth.music.data.spotify

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SpotifyWebAuthTest {
    @Test
    fun `totp follows the web player algorithm`() {
        assertEquals("204513", SpotifyWebAuth.totp(0L))
        assertEquals("257355", SpotifyWebAuth.totp(1_798_299_493_000L))
        assertEquals("371599", SpotifyWebAuth.totp(1_700_000_000_000L))
    }

    @Test
    fun `access token parsing keeps logged in tokens and rejects anonymous ones`() {
        val now = 1_700_000_000_000L
        val token = SpotifyWebAuth.parseToken(
            """{"accessToken":"abc","accessTokenExpirationTimestampMs":${now + 3_600_000},"isAnonymous":false,"clientId":"web"}""",
            now,
        )
        assertNotNull(token)
        assertEquals("abc", token.accessToken)
        assertEquals("web", token.clientId)
        assertEquals(now + 3_600_000, token.expiresAtMs)

        assertNull(SpotifyWebAuth.parseToken("""{"accessToken":"anon","isAnonymous":true}""", now))
        assertNull(SpotifyWebAuth.parseToken("""{"isAnonymous":false}""", now))
        assertNull(SpotifyWebAuth.parseToken("not json", now))
    }

    @Test
    fun `client token parsing reads grant times and refuses other responses`() {
        val now = 1_700_000_000_000L
        val token = SpotifyWebAuth.parseClientToken(
            """{"response_type":"RESPONSE_GRANTED_TOKEN_RESPONSE","granted_token":{"token":"ct","expires_after_seconds":120,"refresh_after_seconds":60}}""",
            now,
        )
        assertNotNull(token)
        assertEquals("ct", token.token)
        assertEquals(now + 120_000, token.expiresAtMs)
        assertEquals(now + 60_000, token.refreshAtMs)

        assertNull(SpotifyWebAuth.parseClientToken("""{"response_type":"RESPONSE_DENIED"}""", now))
        assertNull(SpotifyWebAuth.parseClientToken("""{"response_type":"RESPONSE_GRANTED_TOKEN_RESPONSE"}""", now))
    }
}
