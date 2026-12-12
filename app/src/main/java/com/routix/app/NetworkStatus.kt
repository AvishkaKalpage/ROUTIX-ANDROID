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
        if (octet.isEmpty() || octet.any { !it.isDigit() }) return null
        octet.toIntOrNull()?.takeIf { it in 0..255 } ?: return null
    }
    if (values.all { it == 0 }) return null
    return "http://$gateway/"
}
