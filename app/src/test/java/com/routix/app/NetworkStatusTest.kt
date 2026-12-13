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
    fun buildsRouterPageUrlOnlyForValidIpv4Gateway() {
        assertEquals("http://192.168.1.1/", routerAdminUrl("192.168.1.1"))
        assertEquals(null, routerAdminUrl("—"))
        assertEquals(null, routerAdminUrl("192.168.1.999"))
        assertEquals(null, routerAdminUrl("fe80::1"))
        assertEquals(null, routerAdminUrl("0.0.0.0"))
        assertEquals(null, routerAdminUrl("8.8.8.8"))
        assertEquals(null, routerAdminUrl("127.0.0.1"))
        assertEquals(null, routerAdminUrl("169.254.1.1"))
        assertEquals(null, routerAdminUrl("224.0.0.1"))
        assertEquals("http://10.0.0.1/", routerAdminUrl("10.0.0.1"))
        assertEquals("http://172.16.0.1/", routerAdminUrl("172.16.0.1"))
        assertEquals("http://192.168.8.1/", routerAdminUrl("192.168.8.1"))
    }

    @Test
    fun preservesUnavailableDetailsWithoutInventingValues() {
        val result = buildNetworkCheckResult(true, "—", "—", "—")

        assertEquals("—", result.gateway)
        assertEquals("—", result.localIp)
        assertEquals("—", result.interfaceName)
    }
    @Test
    fun probeTargetAcceptsOnlyPrivateRouterGateways() {
        assertEquals("http://192.168.1.1", validateProbeTarget("192.168.1.1"))
        assertEquals(null, validateProbeTarget("8.8.8.8"))
        assertEquals(null, validateProbeTarget("—"))
    }

    @Test
    fun classifiesLteSignalQualityWithoutGuessingUnknownMetrics() {
        assertEquals("Excellent", signalQuality("RSRP", "-78 dBm"))
        assertEquals("Good", signalQuality("RSRP", "-88 dBm"))
        assertEquals("Fair", signalQuality("RSRP", "-96 dBm"))
        assertEquals("Weak", signalQuality("RSRP", "-108 dBm"))
        assertEquals("Excellent", signalQuality("SINR", "22 dB"))
        assertEquals("Fair", signalQuality("SINR", "5 dB"))
        assertEquals("Weak", signalQuality("SINR", "-2 dB"))
        assertEquals(null, signalQuality("Band", "B3"))
        assertEquals(null, signalQuality("RSRP", "Unavailable"))
    }

    @Test
    fun combinesAvailableRadioMetricsIntoHonestSignalHealth() {
        val strong = buildSignalHealthSummary(
            listOf(RouterSignalMetric("RSRP", "-78 dBm"), RouterSignalMetric("SINR", "22 dB"))
        )
        assertEquals("Excellent", strong?.level)
        assertEquals(2, strong?.metricsUsed)

        val weak = buildSignalHealthSummary(
            listOf(RouterSignalMetric("RSRP", "-108 dBm"), RouterSignalMetric("SINR", "-2 dB"))
        )
        assertEquals("Weak", weak?.level)
        assertEquals(null, buildSignalHealthSummary(listOf(RouterSignalMetric("Band", "B3"))))
    }

    @Test
    fun parsesNegativeSignalMetricsAndNetworkMetadata() {
        val metrics = parseRouterSignalMetrics(
            """
            RSRP: -96 dBm
            RSRQ: -12 dB
            SINR: 8 dB
            RSSI: -72 dBm
            Network Type: LTE
            Band: B3
            """.trimIndent()
        )
        assertEquals("-96 dBm", metrics.first { it.label == "RSRP" }.value)
        assertEquals("-12 dB", metrics.first { it.label == "RSRQ" }.value)
        assertEquals("8 dB", metrics.first { it.label == "SINR" }.value)
        assertEquals("LTE", metrics.first { it.label == "Network" }.value)
        assertEquals("B3", metrics.first { it.label == "Band" }.value)
    }

    @Test
    fun adminProbeUsesOnlyTheDocumentedCommonPorts() {
        assertEquals(listOf(80, 443, 8080, 8443), ROUTER_ADMIN_PORTS)
    }

}
