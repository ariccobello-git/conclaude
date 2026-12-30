package dev.red74.conclaude

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ServicesTest {
    private val xbox = Services.byId("xbox")!!.allowedHosts

    @Test fun allowsServiceAndSubdomains() {
        assertTrue(Services.isAllowed("https://www.xbox.com/play", xbox))
        assertTrue(Services.isAllowed("https://xbox.com/", xbox))
        assertTrue(Services.isAllowed("https://login.live.com/oauth20_authorize.srf", xbox))
    }

    @Test fun refusesLookAlikesPlainHttpAndOtherSchemes() {
        assertFalse(Services.isAllowed("https://xbox.com.evil.net/", xbox))
        assertFalse(Services.isAllowed("https://evilxbox.com/", xbox))
        assertFalse(Services.isAllowed("http://www.xbox.com/play", xbox))
        assertFalse(Services.isAllowed("javascript:alert(1)", xbox))
        assertFalse(Services.isAllowed("intent://scan/#Intent;end", xbox))
        assertFalse(Services.isAllowed("not a url", xbox))
        assertFalse(Services.isAllowed("https://user@evil.net/xbox.com", xbox))
    }

    @Test fun everyStartPageIsAllowedForItsService() {
        Services.all.forEach { s -> assertTrue(s.id, Services.isAllowed(s.startUrl, s.allowedHosts)) }
    }

    @Test fun idsAreUnique() {
        assertEquals(Services.all.size, Services.all.map { it.id }.toSet().size)
        assertNotNull(Services.byId("gfn"))
    }

    @Test fun desktopUserAgentKeepsChromeVersion() {
        val tv = "Mozilla/5.0 (Linux; Android 11; MiTV-AESP0 Build/RTT2.211108.001; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/129.0.6668.100 Mobile Safari/537.36"
        val ua = Services.desktopUserAgent(tv)
        assertTrue(ua.contains("Chrome/129.0.6668.100"))
        assertFalse(ua.contains("Android"))
        assertFalse(ua.contains("wv"))
    }

    @Test fun formatsElapsedTime() {
        assertEquals("00:00", Services.formatElapsed(-5))
        assertEquals("05:07", Services.formatElapsed(307))
        assertEquals("1:00:00", Services.formatElapsed(3600))
    }
}

class WebEngineTest {
    @Test fun recognisesOldEngines() {
        assertTrue(WebEngine.isOld("103.0.5060.129"))
        assertTrue(WebEngine.isOld("?"))
        assertFalse(WebEngine.isOld("131.0.6778.200"))
    }
}

class LowLatencyTest {
    @Test fun xboxStartsWithTheLightStream() {
        assertFalse(Services.byId("xbox")!!.desktopByDefault)
        val tv = "Mozilla/5.0 (Linux; Android 11; MiTV-AYFR0 Build/RTM6; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/129.0.0.0 Mobile Safari/537.36"
        assertEquals(
            "Mozilla/5.0 (Linux; Android 11; MiTV-AYFR0 Build/RTM6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/129.0.0.0 Mobile Safari/537.36",
            Services.lightUserAgent(tv),
        )
        assertTrue(Services.lightUserAgent(tv, tvPage = true).endsWith(" SmartTV"))
        assertTrue(Services.byId("xbox")!!.hasTvPage)
    }

    @Test fun namesWifiBands() {
        assertEquals("2.4 GHz", LowLatency.band(2437))
        assertEquals("5 GHz", LowLatency.band(5180))
        assertEquals("6 GHz", LowLatency.band(5955))
    }

    @Test fun medianIgnoresOneSlowAttemptAndEmptyLists() {
        assertEquals(20L, LowLatency.median(listOf(900, 18, 20, 21, 19)))
        assertEquals(null, LowLatency.median(emptyList()))
    }
}
