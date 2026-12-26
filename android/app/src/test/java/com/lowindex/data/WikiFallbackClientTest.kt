package com.lowindex.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class WikiFallbackClientTest {

    @Test
    fun userAgent_matchesSpecComplianceHeader() {
        assertEquals("lowindex/1.0 (contact@lowindex.app)", WikiFallbackClient.USER_AGENT)
    }

    @Test
    fun classifyException_treatsAirplaneModeNetworkErrorsAsOffline() {
        assertEquals(FallbackResult.Offline, WikiFallbackClient.classifyException(UnknownHostException("en.wikipedia.org")))
        assertEquals(FallbackResult.Offline, WikiFallbackClient.classifyException(ConnectException("Network is unreachable")))
        assertEquals(FallbackResult.Offline, WikiFallbackClient.classifyException(SocketTimeoutException("timeout")))
    }

    @Test
    fun classifyException_preservesUnexpectedErrorsAsFailure() {
        val result = WikiFallbackClient.classifyException(IllegalStateException("bad json"))
        assertTrue(result is FallbackResult.Failure)
        assertEquals("bad json", (result as FallbackResult.Failure).reason)
    }
}
