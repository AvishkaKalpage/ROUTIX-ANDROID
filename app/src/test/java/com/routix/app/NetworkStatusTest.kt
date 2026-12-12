package com.routix.app

import org.junit.Assert.assertEquals
import org.junit.Test

class NetworkStatusTest {
    @Test
    fun reportsWifiGatewayWhenAvailable() {
        val result = buildNetworkCheckResult(
            isWifi = true,
            gateway = "192.168.1.1",
            localIp = "192.168.1.20",
            interfaceName = "wlan0"
        )

        assertEquals("Local router gateway detected", result.headline)
        assertEquals("192.168.1.1", result.gateway)
        assertEquals("192.168.1.20", result.localIp)
        assertEquals("wlan0", result.interfaceName)
    }

    @Test
    fun reportsMissingGatewayOnWifi() {
        val result = buildNetworkCheckResult(true, "—", "192.168.1.20", "wlan0")

        assertEquals("Wi-Fi found; gateway unavailable", result.headline)
        assertEquals("—", result.gateway)
    }

    @Test
    fun reportsNonWifiConnection() {
        val result = buildNetworkCheckResult(false, "10.0.0.1", "10.0.0.8", "rmnet_data0")

        assertEquals("Wi-Fi not connected", result.headline)
        // A mobile-network gateway must never be presented as the router gateway.
        assertEquals("—", result.gateway)
    }

    @Test
    fun preservesUnavailableDetailsWithoutInventingValues() {
        val result = buildNetworkCheckResult(true, "—", "—", "—")

        assertEquals("—", result.gateway)
        assertEquals("—", result.localIp)
        assertEquals("—", result.interfaceName)
    }
}
