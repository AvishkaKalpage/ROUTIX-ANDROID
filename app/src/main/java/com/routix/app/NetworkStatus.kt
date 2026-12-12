package com.routix.app

internal data class NetworkCheckResult(
    val headline: String,
    val detail: String,
    val gateway: String = "—",
    val localIp: String = "—",
    val interfaceName: String = "—"
)

internal fun buildNetworkCheckResult(
    isWifi: Boolean,
    gateway: String,
    localIp: String,
    interfaceName: String
): NetworkCheckResult = when {
    !isWifi -> NetworkCheckResult(
        "Wi-Fi not connected",
        "A network connection is active, but it is not Wi-Fi. Connect to your home router's Wi-Fi to continue.",
        "—", localIp, interfaceName
    )
    gateway == "—" -> NetworkCheckResult(
        "Wi-Fi found; gateway unavailable",
        "Your phone is on Wi-Fi, but Android did not report a default gateway.",
        gateway, localIp, interfaceName
    )
    else -> NetworkCheckResult(
        "Local router gateway detected",
        "Gateway reported by Android for this Wi-Fi connection. Router login/API compatibility has not been tested yet.",
        gateway, localIp, interfaceName
    )
}

internal fun routerAdminUrl(gateway: String): String? {
    val octets = gateway.split(".")
    if (octets.size != 4) return null
    val values = octets.map { octet ->
        if (octet.isEmpty() || octet.any { it !in '0'..'9' }) return null
        octet.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
    }

    // Only open RFC 1918 private IPv4 addresses as router admin pages.
    // This prevents malformed or public gateway values becoming browser targets.
    val isPrivateAddress = values[0] == 10 ||
        (values[0] == 172 && values[1] in 16..31) ||
        (values[0] == 192 && values[1] == 168)
    if (!isPrivateAddress) return null

    return "http://$gateway/"
}
