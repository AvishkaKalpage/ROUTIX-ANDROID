package com.routix.app

import java.net.InetSocketAddress
import java.net.Socket

internal data class RouterPortResult(val port: Int, val reachable: Boolean)

internal val ROUTER_ADMIN_PORTS = listOf(80, 443, 8080, 8443)

internal fun validateProbeTarget(gateway: String): String? =
    routerAdminUrl(gateway)?.removeSuffix("/")

internal fun probeRouterAdminPorts(gateway: String, timeoutMs: Int = 650): List<RouterPortResult> {
    val host = validateProbeTarget(gateway) ?: return emptyList()
    return ROUTER_ADMIN_PORTS.map { port ->
        val reachable = try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host.removePrefix("http://"), port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
        RouterPortResult(port, reachable)
    }
}
